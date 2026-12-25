package io.github.llphxd.gittoolboxlite

import com.intellij.codeInsight.hint.HintManager
import com.intellij.execution.ExecutionException
import com.intellij.execution.configurations.GeneralCommandLine
import com.intellij.execution.process.CapturingProcessHandler
import com.intellij.ide.trustedProjects.TrustedProjects
import com.intellij.openapi.actionSystem.*
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.fileEditor.FileDocumentManager
import com.intellij.openapi.progress.ProgressIndicator
import com.intellij.openapi.progress.Task
import com.intellij.openapi.ui.popup.JBPopupFactory
import com.intellij.ui.SimpleListCellRenderer
import javax.swing.JList
import git4idea.GitUtil

class LineHistory : com.intellij.openapi.project.DumbAwareAction() {
    override fun actionPerformed(event: AnActionEvent) {
        event.getData(CommonDataKeys.EDITOR)?.let { showLineHistory(it) }
    }
}

internal fun showLineHistory(editor: Editor) {
    val owner = editor.project ?: return
    if (owner.isDisposed || editor.isDisposed || !TrustedProjects.isProjectTrusted(owner)) return
    val doc = editor.document
    val manager = FileDocumentManager.getInstance()
    val file = manager.getFile(doc)?.takeIf { it.isInLocalFileSystem } ?: return
    fun hint(key: String) = HintManager.getInstance().showInformationHint(editor, msg(key))
    if (manager.isDocumentUnsaved(doc)) return hint("save")
    val stamp = doc.modificationStamp
    val line = editor.caretModel.logicalPosition.line + 1
    val dir = file.parent?.path ?: return
    val path = file.path
    val name = file.name
    fun current() = !owner.isDisposed && !editor.isDisposed && editor.contentComponent.isShowing &&
        file.isValid && file.path == path && doc.modificationStamp == stamp &&
        editor.caretModel.logicalPosition.line + 1 == line && TrustedProjects.isProjectTrusted(owner)

    object : Task.Backgroundable(owner, msg("history"), true) {
        private var rows = emptyList<Blame>()
        private var failure = "unavailable"

        override fun run(indicator: ProgressIndicator) {
            val started = System.nanoTime()
            fun git(directory: String, vararg args: String): String? {
                indicator.checkCanceled()
                val remaining = 5000 - ((System.nanoTime() - started) / 1_000_000).toInt()
                if (remaining <= 0) {
                    failure = "history.timeout"
                    return null
                }
                val command = GeneralCommandLine(gitPath(owner), "--no-pager", "-c", "core.quotePath=false", *args)
                    .withWorkDirectory(directory).withCharset(Charsets.UTF_8).withEnvironment("GIT_NO_LAZY_FETCH", "1")
                return try {
                    val result = CapturingProcessHandler(command).runProcessWithProgressIndicator(indicator, remaining, true)
                    indicator.checkCanceled()
                    if (result.isTimeout) failure = "history.timeout"
                    result.stdout.takeIf { !result.isTimeout && result.exitCode == 0 }
                } catch (_: ExecutionException) { null }
            }
            val blame = git(dir, "blame", NO_TEXTCONV, "--porcelain", "-L", "$line,$line", "--", name) ?: return
            val start = historyStart(blame) ?: run { failure = "history.empty"; return }
            val root = git(dir, "rev-parse", "--show-toplevel")?.trimEnd('\r', '\n') ?: return
            rows = parseHistory(git(root, *start.logArgs().toTypedArray()) ?: return)
            if (rows.isEmpty()) failure = "history.empty"
        }

        override fun onSuccess() {
            if (!current()) return
            if (rows.isEmpty()) return hint(failure)
            val renderer = object : SimpleListCellRenderer<Blame>() {
                override fun customize(list: JList<out Blame>, value: Blame, index: Int, selected: Boolean, hasFocus: Boolean) {
                    text = value.render("{date_slash}   {hash}   {author} • {message}", "", true, false).take(110)
                }
            }
            JBPopupFactory.getInstance().createPopupChooserBuilder(rows)
                .setTitle(msg("history.title", line.toString()))
                .setRenderer(renderer)
                .setItemChosenCallback { entry ->
                    if (current()) GitUtil.showSubmittedFiles(owner, entry.hash, file, false, false)
                }.createPopup().showInBestPositionFor(editor)
        }
    }.queue()
}
