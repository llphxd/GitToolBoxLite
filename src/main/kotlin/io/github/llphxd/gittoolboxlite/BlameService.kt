package io.github.llphxd.gittoolboxlite

import com.intellij.openapi.Disposable
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.components.Service
import com.intellij.openapi.progress.EmptyProgressIndicator
import com.intellij.openapi.project.Project
import com.intellij.util.concurrency.AppExecutorUtil
import git4idea.repo.GitRepository
import git4idea.repo.GitRepositoryChangeListener
import java.io.File

// Requests, callbacks and cache access are confined to the EDT.
@Service(Service.Level.PROJECT)
class BlameService(private val project: Project) : Disposable {
    private val app = ApplicationManager.getApplication()
    private val pool = AppExecutorUtil.createBoundedApplicationPoolExecutor("GitToolBoxLite.Blame", 2)
    private val cache = LineCache<Blame>(2048)
    private val misses = LineCache<Boolean>(128, 5_000_000_000L)
    internal val details = TimedCache<CommitKey, CommitDetails>(64)
    private val pending = mutableMapOf<Block, Request>()

    private data class Block(val file: LineKey, val range: IntRange)
    private class Request {
        val indicator = EmptyProgressIndicator()
        val callbacks = mutableMapOf<(Blame) -> Unit, Int>()
    }

    init {
        app.messageBus.connect(this).subscribe(settingsChanged, SettingsListener { invalidate() })
        project.messageBus.connect(this).subscribe(GitRepository.GIT_REPO_CHANGE,
            GitRepositoryChangeListener { repository ->
                val root = repository.root.path
                app.invokeLater { if (!project.isDisposed) invalidate(root) }
            })
    }

    private fun invalidate(root: String? = null) {
        fun affected(path: String) = root == null || withinRoot(path, root)
        cache.removeMatching { affected(it.path) }
        misses.removeMatching { affected(it.path) }
        details.removeMatching { affected(it.directory) }
        pending.entries.removeIf { (block, job) ->
            if (!affected(block.file.path)) return@removeIf false
            job.indicator.cancel()
            job.callbacks.clear()
            true
        }
    }

    // EDT only. A miss here must never enqueue a Git process.
    internal fun cached(key: LineKey): Blame? = cache[key]

    internal fun request(key: LineKey, range: IntRange, snapshot: BlameSnapshot?, show: (Blame) -> Unit): (() -> Unit)? {
        if (project.isDisposed || pool.isShutdown) return null
        cache[key]?.let { show(it); return null }
        val file = key.copy(line = -1)
        if (misses[file] != null) return null
        val block = Block(file, range)
        val job = pending.getOrPut(block) {
            val request = Request()
            pool.execute {
                if (request.indicator.isCanceled) return@execute
                val path = File(key.path)
                var result: Map<Int, Blame>? = null
                try {
                    result = queryBlock(project, path.parent, path.name,
                        (range.first + 1)..(range.last + 1), request.indicator, snapshot)
                } finally {
                    app.invokeLater { complete(block, request, result) }
                }
            }
            request
        }
        job.callbacks[show] = key.line
        return {
            job.callbacks.remove(show)
            if (job.callbacks.isEmpty() && pending.remove(block, job)) job.indicator.cancel()
        }
    }

    private fun complete(block: Block, job: Request, result: Map<Int, Blame>?) {
        if (!pending.remove(block, job) || result == null || project.isDisposed) return
        if (result.isEmpty()) misses[block.file] = true
        for ((line, label) in result) cache[block.file.copy(line = line)] = label
        job.callbacks.forEach { (show, line) -> result[line]?.let(show) }
        job.callbacks.clear()
    }

    override fun dispose() {
        invalidate()
        pool.shutdownNow()
    }
}
