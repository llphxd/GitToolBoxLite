package io.github.llphxd.gittoolboxlite

import com.intellij.execution.ExecutionException
import com.intellij.execution.configurations.GeneralCommandLine
import com.intellij.execution.process.CapturingProcessHandler
import com.intellij.ide.trustedProjects.TrustedProjects
import com.intellij.openapi.Disposable
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.components.*
import com.intellij.openapi.progress.EmptyProgressIndicator
import com.intellij.openapi.project.Project
import com.intellij.openapi.startup.ProjectActivity
import git4idea.repo.GitRepositoryManager
import javax.swing.Timer

data class FetchOptions(var enabled: Boolean = false, var minutes: Int = 15)

class StartFetch : ProjectActivity {
    override suspend fun execute(project: Project) {
        ApplicationManager.getApplication().invokeLater {
            if (!project.isDisposed) project.service<AutoFetch>().start()
        }
    }
}

@Service(Service.Level.PROJECT)
@State(name = "GitToolBoxLiteFetch", storages = [Storage(StoragePathMacros.WORKSPACE_FILE)])
class AutoFetch(private val project: Project) : PersistentStateComponent<FetchOptions>, Disposable {
    @Volatile private var config = FetchOptions()
    private val timer = Timer(0) { tick() }
    private var running: EmptyProgressIndicator? = null

    override fun getState() = config
    override fun loadState(state: FetchOptions) {
        config = state.copy(minutes = state.minutes.coerceIn(5, 240))
    }

    fun configure(value: FetchOptions) {
        if (value == config) return
        loadState(value)
        start()
    }

    fun start() {
        timer.stop()
        running?.cancel()
        if (!config.enabled || project.isDisposed) return
        timer.delay = config.minutes * 60_000
        timer.initialDelay = timer.delay
        timer.start()
    }

    private fun tick() {
        if (running != null || !config.enabled || project.isDisposed || !TrustedProjects.isProjectTrusted(project)) return
        val job = EmptyProgressIndicator()
        running = job
        val app = ApplicationManager.getApplication()
        app.executeOnPooledThread {
            try {
                for (repo in GitRepositoryManager.getInstance(project).repositories) {
                    if (job.isCanceled || project.isDisposed || !config.enabled || !TrustedProjects.isProjectTrusted(project)) break
                    if (!repo.root.isValid) continue
                    val command = GeneralCommandLine(gitPath(project), *fetchArguments.toTypedArray())
                        .withWorkDirectory(repo.root.path).withEnvironment("GIT_TERMINAL_PROMPT", "0")
                        .withEnvironment("GIT_SSH_COMMAND", "ssh -o BatchMode=yes -o StrictHostKeyChecking=yes")
                    try {
                        val check = GeneralCommandLine(gitPath(project), "config", "--get", "remote.origin.url")
                            .withWorkDirectory(repo.root.path)
                        val origin = CapturingProcessHandler(check).runProcessWithProgressIndicator(job, 5000, true)
                        if (job.isCanceled || origin.isTimeout || origin.exitCode != 0 || origin.stdout.isBlank()) continue
                        val result = CapturingProcessHandler(command).runProcessWithProgressIndicator(job, 30_000, true)
                        if (!job.isCanceled && !project.isDisposed && !result.isTimeout && result.exitCode == 0) repo.update()
                    } catch (_: ExecutionException) {
                        // Retry at the next scheduled interval.
                    }
                }
            } finally {
                app.invokeLater { if (running === job) running = null }
            }
        }
    }

    override fun dispose() {
        timer.stop()
        running?.cancel()
    }
}
