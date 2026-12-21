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
import com.intellij.DynamicBundle
import java.awt.Color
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
    private var movedAt = 0L
    private val timer = Timer(CACHE_WAIT_MS) { lookup() }.apply { isRepeats = false }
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
        project.messageBus.connect(this).subscribe(GitRepository.GIT_REPO_CHANGE, git4idea.repo.GitRepositoryChangeListener { repository ->
            val root = repository.root.path
            app.invokeLater {
                if (!closed && files.getFile(doc)?.let { withinRoot(it.path, root) } == true) refresh()
            }
        })
        refresh()
    }

    private fun reset() {
        if (inlay != null) hover.clear()
        timer.stop()
        if (clock.isRunning) {
            clock.stop()
            clock.actionListeners.forEach(clock::removeActionListener)
        }
        cancel?.invoke()
        cancel = null
        inlay?.dispose()
        inlay = null
    }

    private fun refresh() {
        if (closed || editor.isDisposed || project.isDisposed) return
        reset()
        if (editor.contentComponent.isFocusOwner && options().inline) {
            movedAt = System.nanoTime()
            timer.initialDelay = CACHE_WAIT_MS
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
        val remaining = remainingDelay(options().delay, System.nanoTime() - movedAt)
        if (remaining > 0) {
            val hit = blame.cached(key)
            if (hit != null) display(key, hit)
            else {
                timer.initialDelay = remaining
                timer.restart()
            }
            return
        }
        // Recheck the cache inside request: another editor may have filled it.
        cancel = blame.request(key, range) { info ->
            if (current() == key) display(key, info)
        }
    }

    private fun display(key: LineKey, info: Blame) {
        val committed = info.hash.any { it != '0' }
        if (!committed && !options().showUncommitted) return
        show(key, info)
        if ("{time_ago}" in options().template && info.authorTime != null && committed) {
            clock.addActionListener {
                if (current() == key) show(key, info) else reset()
            }
            clock.start()
        }
    }

    private fun show(key: LineKey, info: Blame) {
        val settings = options()
        val segments = info.segments(settings.template, msg("uncommitted"), settings.hash,
            DynamicBundle.getLocale().language == "zh").shortened()
        val offset = doc.getLineEndOffset(key.line)
        if ((inlay?.renderer as? Label)?.segments == segments && inlay?.isValid == true) return
        if (inlay != null) {
            hover.clear()
            inlay?.dispose()
        }
        inlay = editor.inlayModel.addAfterLineEndElement(offset, false,
            Label(segments, settings, commentKey(editor, key.line, offset)))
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

private class Label(val segments: List<Segment>, settings: Options, private val comment: TextAttributesKey?) : EditorCustomElementRenderer {
    private val colors = segments.map { settings.color(it.part) }
    private fun font(editor: Editor) = editor.colorsScheme.getFont(EditorFontType.ITALIC)
    override fun calcWidthInPixels(inlay: Inlay<*>): Int {
        val metrics = inlay.editor.contentComponent.getFontMetrics(font(inlay.editor))
        return metrics.stringWidth("    ") + segments.sumOf { metrics.stringWidth(it.text) } + metrics.charWidth(' ')
    }

    override fun paint(inlay: Inlay<*>, g: Graphics, targetRegion: Rectangle, textAttributes: TextAttributes) {
        val copy = g.create()
        try {
            copy.font = font(inlay.editor)
            val metrics = copy.fontMetrics
            val muted = comment?.let { inlay.editor.colorsScheme.getAttributes(it)?.foregroundColor ?: Color.GRAY }
            copy.drawSegments(segments, targetRegion.x + metrics.stringWidth("    "),
                targetRegion.y + inlay.editor.ascent) { muted ?: colors[it] }
        } finally {
            copy.dispose()
        }
    }
}

internal inline fun Graphics.drawSegments(segments: List<Segment>, start: Int, baseline: Int, colorAt: (Int) -> Color) {
    val metrics = fontMetrics
    var x = start
    for ((index, segment) in segments.withIndex()) {
        color = colorAt(index)
        drawString(segment.text, x, baseline)
        x += metrics.stringWidth(segment.text)
    }
}
