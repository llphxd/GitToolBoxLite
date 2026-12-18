package io.github.llphxd.gittoolboxlite

import com.intellij.execution.ExecutionException
import com.intellij.execution.configurations.GeneralCommandLine
import com.intellij.execution.process.CapturingProcessHandler
import com.intellij.ide.BrowserUtil
import com.intellij.ide.trustedProjects.TrustedProjects
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.components.service
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.editor.Inlay
import com.intellij.openapi.fileEditor.FileDocumentManager
import com.intellij.openapi.ide.CopyPasteManager
import com.intellij.openapi.progress.EmptyProgressIndicator
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.popup.JBPopup
import com.intellij.openapi.ui.popup.JBPopupFactory
import com.intellij.ui.awt.RelativePoint
import com.intellij.ui.components.JBLabel
import com.intellij.ui.components.JBScrollPane
import com.intellij.ui.components.JBTextArea
import com.intellij.util.ui.JBUI
import git4idea.GitUtil
import java.awt.BorderLayout
import java.awt.FlowLayout
import java.awt.Point
import java.awt.datatransfer.StringSelection
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import javax.swing.*

internal fun copyText(text: String) = CopyPasteManager.getInstance().setContents(StringSelection(text))

internal data class CommitKey(val directory: String, val hash: String)
internal data class CommitDetails(val body: String, val link: CommitLink?)

internal class CommitHover(private val editor: Editor, private val project: Project) : MouseAdapter() {
    private val component = editor.contentComponent
    private var target: Inlay<*>? = null
    private var commit: Blame? = null
    private var popup: JBPopup? = null
    private var loading: EmptyProgressIndicator? = null
    private val delay = Timer(400) { load() }.apply { isRepeats = false }
    private val leave = Timer(250) {
        if (popup?.content?.getMousePosition(true) == null) dismiss()
    }.apply { isRepeats = false }

    fun attach(inlay: Inlay<*>, info: Blame) {
        delay.initialDelay = options().hoverDelay
        target = inlay
        commit = info
        component.addMouseMotionListener(this)
        component.addMouseListener(this)
    }

    override fun mouseMoved(e: MouseEvent) {
        if (target?.bounds?.contains(e.point) != true) {
            mouseExited(e)
            return
        }
        leave.stop()
        if (!delay.isRunning && loading == null && popup?.isVisible != true) delay.start()
    }

    override fun mouseExited(e: MouseEvent) {
        delay.stop()
        loading?.cancel()
        loading = null
        if (popup != null && !leave.isRunning) leave.start()
    }

    private fun dismiss() {
        leave.stop()
        popup?.cancel()
        popup = null
    }

    fun clear() {
        delay.stop()
        loading?.cancel()
        loading = null
        dismiss()
        component.removeMouseMotionListener(this)
        component.removeMouseListener(this)
        target = null
        commit = null
    }

    private fun active() = !editor.isDisposed && !project.isDisposed && target?.isValid == true &&
        component.isShowing && options().inline && options().hover && TrustedProjects.isProjectTrusted(project)

    private fun load() {
        if (!active()) return
        val info = commit ?: return
        val file = FileDocumentManager.getInstance().getFile(editor.document) ?: return
        val dir = file.parent?.path ?: return
        val cache = project.service<BlameService>().details
        val key = CommitKey(dir, info.hash)
        cache[key]?.let {
            showDetails(info, file, it)
            return
        }
        val gitlab = options().gitlab
        val indicator = EmptyProgressIndicator()
        loading = indicator
        val app = ApplicationManager.getApplication()
        app.executeOnPooledThread {
            fun git(vararg args: String): String? {
                if (indicator.isCanceled) return null
                val command = GeneralCommandLine(gitPath(project), "--no-pager", *args)
                    .withWorkDirectory(dir).withCharset(Charsets.UTF_8)
                    .withEnvironment("GIT_NO_LAZY_FETCH", "1")
                return try {
                    val result = CapturingProcessHandler(command).runProcessWithProgressIndicator(indicator, 3000, true)
                    result.stdout.trim().takeIf { !result.isTimeout && result.exitCode == 0 }
                } catch (_: ExecutionException) { null }
            }
            val body = git("show", "-s", "--no-show-signature", "--format=%B", info.hash)?.take(4096)
            val link = git("remote", "get-url", "origin")?.let { commitLink(it, info.hash, gitlab) }
            app.invokeLater {
                if (loading !== indicator) return@invokeLater
                loading = null
                if (!active() || !file.isValid || file.parent?.path != dir) return@invokeLater
                val details = CommitDetails(body.orEmpty().ifBlank { info.summary }, link)
                if (body != null) cache[key] = details
                showDetails(info, file, details)
            }
        }
    }

    private fun showDetails(info: Blame, file: VirtualFile, details: CommitDetails) {
        val bounds = target?.bounds ?: return
        val content = JPanel(BorderLayout(0, 8)).apply { border = JBUI.Borders.empty(12) }
        val title = info.render("{author}   ·   {date_slash}   ·   {hash}", "", true, false)
        content.add(JBLabel().apply {
            putClientProperty("html.disable", true)
            text = title.take(100)
        }, BorderLayout.NORTH)
        val text = JBTextArea(details.body, 4, 36).apply {
            lineWrap = true
            wrapStyleWord = true
            isEditable = false
            isFocusable = false
            caretPosition = 0
        }
        content.add(JBScrollPane(text), BorderLayout.CENTER)
        val actions = JPanel(java.awt.GridLayout(0, 1))
        var buttons = JPanel(FlowLayout(FlowLayout.LEADING, 4, 0))
        fun button(key: String, vararg args: String, action: () -> Unit) {
            buttons.add(JButton(msg(key, *args)).apply {
                isFocusable = false
                addActionListener {
                    dismiss()
                    if (active() && commit === info && file.isValid) action()
                }
            })
        }
        button("copy.author") { copyCommit(project, file, info.hash, "%an") }
        button("copy.summary") { copyCommit(project, file, info.hash, "%s") }
        button("copy.full") { copyCommit(project, file, info.hash) }
        actions.add(buttons)
        buttons = JPanel(FlowLayout(FlowLayout.LEADING, 4, 0))
        button("copy.hash") { copyText(info.hash) }
        button("changes") { GitUtil.showSubmittedFiles(project, info.hash, file, false, false) }
        button("history") { showLineHistory(editor) }
        details.link?.let { link -> button("open.commit", link.provider) { BrowserUtil.browse(link.url) } }
        actions.add(buttons)
        content.add(actions, BorderLayout.SOUTH)
        content.addMouseListener(object : MouseAdapter() {
            override fun mouseExited(e: MouseEvent) { leave.restart() }
        })
        popup = JBPopupFactory.getInstance().createComponentPopupBuilder(content, null)
            .setFocusable(false).setRequestFocus(false).setCancelOnClickOutside(true)
            .setCancelOnWindowDeactivation(true).createPopup()
        popup?.show(RelativePoint(component, Point(bounds.x, bounds.y + bounds.height + 2)))
    }
}

// Fetch the full message only on explicit request. The hover cache is truncated.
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
