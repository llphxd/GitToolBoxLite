package io.github.llphxd.gittoolboxlite

import com.intellij.ide.trustedProjects.TrustedProjects
import com.intellij.openapi.Disposable
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.components.Service
import com.intellij.openapi.components.service
import com.intellij.openapi.editor.*
import com.intellij.openapi.editor.colors.EditorFontType
import com.intellij.openapi.editor.colors.TextAttributesKey
import com.intellij.openapi.editor.event.*
import com.intellij.openapi.editor.markup.TextAttributes
import com.intellij.openapi.fileEditor.FileDocumentManager
import com.intellij.openapi.fileEditor.FileDocumentManagerListener
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.Disposer
import com.intellij.openapi.util.Key
import com.intellij.ui.JBColor
import git4idea.repo.GitRepository
import java.awt.Graphics
import java.awt.Rectangle
import java.awt.event.FocusAdapter
import java.awt.event.FocusEvent
import javax.swing.Timer

@Service(Service.Level.PROJECT)
class InlineLifetime : Disposable {
    override fun dispose() {}
}

class InlineListener : EditorFactoryListener {
    private val key = Key.create<InlineSession>("GitToolBoxLite.session")

    override fun editorCreated(event: EditorFactoryEvent) {
        val editor = event.editor
        val project = editor.project ?: return
        if (editor.editorKind != EditorKind.MAIN_EDITOR || editor.isViewer || project.isDefault) return
        val session = InlineSession(editor, project)
        Disposer.register(project.service<InlineLifetime>(), session)
        editor.putUserData(key, session)
    }

    override fun editorReleased(event: EditorFactoryEvent) {
        event.editor.getUserData(key)?.let { Disposer.dispose(it) }
        event.editor.putUserData(key, null)
    }
}

private class InlineSession(private val editor: Editor, private val project: Project) : Disposable {
    private val app = ApplicationManager.getApplication()
    private val doc = editor.document
    private val files = FileDocumentManager.getInstance()
    private val blame = project.service<BlameService>()
    private var inlay: Inlay<*>? = null
    private var cancel: (() -> Unit)? = null
    private var closed = false
    private val hover = CommitHover(editor, project)
    private val timer = Timer(200) { lookup() }.apply { isRepeats = false }
    private val clock = Timer(60_000, null)
    private val focus = object : FocusAdapter() {
        override fun focusGained(e: FocusEvent) = refresh()
        override fun focusLost(e: FocusEvent) = reset()
    }

    init {
        app.messageBus.connect(this).subscribe(settingsChanged, SettingsListener {
            refresh()
        })
        editor.contentComponent.addFocusListener(focus)
        editor.caretModel.addCaretListener(object : CaretListener {
            override fun caretPositionChanged(event: CaretEvent) {
                if (event.oldPosition.line != event.newPosition.line) refresh()
            }
        }, this)
        doc.addDocumentListener(object : DocumentListener {
            override fun documentChanged(event: DocumentEvent) {
                reset()
            }
        }, this)
        app.messageBus.connect(this).subscribe(FileDocumentManagerListener.TOPIC, object : FileDocumentManagerListener {
            override fun afterDocumentSaved(document: Document) {
                if (doc === document) app.invokeLater { refresh() }
            }
        })
        project.messageBus.connect(this).subscribe(GitRepository.GIT_REPO_CHANGE, git4idea.repo.GitRepositoryChangeListener {
            app.invokeLater {
                refresh()
            }
        })
        refresh()
    }

    private fun reset() {
        hover.clear()
        timer.stop()
        clock.stop()
        clock.actionListeners.forEach(clock::removeActionListener)
        cancel?.invoke()
        cancel = null
        inlay?.dispose()
        inlay = null
    }

    private fun refresh() {
        if (closed || editor.isDisposed || project.isDisposed) return
        reset()
        if (editor.contentComponent.isFocusOwner && options().inline) {
            timer.initialDelay = options().delay
            timer.restart()
        }
    }

    private fun current(): LineKey? {
        if (closed || editor.isDisposed || project.isDisposed || !editor.contentComponent.isFocusOwner ||
            !options().inline || !TrustedProjects.isProjectTrusted(project) || files.isDocumentUnsaved(doc)) return null
        val file = files.getFile(doc)?.takeIf { it.isValid && it.isInLocalFileSystem } ?: return null
        return LineKey(file.path, doc.modificationStamp, editor.caretModel.logicalPosition.line)
    }

    private fun lookup() {
        val key = current() ?: return
        val file = files.getFile(doc) ?: return
        if (file.fileType.isBinary) return
        val count = doc.lineCount - if (doc.charsSequence.lastOrNull() == '\n') 1 else 0
        val range = blameWindow(key.line, count, file.length) ?: return
        cancel = blame.request(key, range) { info ->
            if (current() == key) {
                show(key, info)
                if ("{time_ago}" in options().template && info.authorTime != null && !info.hash.all { it == '0' }) {
                    clock.addActionListener {
                        if (current() == key) show(key, info) else reset()
                    }
                    clock.start()
                }
            }
        }
    }

    private fun show(key: LineKey, info: Blame) {
        val label = info.displayLabel()
        val offset = doc.getLineEndOffset(key.line)
        val text = "    " + if (label.length > 96) label.take(95) + "…" else label
        if ((inlay?.renderer as? Label)?.text == text && inlay?.isValid == true) return
        inlay?.dispose()
        hover.clear()
        inlay = editor.inlayModel.addAfterLineEndElement(offset, false,
            Label(text, commentKey(editor, key.line, offset)))
        if (options().hover && info.hash.any { it != '0' }) inlay?.let { hover.attach(it, info) }
    }

    override fun dispose() {
        closed = true
        editor.contentComponent.removeFocusListener(focus)
        reset()
    }
}

// Inspect the last non-space token, including comments following executable code.
internal fun commentKey(editor: Editor, line: Int, end: Int): TextAttributesKey? {
    val doc = editor.document
    val start = doc.getLineStartOffset(line)
    val chars = doc.charsSequence
    var offset = end - 1
    while (offset >= start && chars[offset].isWhitespace()) offset--
    if (offset < start) return null
    val token = editor.highlighter.createIterator(offset)
    if (token.atEnd()) return null
    return token.textAttributesKeys.firstOrNull { key ->
        generateSequence(key) { it.fallbackAttributeKey }.take(12).any {
            it == DefaultLanguageHighlighterColors.LINE_COMMENT ||
                it == DefaultLanguageHighlighterColors.BLOCK_COMMENT ||
                it == DefaultLanguageHighlighterColors.DOC_COMMENT ||
                it.externalName.contains("COMMENT", ignoreCase = true)
        }
    }
}

private class Label(val text: String, private val comment: TextAttributesKey?) : EditorCustomElementRenderer {
    private fun font(editor: Editor) = editor.colorsScheme.getFont(EditorFontType.PLAIN)
    override fun calcWidthInPixels(inlay: Inlay<*>): Int =
        inlay.editor.contentComponent.getFontMetrics(font(inlay.editor)).stringWidth(text).coerceAtLeast(1)

    override fun paint(inlay: Inlay<*>, g: Graphics, targetRegion: Rectangle, textAttributes: TextAttributes) {
        val copy = g.create()
        try {
            copy.font = font(inlay.editor)
            copy.color = comment?.let { inlay.editor.colorsScheme.getAttributes(it)?.foregroundColor } ?: JBColor.GRAY
            copy.drawString(text, targetRegion.x, targetRegion.y + inlay.editor.ascent)
        } finally {
            copy.dispose()
        }
    }
}
