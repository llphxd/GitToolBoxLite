package io.github.llphxd.gittoolboxlite

import com.intellij.DynamicBundle
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.components.*
import com.intellij.openapi.options.Configurable
import com.intellij.ui.TitledSeparator
import com.intellij.ui.ColorPanel
import com.intellij.openapi.editor.colors.EditorColorsManager
import com.intellij.openapi.editor.colors.EditorFontType
import java.awt.Graphics
import java.awt.Color
import java.awt.FlowLayout
import javax.swing.JButton
import javax.swing.JPanel
import com.intellij.ui.components.ActionLink
import com.intellij.ui.components.JBCheckBox
import com.intellij.ui.components.JBLabel
import com.intellij.ui.components.JBTextField
import javax.swing.event.DocumentEvent
import javax.swing.event.DocumentListener
import com.intellij.util.messages.Topic
import com.intellij.util.ui.FormBuilder
import javax.swing.JComponent
import javax.swing.JSpinner
import javax.swing.SpinnerNumberModel

private object Messages : DynamicBundle(Messages::class.java, "messages.LiteBundle")
fun msg(key: String, vararg args: Any) = Messages.getMessage(key, *args)

data class Options(var inline: Boolean = true, var delay: Int = 200,
                   var hash: Boolean = false, var status: Boolean = true, var template: String = "",
                   var hover: Boolean = true, var hoverDelay: Int = 400,
                   var authorColor: Int = Part.AUTHOR.rgb, var timeColor: Int = Part.TIME.rgb,
                   var messageColor: Int = Part.MESSAGE.rgb, var separatorColor: Int = Part.SEPARATOR.rgb,
                   var showUncommitted: Boolean = true, var changes: Boolean = false, var gitlab: String = "") {
    internal fun color(part: Part) = Color(when (part) {
        Part.AUTHOR -> authorColor
        Part.TIME -> timeColor
        Part.MESSAGE -> messageColor
        Part.SEPARATOR -> separatorColor
    })
}

fun interface SettingsListener {
    fun changed()
}

val settingsChanged = Topic.create("GitToolBoxLite settings", SettingsListener::class.java)

@Service(Service.Level.APP)
@State(name = "GitToolBoxLite", storages = [Storage("GitToolBoxLite.xml")])
class LiteSettings : PersistentStateComponent<Options> {
    @Volatile private var value = Options()
    override fun getState() = value
    override fun loadState(state: Options) {
        value = state.copy(delay = state.delay.coerceIn(50, 2000), hoverDelay = state.hoverDelay.coerceIn(100, 2000))
    }
}

internal fun options() = service<LiteSettings>().state

internal fun Blame.displayLabel(): String {
    val settings = options()
    return render(settings.template, msg("uncommitted"), settings.hash,
        DynamicBundle.getLocale().language == "zh")
}

class LiteConfigurable(private val project: com.intellij.openapi.project.Project) : Configurable {
    private val fetch = project.service<AutoFetch>()
    private val automatic = JBCheckBox(msg("automatic"))
    private val interval = JSpinner(SpinnerNumberModel(15, 5, 240, 5))
    private val gitlab = JBTextField(24).apply { emptyText.text = "gitlab.example.com" }
    private val changes = JBCheckBox(msg("changes.count"))
    private val uncommitted = JBCheckBox(msg("uncommitted.show"))
    private val enabled = JBCheckBox(msg("enable"))
    private val hover = JBCheckBox(msg("hover"))
    private val hoverDelay = JSpinner(SpinnerNumberModel(400, 100, 2000, 50))
    private val preview = object : JBLabel() {
        var segments = emptyList<Segment>()

        override fun paintComponent(g: Graphics) {
            val copy = g.create()
            try {
                copy.font = font
                val metrics = copy.fontMetrics
                copy.drawSegments(segments, 0, (height - metrics.height) / 2 + metrics.ascent) {
                    val part = segments[it].part
                    colors.getValue(part).selectedColor ?: Color(part.rgb)
                }
            } finally {
                copy.dispose()
            }
        }
    }.apply { putClientProperty("html.disable", true) }
    private val colors = Part.entries.associateWith { part ->
        ColorPanel().apply {
            setSupportTransparency(false)
            selectedColor = Color(part.rgb)
            addActionListener { updateControls() }
        }
    }
    private val restore = JButton(msg("colors.reset")).apply {
        addActionListener {
            colors.forEach { (part, panel) -> panel.selectedColor = Color(part.rgb) }
            updateControls()
        }
    }
    private val sample = Blame("Alex", msg("example"), "a3f8c921", java.time.Instant.now().epochSecond - 7200)
    private val template = JBTextField(32)
    private val hash = JBCheckBox(msg("hash"))
    private val presets = listOf(
        "preset.default" to DEFAULT_FORMAT,
        "preset.compact" to "{author} • {message}",
        "preset.detail" to HASH_FORMAT,
        "preset.relative" to "{author}, {time_ago} • {message}"
    ).map { (key, format) ->
        ActionLink(msg(key)) {
            template.text = format
            template.requestFocusInWindow()
            template.caretPosition = format.length
        }
    }
    private val variables = listOf("author", "date_slash", "date", "time_ago", "hash", "message").map { name ->
        ActionLink("{$name}") {
            template.replaceSelection("{$name}")
            template.requestFocusInWindow()
        }
    }

    private fun links(key: String, items: List<ActionLink>) = JPanel(FlowLayout(FlowLayout.LEADING, 8, 0)).apply {
        add(JBLabel(msg(key)))
        items.forEach { add(it) }
    }

