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
import com.intellij.openapi.project.Project
import git4idea.config.GitExecutableManager
import com.intellij.openapi.progress.Task
import com.intellij.openapi.util.text.StringUtil

class ShowLine : AnAction() {
    override fun actionPerformed(event: AnActionEvent) {
        val editor = event.getData(CommonDataKeys.EDITOR) ?: return
        val owner = editor.project ?: return
        if (!TrustedProjects.isProjectTrusted(owner)) return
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
                message = queryBlock(owner, dir, name, line..line, indicator)?.get(line - 1)?.displayLabel() ?: message
            }

            override fun onSuccess() {
                if (!owner.isDisposed && !editor.isDisposed && editor.contentComponent.isShowing &&
                    file.isValid && file.name == name && file.parent?.path == dir && TrustedProjects.isProjectTrusted(owner) &&
                    doc.modificationStamp == stamp &&
                    editor.caretModel.logicalPosition.line + 1 == line) hint(editor, message)
            }
        }.queue()
    }

    private fun hint(editor: Editor, text: String) {
        HintManager.getInstance().showInformationHint(editor, StringUtil.escapeXmlEntities(text.take(240)))
    }
}

internal fun gitPath(project: Project) = GitExecutableManager.getInstance().getPathToGit(project)

internal fun queryBlock(project: Project, dir: String, name: String, oneBased: IntRange,
                        indicator: ProgressIndicator): Map<Int, Blame>? {
    indicator.checkCanceled()
    val command = GeneralCommandLine(gitPath(project), "--no-pager", "blame", "--porcelain",
        "-L", "${oneBased.first},${oneBased.last}", "--", name)
        .withWorkDirectory(dir).withCharset(Charsets.UTF_8).withEnvironment("LC_ALL", "C")
        .withEnvironment("GIT_NO_LAZY_FETCH", "1")
    return try {
        val result = CapturingProcessHandler(command).runProcessWithProgressIndicator(indicator, 5000, true)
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
