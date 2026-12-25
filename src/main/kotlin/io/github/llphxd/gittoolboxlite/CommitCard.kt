package io.github.llphxd.gittoolboxlite

import com.intellij.execution.ExecutionException
import com.intellij.execution.configurations.GeneralCommandLine
import com.intellij.execution.process.CapturingProcessHandler
import com.intellij.ide.BrowserUtil
import com.intellij.ide.trustedProjects.TrustedProjects
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.ide.CopyPasteManager
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.popup.JBPopup
import com.intellij.openapi.ui.popup.JBPopupFactory
import com.intellij.ui.components.JBLabel
import com.intellij.ui.components.JBScrollPane
import com.intellij.ui.components.JBTextArea
import com.intellij.util.ui.JBUI
import git4idea.GitUtil
import java.awt.BorderLayout
import java.awt.FlowLayout
import java.awt.datatransfer.StringSelection
import javax.swing.*
import com.intellij.ui.components.ActionLink
import com.intellij.openapi.util.IconLoader
import java.awt.Font

internal fun copyText(text: String) = CopyPasteManager.getInstance().setContents(StringSelection(text))

internal data class CommitKey(val directory: String, val hash: String)
internal data class CommitDetails(val body: String, val link: CommitLink?, val email: String = "")

internal fun showDetails(editor: Editor, file: VirtualFile, line: Int, info: Blame, details: CommitDetails) {
    val project = editor.project ?: return
    val panel = JPanel(BorderLayout(0, JBUI.scale(12))).apply { border = JBUI.Borders.empty(12, 14) }
    fun label(value: String) = JBLabel().apply {
        putClientProperty("html.disable", true)
        text = value
    }
    val header = JPanel(BorderLayout(14, 9))
    header.add(label("Blame").apply {
        icon = IconLoader.getIcon("/META-INF/lite.svg", ShowLine::class.java)
        font = font.deriveFont(Font.BOLD)
    }, BorderLayout.WEST)
    header.add(label("${file.name.take(48)}:${line + 1}"), BorderLayout.CENTER)
    header.add(JSeparator(), BorderLayout.SOUTH)
    panel.add(header, BorderLayout.NORTH)
    val body = JPanel(BorderLayout(14, 10))
    val identity = info.author + details.email.takeIf { it.isNotEmpty() }?.let { " <$it>" }.orEmpty()
    val meta = JPanel(BorderLayout(16, 0))
    meta.add(label(identity.take(56)), BorderLayout.CENTER)
    meta.add(label(info.render("{date_slash}", "", false, false)), BorderLayout.EAST)
    body.add(meta, BorderLayout.NORTH)
    val text = JBTextArea(details.body, 3, 38).apply {
        font = meta.font
        lineWrap = true
        wrapStyleWord = true
        isEditable = false
        isOpaque = false
        caretPosition = 0
        caret.isVisible = false
    }
    body.add(JBScrollPane(text).apply {
        border = JBUI.Borders.empty()
        viewport.isOpaque = false
        isOpaque = false
    }, BorderLayout.CENTER)
    panel.add(body, BorderLayout.CENTER)
    val actions = JPanel(FlowLayout(FlowLayout.LEADING, JBUI.scale(12), 0))
    lateinit var popup: JBPopup
    fun link(title: String, run: () -> Unit) {
        actions.add(ActionLink(title) {
            popup.cancel()
            if (!project.isDisposed && !editor.isDisposed && file.isValid && TrustedProjects.isProjectTrusted(project)) run()
        })
    }
    link(info.hash.take(8)) { details.link?.let { BrowserUtil.browse(it.url) } ?: copyText(info.hash) }
    link(msg("git.log")) { showGitLog(project, file, info.hash) }
    link(msg("changes")) { GitUtil.showSubmittedFiles(project, info.hash, file, false, false) }
    link(msg("copy.hash")) { copyText(info.hash) }
    link("…") {
        val items = listOf("copy.author", "copy.summary", "copy.full")
        JBPopupFactory.getInstance().createPopupChooserBuilder(items.map { msg(it) })
            .setItemChosenCallback { selected ->
                when (selected) {
                    msg("copy.author") -> copyCommit(project, file, info.hash, "%an")
                    msg("copy.summary") -> copyCommit(project, file, info.hash, "%s")
                    else -> copyCommit(project, file, info.hash)
                }
            }.createPopup().showInBestPositionFor(editor)
    }
    panel.add(actions, BorderLayout.SOUTH)
    popup = JBPopupFactory.getInstance().createComponentPopupBuilder(panel, actions.getComponent(0) as JComponent)
        .setFocusable(true).setRequestFocus(true).setCancelOnClickOutside(true)
        .setCancelOnWindowDeactivation(true).setResizable(true).createPopup()
    popup.showInBestPositionFor(editor)
}

// Fetch the full message only on explicit request. The preview is truncated.
private fun copyCommit(project: Project, file: VirtualFile, hash: String, format: String = "fuller") {
    val dir = file.parent?.path ?: return
    object : com.intellij.openapi.progress.Task.Backgroundable(project, msg("copy.full"), true) {
        private var content: String? = null
        override fun run(indicator: com.intellij.openapi.progress.ProgressIndicator) {
            val command = GeneralCommandLine(gitPath(project), "--no-pager", "show", "-s", "--no-show-signature",
                "--no-notes", "--format=$format", hash).withWorkDirectory(dir).withCharset(Charsets.UTF_8)
                .withEnvironment("GIT_NO_LAZY_FETCH", "1")
            try {
                val result = CapturingProcessHandler(command).runProcessWithProgressIndicator(indicator, 5000, true)
                if (!result.isTimeout && result.exitCode == 0) content = result.stdout.trimEnd()
            } catch (_: ExecutionException) { }
        }
        override fun onSuccess() {
            if (project.isDisposed || !file.isValid || file.parent?.path != dir || !TrustedProjects.isProjectTrusted(project)) return
            content?.let { copyText(it) } ?: com.intellij.openapi.ui.Messages.showErrorDialog(project, msg("copy.failed"), "GitToolBoxLite")
        }
    }.queue()
}