    private val delay = JSpinner(SpinnerNumberModel(200, 50, 2000, 50))
    private val status = JBCheckBox(msg("show.status"))

    override fun getDisplayName() = "GitToolBoxLite"
    override fun createComponent(): JComponent {
        template.document.addDocumentListener(object : DocumentListener {
            override fun insertUpdate(e: DocumentEvent) = updateControls()
            override fun removeUpdate(e: DocumentEvent) = updateControls()
            override fun changedUpdate(e: DocumentEvent) = updateControls()
        })
        automatic.addItemListener { updateControls() }
        status.addItemListener { updateControls() }
        hash.addActionListener {
            template.text = templateText("", hash.isSelected)
        }
        hover.addItemListener { updateControls() }
        enabled.addItemListener { updateControls() }
        reset()
        return FormBuilder.createFormBuilder()
            .addComponent(TitledSeparator(msg("inline")))
            .addComponent(enabled)
            .addLabeledComponent(msg("delay"), delay)
            .addComponent(uncommitted)
            .addComponent(hover)
            .addLabeledComponent(msg("hover.delay"), hoverDelay)
            .addComponent(TitledSeparator(msg("appearance")), 12)
            .addComponent(links("presets", presets))
            .addLabeledComponent(msg("template"), template)
            .addComponent(links("variables", variables))
            .addComponent(JPanel(FlowLayout(FlowLayout.LEADING, 6, 0)).apply {
                for ((part, panel) in colors) {
                    add(JBLabel(msg("color." + part.name.lowercase())).apply { labelFor = panel })
                    add(panel)
                }
                add(restore)
            })
            .addLabeledComponent(msg("preview"), preview)
            .addComponent(hash)
            .addComponent(TitledSeparator(msg("status")), 12)
            .addComponent(status)
            .addComponent(changes)
            .addComponent(JBLabel(msg("hint")).apply { foreground = com.intellij.util.ui.UIUtil.getContextHelpForeground() })
            .addComponent(TitledSeparator(msg("remote")), 12)
            .addLabeledComponent(msg("gitlab"), gitlab)
            .addComponent(automatic)
            .addLabeledComponent(msg("interval"), interval)
            .addComponentFillVertically(javax.swing.JPanel(), 0).panel
    }

    private fun updateControls() {
        val parts = sample.segments(template.text.trim(), "", hash.isSelected, DynamicBundle.getLocale().language == "zh")
        preview.segments = parts.shortened()
        preview.text = preview.segments.joinToString("") { it.text }
        preview.font = EditorColorsManager.getInstance().globalScheme.getFont(EditorFontType.ITALIC)
        preview.repaint()
        colors.values.forEach { it.isEnabled = enabled.isSelected }
        presets.forEach { it.isEnabled = enabled.isSelected }
        variables.forEach { it.isEnabled = enabled.isSelected }
        restore.isEnabled = enabled.isSelected
        uncommitted.isEnabled = enabled.isSelected
        changes.isEnabled = status.isSelected
        interval.isEnabled = automatic.isSelected
        hover.isEnabled = enabled.isSelected
        hoverDelay.isEnabled = enabled.isSelected && hover.isSelected
        template.isEnabled = enabled.isSelected
        val text = template.text.trim()
        if (text.isNotEmpty()) hash.isSelected = "{hash}" in text
        hash.isEnabled = enabled.isSelected && (text.isEmpty() || text == DEFAULT_FORMAT || text == HASH_FORMAT)
        delay.isEnabled = enabled.isSelected
    }

    private fun rgb(part: Part) = colors.getValue(part).selectedColor?.rgb?.and(0xFFFFFF) ?: part.rgb
    private fun selection() = Options(enabled.isSelected, delay.value as Int, hash.isSelected, status.isSelected, template.text.trim(),
        hover.isSelected, hoverDelay.value as Int, rgb(Part.AUTHOR), rgb(Part.TIME), rgb(Part.MESSAGE), rgb(Part.SEPARATOR),
        uncommitted.isSelected, changes.isSelected, gitlab.text.trim().lowercase()).normalizedTemplate()
    private fun schedule() = FetchOptions(automatic.isSelected, interval.value as Int)
    override fun isModified() = selection() != options().normalizedTemplate() || schedule() != fetch.state
    override fun reset() {
        val value = options()
        colors.forEach { (part, panel) -> panel.selectedColor = value.color(part) }
        automatic.isSelected = fetch.state.enabled
        interval.value = fetch.state.minutes
        gitlab.text = value.gitlab
        changes.isSelected = value.changes
        uncommitted.isSelected = value.showUncommitted
        enabled.isSelected = value.inline
        hover.isSelected = value.hover
        hoverDelay.value = value.hoverDelay
        hash.isSelected = value.hash
        template.text = templateText(value.template, value.hash)
        delay.value = value.delay
        status.isSelected = value.status
        updateControls()
    }
    override fun apply() {
        try {
            for (spinner in listOf(delay, hoverDelay, interval)) if (spinner.isEnabled) spinner.commitEdit()
        } catch (_: java.text.ParseException) {
            throw com.intellij.openapi.options.ConfigurationException(msg("invalid.number"))
        }
        val value = selection()
        if (value.gitlab.isNotBlank() && !validHost(value.gitlab))
            throw com.intellij.openapi.options.ConfigurationException(msg("invalid.host"))
        if (template.text.isBlank()) template.text = templateText("", value.hash)
        fetch.configure(schedule())
        service<LiteSettings>().loadState(value)
        ApplicationManager.getApplication().messageBus.syncPublisher(settingsChanged).changed()
    }
}
