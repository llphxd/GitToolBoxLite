package io.github.llphxd.gittoolboxlite

import com.intellij.execution.ExecutionException
import com.intellij.execution.configurations.GeneralCommandLine
import com.intellij.execution.process.CapturingProcessHandler
import com.intellij.openapi.progress.ProgressIndicator
import com.intellij.openapi.project.Project
import git4idea.config.GitExecutableManager

internal fun gitPath(project: Project) = GitExecutableManager.getInstance().getPathToGit(project)

// An immutable editor snapshot lives only for the duration of an unsaved query.
// Encode off the EDT and preserve the file representation Git compares against HEAD.
internal class BlameSnapshot(private val text: CharSequence, private val charset: java.nio.charset.Charset,
                             private val separator: String, private val bom: ByteArray?) {
    fun bytes(): ByteArray? {
        val raw = text.toString()
        val content = (if (separator == "\n") raw else raw.replace("\n", separator)).toByteArray(charset)
        if (content.size + (bom?.size ?: 0) > AUTO_LIMIT) return null
        return if (bom == null) content else bom + content
    }
}

internal fun queryBlock(project: Project, dir: String, name: String, oneBased: IntRange,
                        indicator: ProgressIndicator, snapshot: BlameSnapshot? = null): Map<Int, Blame>? {
    indicator.checkCanceled()
    val input = if (snapshot != null) snapshot.bytes() ?: return null else null
    indicator.checkCanceled()
    val command = GeneralCommandLine(gitPath(project), "--no-pager", "blame", NO_TEXTCONV, "--porcelain")
    if (input != null) command.addParameters("--contents", "-")
    command.withParameters("-L", "${oneBased.first},${oneBased.last}", "--", name)
        .withWorkDirectory(dir).withCharset(Charsets.UTF_8).withEnvironment("LC_ALL", "C")
        .withEnvironment("GIT_NO_LAZY_FETCH", "1")
    return try {
        val handler = CapturingProcessHandler(command)
        // Drain stdout concurrently so large stdin writes stay cancellable and time bounded.
        if (input != null) handler.executeTask {
            try {
                handler.processInput.use { it.write(input) }
            } catch (_: java.io.IOException) {
                // Git can close stdin early on cancellation or an invalid path.
            }
        }
        val result = handler.runProcessWithProgressIndicator(indicator, 5000, true)
        indicator.checkCanceled()
        when {
            result.isTimeout -> null
            result.exitCode == 0 -> parseBlock(result.stdout)
            result.stderr.startsWith("fatal: no such path") ||
                result.stderr.startsWith("fatal: not a git repository") -> emptyMap()
            else -> null
        }
    } catch (_: ExecutionException) {
        null
    }
}
