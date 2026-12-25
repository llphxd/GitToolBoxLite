package io.github.llphxd.gittoolboxlite

import com.intellij.openapi.editor.Editor
import com.intellij.openapi.fileEditor.FileEditorManagerEvent
import com.intellij.openapi.fileEditor.FileEditorManagerListener
import com.intellij.openapi.project.Project
import com.intellij.openapi.wm.StatusBar
import com.intellij.openapi.wm.StatusBarWidget
import com.intellij.openapi.wm.StatusBarWidgetFactory
import com.intellij.util.Consumer
import com.intellij.util.messages.Topic
import java.awt.event.MouseEvent

internal fun interface LineListener {
    fun changed(editor: Editor, info: Blame?)
}

internal val lineChanged = Topic.create("GitToolBoxLite current line", LineListener::class.java)
private const val BLAME_ID = "GitToolBoxLite.Blame"

class BlameFactory : StatusBarWidgetFactory {
    override fun getId() = BLAME_ID
    override fun getDisplayName() = "GitToolBoxLite · Blame"
    override fun createWidget(project: Project) = BlameWidget(project)
}

class BlameWidget(private val project: Project) : StatusBarWidget, StatusBarWidget.TextPresentation {
    private var source: Editor? = null
    private var value = ""
    override fun ID() = BLAME_ID
    override fun getPresentation() = this
    override fun getText() = value
    override fun getAlignment() = 0.5f
    override fun getTooltipText() = msg("blame.tooltip")
    override fun getClickConsumer() = Consumer<MouseEvent> { source?.let { runLineAction(it, "ShowLine") } }

    override fun install(statusBar: StatusBar) {
        val bus = project.messageBus.connect(this)
        bus.subscribe(FileEditorManagerListener.FILE_EDITOR_MANAGER, object : FileEditorManagerListener {
            override fun selectionChanged(event: FileEditorManagerEvent) {
                if (source == null || source?.virtualFile == event.newFile) return
                source = null
                value = ""
                statusBar.updateWidget(BLAME_ID)
            }
        })
        bus.subscribe(lineChanged, LineListener { editor, info ->
            if (info == null && editor !== source) return@LineListener
            source = if (info == null) null else editor
            val next = info?.let {
                "Blame: " + it.copy(author = it.author.take(22)).render("{author} {date_slash}", "Uncommitted changes", false, false)
            }.orEmpty()
            if (value != next) {
                value = next
                statusBar.updateWidget(BLAME_ID)
            }
        })
    }

    override fun dispose() { source = null }
}
