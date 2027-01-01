package io.github.llphxd.gittoolboxlite

import com.intellij.ide.plugins.DynamicPluginListener
import com.intellij.ide.plugins.IdeaPluginDescriptor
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

private val sessionKey = Key.create<InlineSession>("GitToolBoxLite.session")

class InlineListener : EditorFactoryListener, DynamicPluginListener {
    override fun editorCreated(event: EditorFactoryEvent) = attach(event.editor)

    override fun pluginLoaded(pluginDescriptor: IdeaPluginDescriptor) {
        if (pluginDescriptor.pluginId.idString == "io.github.llphxd.gittoolboxlite") {
            EditorFactory.getInstance().allEditors.forEach(::attach)
        }
    }

    private fun attach(editor: Editor) {
        val project = editor.project ?: return
        if (editor.editorKind != EditorKind.MAIN_EDITOR || editor.isViewer || project.isDefault ||
            project.isDisposed || editor.isDisposed || editor.getUserData(sessionKey) != null) return
        val session = InlineSession(editor, project)
        Disposer.register(project.service<InlineLifetime>(), session)
        editor.putUserData(sessionKey, session)
    }

    override fun editorReleased(event: EditorFactoryEvent) {
        event.editor.getUserData(sessionKey)?.let { Disposer.dispose(it) }
    }
}

// Each edit changes the cache key. Wait for a typing pause before encoding a snapshot.
private const val EDIT_PAUSE_MS = 500

private class InlineSession(private val editor: Editor, private val project: Project) : Disposable {
    private val app = ApplicationManager.getApplication()
    private val doc = editor.document
    private val files = FileDocumentManager.getInstance()
    private val blame = project.service<BlameService>()
    private var inlay: Inlay<*>? = null
    private var cancel: (() -> Unit)? = null
    private var closed = false
    private var published = false
    private var movedAt = 0L
    private val timer = Timer(CACHE_WAIT_MS) { lookup() }.apply { isRepeats = false }
    private val clock = Timer(60_000, null)
    private val focus = object : FocusAdapter() {
        override fun focusGained(e: FocusEvent) = refresh()
        override fun focusLost(e: FocusEvent) = reset(clearStatus = false)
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
                refresh(EDIT_PAUSE_MS)
            }
        }, this)
        app.messageBus.connect(this).subscribe(FileDocumentManagerListener.TOPIC, object : FileDocumentManagerListener {
            override fun beforeDocumentSaving(document: Document) {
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

    private fun reset(clearStatus: Boolean = true) {
        if (clearStatus && published && !project.isDisposed) {
            project.messageBus.syncPublisher(lineChanged).changed(editor, null)
            published = false
        }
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

    private fun refresh(initialDelayMs: Int = CACHE_WAIT_MS) {
        if (closed || editor.isDisposed || project.isDisposed) return
        reset()
        if (editor.contentComponent.isFocusOwner && wantsBlame()) {
            movedAt = System.nanoTime()
            timer.initialDelay = initialDelayMs
            timer.restart()
        }
    }

    private fun wantsBlame() = options().let { it.inline || it.statusBlame }

    private fun current(): LineKey? {
        if (closed || editor.isDisposed || project.isDisposed || !editor.contentComponent.isFocusOwner ||
            !wantsBlame() || !TrustedProjects.isProjectTrusted(project)) return null
        val file = files.getFile(doc)?.takeIf { it.isValid && it.isInLocalFileSystem } ?: return null
        return LineKey(file.path, doc.modificationStamp, editor.caretModel.logicalPosition.line)
    }

    private fun lookup() {
        val key = current() ?: return
        val file = files.getFile(doc) ?: return
        if (file.fileType.isBinary) return
        val count = doc.lineCount - if (doc.charsSequence.lastOrNull() == '\n') 1 else 0
        val dirty = files.isDocumentUnsaved(doc)
        val size = if (dirty) maxOf(file.length, doc.textLength.toLong()) else file.length
        val range = blameWindow(key.line, count, size) ?: return
        val remaining = remainingDelay(System.nanoTime() - movedAt)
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
        val snapshot = if (dirty) BlameSnapshot(doc.immutableCharSequence, file.charset,
            file.detectedLineSeparator ?: "\n", file.bom) else null
        cancel = blame.request(key, range, snapshot) { info ->
            if (current() == key) display(key, info)
        }
    }

    private fun display(key: LineKey, info: Blame) {
        val committed = info.hash.any { it != '0' }
        if (options().statusBlame) {
            project.messageBus.syncPublisher(lineChanged).changed(editor, info)
            published = true
        }
        if (!options().inline) return
        show(key, info, committed)
        if ("{time_ago}" in options().template && info.authorTime != null && committed) {
            clock.addActionListener {
                if (current() == key) show(key, info, committed) else reset()
            }
            clock.start()
        }
    }

    private fun show(key: LineKey, info: Blame, committed: Boolean) {
        val settings = options()
        val segments = info.inlineSegments(settings,
            DynamicBundle.getLocale().language == "zh").shortened()
        val offset = doc.getLineEndOffset(key.line)
        if ((inlay?.renderer as? Label)?.segments == segments && inlay?.isValid == true) return
        if (inlay != null) {
            inlay?.dispose()
        }
        inlay = editor.inlayModel.addAfterLineEndElement(offset, false,
            Label(segments, settings, if (committed) commentKey(editor, key.line, offset) else null))
    }

    override fun dispose() {
        closed = true
        if (editor.getUserData(sessionKey) === this) editor.putUserData(sessionKey, null)
        editor.contentComponent.removeFocusListener(focus)
        reset()
    }
}

// Only whitespace and comment tokens may occur on a muted line.
internal fun commentKey(editor: Editor, line: Int, end: Int): TextAttributesKey? {
    val doc = editor.document
    val chars = doc.charsSequence
    var offset = doc.getLineStartOffset(line)
    while (offset < end && chars[offset].isWhitespace()) offset++
    if (offset == end) return null
    val token = editor.highlighter.createIterator(offset)
    var comment: TextAttributesKey? = null
    while (offset < end) {
        if (token.atEnd() || token.start > offset || token.end <= offset) return null
        val key = token.textAttributesKeys.firstOrNull { it.isComment() } ?: return null
        if (comment == null) comment = key
        offset = token.end
        if (offset >= end) break
        while (offset < end && chars[offset].isWhitespace()) offset++
        while (!token.atEnd() && token.end <= offset) token.advance()
    }
    return comment
}

private fun TextAttributesKey.isComment(): Boolean =
    generateSequence(this) { it.fallbackAttributeKey }.take(12).any {
        it == DefaultLanguageHighlighterColors.LINE_COMMENT ||
            it == DefaultLanguageHighlighterColors.BLOCK_COMMENT ||
            it == DefaultLanguageHighlighterColors.DOC_COMMENT ||
            it.externalName.contains("COMMENT", ignoreCase = true)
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
