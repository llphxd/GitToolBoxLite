package io.github.llphxd.gittoolboxlite

import com.intellij.DynamicBundle
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.components.*
import com.intellij.openapi.options.Configurable
import com.intellij.ui.TitledSeparator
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
                   var hash: Boolean = true, var status: Boolean = true, var template: String = "",
                   var hover: Boolean = true, var hoverDelay: Int = 400)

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

class LiteConfigurable : Configurable {
    private val enabled = JBCheckBox(msg("enable"))
    private val hover = JBCheckBox(msg("hover"))
    private val hoverDelay = JSpinner(SpinnerNumberModel(400, 100, 2000, 50))
    private val preview = JBLabel().apply { putClientProperty("html.disable", true) }
    private val sample = Blame("Alex", msg("example"), "a3f8c921", java.time.Instant.now().epochSecond - 7200)
    private val template = JBTextField(32).apply { emptyText.text = msg("default.template") }
    private val hash = JBCheckBox(msg("hash"))
    private val delay = JSpinner(SpinnerNumberModel(200, 50, 2000, 50))
    private val status = JBCheckBox(msg("show.status"))

    override fun getDisplayName() = "GitToolBoxLite"
    override fun createComponent(): JComponent {
        template.document.addDocumentListener(object : DocumentListener {
            override fun insertUpdate(e: DocumentEvent) = updateControls()
            override fun removeUpdate(e: DocumentEvent) = updateControls()
            override fun changedUpdate(e: DocumentEvent) = updateControls()
        })
        hash.addItemListener { updateControls() }
        hover.addItemListener { updateControls() }
        enabled.addItemListener { updateControls() }
        reset()
        return FormBuilder.createFormBuilder()
            .addComponent(TitledSeparator(msg("inline")))
            .addComponent(enabled)
            .addComponent(hover)
            .addLabeledComponent(msg("hover.delay"), hoverDelay)
            .addLabeledComponent(msg("template"), template)
            .addComponent(JBLabel(msg("variables")).apply { foreground = com.intellij.util.ui.UIUtil.getContextHelpForeground() })
            .addLabeledComponent(msg("preview"), preview)
            .addComponent(hash)
            .addLabeledComponent(msg("delay"), delay)
            .addComponent(TitledSeparator(msg("status")), 18)
            .addComponent(status)
            .addComponent(JBLabel(msg("hint")).apply { foreground = com.intellij.util.ui.UIUtil.getContextHelpForeground() })
            .addComponentFillVertically(javax.swing.JPanel(), 0).panel
    }

    private fun updateControls() {
        val label = sample.render(template.text.trim(), "", hash.isSelected, DynamicBundle.getLocale().language == "zh")
        preview.text = if (label.length > 96) label.take(95) + "…" else label
        hover.isEnabled = enabled.isSelected
        hoverDelay.isEnabled = enabled.isSelected && hover.isSelected
        template.isEnabled = enabled.isSelected
        hash.isEnabled = enabled.isSelected && template.text.isBlank()
        delay.isEnabled = enabled.isSelected
    }

    private fun selection() = Options(enabled.isSelected, delay.value as Int, hash.isSelected, status.isSelected, template.text.trim(),
        hover.isSelected, hoverDelay.value as Int)
    override fun isModified() = selection() != options()
    override fun reset() {
        val value = options()
        enabled.isSelected = value.inline
        hover.isSelected = value.hover
        hoverDelay.value = value.hoverDelay
        template.text = value.template
        hash.isSelected = value.hash
        delay.value = value.delay
        status.isSelected = value.status
        updateControls()
    }
    override fun apply() {
        service<LiteSettings>().loadState(selection())
        ApplicationManager.getApplication().messageBus.syncPublisher(settingsChanged).changed()
    }
}
