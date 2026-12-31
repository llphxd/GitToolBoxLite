package io.github.llphxd.gittoolboxlite

import com.intellij.execution.ExecutionException
import com.intellij.execution.configurations.GeneralCommandLine
import com.intellij.execution.process.CapturingProcessHandler
import com.intellij.ide.trustedProjects.TrustedProjects
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.fileEditor.FileEditorManager
import com.intellij.openapi.fileEditor.FileEditorManagerEvent
import com.intellij.openapi.fileEditor.FileEditorManagerListener
import com.intellij.openapi.progress.EmptyProgressIndicator
import com.intellij.openapi.project.Project
import com.intellij.openapi.wm.*
import com.intellij.openapi.vcs.changes.ChangeListListener
import com.intellij.openapi.actionSystem.*
import com.intellij.openapi.ui.popup.JBPopupFactory
import com.intellij.openapi.util.IconLoader
import com.intellij.openapi.options.ShowSettingsUtil
import com.intellij.openapi.project.DumbAwareAction
import git4idea.repo.GitRepository
import git4idea.repo.GitRepositoryChangeListener
import javax.swing.Timer

private const val ID = "GitToolBoxLite.Sync"

class SyncFactory : StatusBarWidgetFactory {
    override fun getId() = ID
    override fun getDisplayName() = "GitToolBoxLite"
    override fun createWidget(project: Project) = SyncWidget(project)
}

class SyncWidget(private val project: Project) : StatusBarWidget, StatusBarWidget.MultipleTextValuesPresentation {
    private val app = ApplicationManager.getApplication()
    private var bar: StatusBar? = null
    private var selected: com.intellij.openapi.vfs.VirtualFile? = null
    private var state: Sync? = null
    private var value = ""
    private var tip = ""
    private var running: EmptyProgressIndicator? = null
    private val timer = Timer(250) { request() }.apply { isRepeats = false }

    override fun ID() = ID
    override fun getPresentation() = this
    override fun getSelectedValue() = value
    override fun getIcon() = if (state != null) IconLoader.getIcon("/META-INF/sync.svg", SyncWidget::class.java) else null
    override fun getTooltipText() = tip
    override fun getPopup(): com.intellij.openapi.ui.popup.ListPopup? {
        val current = state ?: return null
        if (project.isDisposed || !TrustedProjects.isProjectTrusted(project)) return null
        val manager = ActionManager.getInstance()
        val group = DefaultActionGroup()
        group.add(DumbAwareAction.create(msg("refresh")) { refresh() })
        manager.getAction("Vcs.UpdateProject")?.let { group.add(it) }
        group.addSeparator(msg("repositories"))
        for (id in listOf("Git.Fetch", "Git.Pull", "Vcs.Push")) {
            manager.getAction(id)?.let { group.add(it) }
        }
        group.addSeparator()
        if (current.reason != "detached") {
            group.add(DumbAwareAction.create(msg("copy.branch")) { if (state === current) copyText(current.branch) })
        }
        group.add(DumbAwareAction.create(msg("settings")) {
            ShowSettingsUtil.getInstance().showSettingsDialog(project, LiteConfigurable::class.java)
        })
        val file = selected
        val data = CustomizedDataContext.withSnapshot(DataContext.EMPTY_CONTEXT) { sink ->
            sink.set(CommonDataKeys.PROJECT, project)
            if (file != null && file.isValid) {
                sink.set(CommonDataKeys.VIRTUAL_FILE, file)
                sink.set(CommonDataKeys.VIRTUAL_FILE_ARRAY, arrayOf(file))
            }
        }
        return JBPopupFactory.getInstance().createActionGroupPopup("Git Stat", group, data,
            JBPopupFactory.ActionSelectionAid.SPEEDSEARCH, true)
    }

    override fun install(statusBar: StatusBar) {
        bar = statusBar
        selected = project.getService(FileEditorManager::class.java).selectedFiles.firstOrNull()
        val bus = project.messageBus.connect(this)
        bus.subscribe(FileEditorManagerListener.FILE_EDITOR_MANAGER, object : FileEditorManagerListener {
            override fun selectionChanged(event: FileEditorManagerEvent) {
                selected = event.newFile
                publish(null)
                refresh()
            }
        })
        bus.subscribe(ChangeListListener.TOPIC, object : ChangeListListener {
            override fun changeListUpdateDone() {
                app.invokeLater { if (bar != null && options().changes) refresh() }
            }
        })
        bus.subscribe(GitRepository.GIT_REPO_CHANGE, GitRepositoryChangeListener { repository ->
            val root = repository.root.path
            app.invokeLater {
                if (selected?.let { withinRoot(it.path, root) } != false) refresh()
            }
        })
        app.messageBus.connect(this).subscribe(settingsChanged, SettingsListener { refresh() })
        refresh()
    }

    private fun refresh() {
        timer.stop()
        running?.cancel()
        running = null
        if (bar == null || project.isDisposed) return
        if (options().status && TrustedProjects.isProjectTrusted(project)) timer.restart()
        else publish(null)
    }

    private fun request() {
        if (bar == null || project.isDisposed || !TrustedProjects.isProjectTrusted(project)) return
        val file = selected
        val dir = if (file == null) project.basePath else file.takeIf { it.isInLocalFileSystem }?.parent?.path
        if (dir == null) return publish(null)
        val indicator = EmptyProgressIndicator()
        running = indicator
        app.executeOnPooledThread {
            val result = readSync(project, dir, indicator)
            app.invokeLater {
                if (running === indicator && !project.isDisposed) {
                    running = null
                    publish(result)
                }
            }
        }
    }

    private fun publish(sync: Sync?) {
        state = sync
        value = sync?.compact().orEmpty()
        tip = sync?.let { it.branch + " · " + (if (it.counts != null)
            msg("ahead", it.counts.first, it.counts.second) else msg(it.reason)) +
            (it.changed?.let { n -> " · " + msg("changed.files", n) } ?: "") + " · " + msg("menu") }.orEmpty()
        bar?.updateWidget(ID)
    }

    override fun dispose() {
        state = null
        selected = null
        bar = null
        timer.stop()
        running?.cancel()
        running = null
    }
}

fun readSync(project: Project, dir: String, indicator: EmptyProgressIndicator): Sync? {
    indicator.checkCanceled()
    val changes = options().changes
    val args = if (changes) arrayOf("-z", "--untracked-files=all") else
        arrayOf("--untracked-files=no", "--", ":(top,literal).git/HEAD")
    val command = GeneralCommandLine(gitPath(project), "--no-optional-locks", "status", "--porcelain=v2",
        "--branch", "--ahead-behind", *args)
        .withWorkDirectory(dir).withCharset(Charsets.UTF_8).withEnvironment("GIT_NO_LAZY_FETCH", "1")
    return try {
        val result = CapturingProcessHandler(command).runProcessWithProgressIndicator(indicator, 5000, true)
        if (result.exitCode != 0 || result.isTimeout) null
        else if (changes) parseChangedStatus(result.stdout) else parseSync(result.stdout)
    } catch (_: ExecutionException) {
        null
    }
}
