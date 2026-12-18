package io.github.llphxd.gittoolboxlite

import com.intellij.ide.trustedProjects.TrustedProjects
import com.intellij.codeInsight.hint.HintManager
import com.intellij.execution.ExecutionException
import com.intellij.execution.configurations.GeneralCommandLine
import com.intellij.execution.process.CapturingProcessHandler
import com.intellij.openapi.actionSystem.*
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.fileEditor.FileDocumentManager
import com.intellij.openapi.progress.ProgressIndicator
import com.intellij.openapi.progress.Task
import com.intellij.openapi.util.text.StringUtil

class ShowLine : AnAction() {
    override fun actionPerformed(event: AnActionEvent) {
        val editor = event.getData(CommonDataKeys.EDITOR) ?: return
        if (!TrustedProjects.isProjectTrusted(editor.project ?: return)) return
        val doc = editor.document
        val manager = FileDocumentManager.getInstance()
        val file = manager.getFile(doc)?.takeIf { it.isInLocalFileSystem } ?: return
        if (manager.isDocumentUnsaved(doc)) return hint(editor, msg("save"))
        val stamp = doc.modificationStamp
        val line = editor.caretModel.logicalPosition.line + 1
        val dir = file.parent?.path ?: return
        val name = file.name
        object : Task.Backgroundable(event.project, "GitToolBoxLite", true) {
            private var message = msg("unavailable")
            override fun run(indicator: ProgressIndicator) {
                message = queryLine(dir, name, line, indicator) ?: message
            }

            override fun onSuccess() {
                if (!editor.isDisposed && doc.modificationStamp == stamp &&
                    editor.caretModel.logicalPosition.line + 1 == line) hint(editor, message)
            }
        }.queue()
    }

    private fun hint(editor: Editor, text: String) {
        HintManager.getInstance().showInformationHint(editor, StringUtil.escapeXmlEntities(text.take(240)))
    }
}

internal fun queryLine(dir: String, name: String, line: Int, indicator: ProgressIndicator): String? {
    indicator.checkCanceled()
    val command = GeneralCommandLine("git", "--no-pager", "blame", "--line-porcelain",
        "-L", "$line,$line", "--", name).withWorkDirectory(dir).withCharset(Charsets.UTF_8)
    return try {
        val result = CapturingProcessHandler(command).runProcessWithProgressIndicator(indicator, 5000, true)
        if (!result.isTimeout && result.exitCode == 0) parseBlame(result.stdout)?.label(msg("uncommitted"), options().hash)?.take(240) else null
    } catch (_: ExecutionException) {
        null
    }
}
