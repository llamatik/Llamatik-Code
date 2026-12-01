package com.llamatik.teammate.settings

import com.intellij.openapi.components.service
import com.intellij.ui.components.JBCheckBox
import com.intellij.ui.components.JBLabel
import com.intellij.util.ui.FormBuilder
import com.intellij.util.ui.JBUI
import com.llamatik.teammate.ui.Strings
import java.awt.BorderLayout
import java.awt.Font
import javax.swing.ButtonGroup
import javax.swing.JButton
import javax.swing.JPanel
import javax.swing.JRadioButton
import javax.swing.JSpinner
import javax.swing.SpinnerNumberModel

class InferenceSettingsPanel {

    // ── Controls ──────────────────────────────────────────────────────────────
    val temperatureSpinner = JSpinner(SpinnerNumberModel(0.7, 0.0, 2.0, 0.05))
    private val maxTokensMax = 65536
    val maxTokensSpinner = JSpinner(SpinnerNumberModel(
        /* value */ minOf(8192, maxTokensMax),
        /* min   */ 64,
        /* max   */ maxTokensMax,
        /* step  */ 256,
    ))
    val numThreadsSpinner  = JSpinner(SpinnerNumberModel(maxOf(1, Runtime.getRuntime().availableProcessors() / 2), 1, 64, 1))
    val useMmapCheck       = JBCheckBox(Strings.Inference.USE_MMAP)

    // ── Resource mode radio buttons ───────────────────────────────────────────
    val resourceBalancedRadio = JRadioButton(Strings.Inference.RESOURCE_MODE_BALANCED).apply { isSelected = true }
    val resourceLowRadio      = JRadioButton(Strings.Inference.RESOURCE_MODE_LOW)
    val resourceFullRadio     = JRadioButton(Strings.Inference.RESOURCE_MODE_FULL)
    private val resourceModeGroup = ButtonGroup().also {
        it.add(resourceBalancedRadio); it.add(resourceLowRadio); it.add(resourceFullRadio)
    }

    val autoTuneCheck = JBCheckBox(Strings.Inference.AUTO_TUNE).apply {
        addActionListener { refreshAutoTune() }
    }
    private val autoTuneNotes = JBLabel("")
    private var shownState: LlamatikAppSettings.State? = null

    val contextSizeSpinner = JSpinner(SpinnerNumberModel(16384, 512, 131072, 512))
    val batchSizeSpinner   = JSpinner(SpinnerNumberModel(2048, 64, 65536, 64))
    val flashAttentionCheck = JBCheckBox(Strings.Inference.FLASH_ATTENTION)
    val gpuLayersSpinner    = JSpinner(SpinnerNumberModel(-1, -1, 999, 1))

    val panel: JPanel by lazy {
        val resetButton = JButton(Strings.Inference.RESET_DEFAULTS).apply {
            addActionListener { resetToDefaults() }
        }

        val formBuilder = FormBuilder.createFormBuilder()
            .addSeparator()
            .addLabeledComponent(JBLabel(Strings.Inference.SECTION_GENERATION), JBLabel(""))
            .addLabeledComponent(JBLabel(Strings.Inference.TEMPERATURE), temperatureSpinner)
            .addTooltip(Strings.Inference.TEMPERATURE_TOOLTIP)
            .addLabeledComponent(JBLabel(Strings.Inference.MAX_TOKENS), maxTokensSpinner)
            .addTooltip(Strings.Inference.MAX_TOKENS_TOOLTIP)
            .addSeparator()
            .addLabeledComponent(JBLabel(Strings.Inference.SECTION_RUNTIME), JBLabel(""))
            .addLabeledComponent(JBLabel(Strings.Inference.NUM_THREADS), numThreadsSpinner)
            .addTooltip(Strings.Inference.NUM_THREADS_TOOLTIP)
            .addComponent(useMmapCheck)
            .addTooltip(Strings.Inference.USE_MMAP_TOOLTIP)
            .addSeparator()
            .addLabeledComponent(JBLabel(Strings.Inference.SECTION_RESOURCES), JBLabel(""))
            .addLabeledComponent(JBLabel(Strings.Inference.RESOURCE_MODE), buildResourceModePanel())
            .addTooltip(Strings.Inference.RESOURCE_MODE_TOOLTIP)
            .addSeparator()

        val proSectionRight = JBLabel("")

        formBuilder
            .addLabeledComponent(JBLabel(Strings.Inference.SECTION_CONTEXT), proSectionRight)
            .addComponent(autoTuneCheck)
            .addTooltip(Strings.Inference.AUTO_TUNE_TOOLTIP)
            .addComponent(autoTuneNotes)
            .addLabeledComponent(JBLabel(Strings.Inference.CONTEXT_SIZE), contextSizeSpinner)
            .addTooltip(Strings.Inference.CONTEXT_SIZE_TOOLTIP)
            .addLabeledComponent(JBLabel(Strings.Inference.BATCH_SIZE), batchSizeSpinner)
            .addTooltip(Strings.Inference.BATCH_SIZE_TOOLTIP)
            .addComponent(flashAttentionCheck)
            .addTooltip(Strings.Inference.FLASH_ATTENTION_TOOLTIP)
            .addLabeledComponent(JBLabel(Strings.Inference.GPU_LAYERS), gpuLayersSpinner)
            .addTooltip(Strings.Inference.GPU_LAYERS_TOOLTIP)
            .addSeparator()
            .addComponent(resetButton)
            .addComponentFillVertically(JPanel(), 0)

        val formPanel = formBuilder.panel

        formPanel.also { it.border = JBUI.Borders.empty(8) }
    }

    fun loadFrom(s: LlamatikAppSettings.State) {
        shownState = s
        autoTuneCheck.isSelected       = s.autoTune
        temperatureSpinner.value       = s.temperature
        maxTokensSpinner.value         = minOf(s.maxTokens, maxTokensMax)
        contextSizeSpinner.value       = s.contextSize
        batchSizeSpinner.value         = s.batchSize
        numThreadsSpinner.value        = s.numThreads
        useMmapCheck.isSelected        = s.useMmap
        flashAttentionCheck.isSelected = s.flashAttention
        gpuLayersSpinner.value         = s.gpuLayers
        when (s.resourceMode) {
            "LOW"  -> resourceLowRadio.isSelected      = true
            "FULL" -> resourceFullRadio.isSelected     = true
            else   -> resourceBalancedRadio.isSelected = true
        }
        refreshAutoTune()
    }

    /** Greys out the settings the tuner decides and says what it chose for the current model. */
    private fun refreshAutoTune() {
        val manual = !autoTuneCheck.isSelected
        listOf(numThreadsSpinner, contextSizeSpinner, batchSizeSpinner, flashAttentionCheck, gpuLayersSpinner)
            .forEach { it.isEnabled = manual }
        val state = shownState
        val text = when {
            manual -> ""
            state == null || state.modelPath.isBlank() -> Strings.Inference.AUTO_TUNE_NO_MODEL
            else -> {
                val e = InferenceTuning.effective(state.copy(autoTune = true))
                if (!e.tuned) Strings.Inference.AUTO_TUNE_NO_MODEL
                else "<html><span style='color:gray; font-size:90%;'>" +
                    e.notes.joinToString("<br>") { it.replace("<", "&lt;") } + "</span></html>"
            }
        }
        autoTuneNotes.text = text
        autoTuneNotes.isVisible = text.isNotEmpty()
    }

    fun applyTo(s: LlamatikAppSettings.State) {
        s.temperature    = (temperatureSpinner.value as Number).toDouble()
        s.maxTokens      = (maxTokensSpinner.value as Number).toInt()
        s.batchSize      = (batchSizeSpinner.value as Number).toInt()
        s.flashAttention = flashAttentionCheck.isSelected
        s.gpuLayers      = (gpuLayersSpinner.value as Number).toInt()
        s.contextSize    = (contextSizeSpinner.value as Number).toInt()
        s.numThreads     = (numThreadsSpinner.value as Number).toInt()
        s.useMmap        = useMmapCheck.isSelected
        s.resourceMode   = selectedResourceMode()
        s.autoTune       = autoTuneCheck.isSelected
    }

    fun isModified(s: LlamatikAppSettings.State): Boolean =
        (temperatureSpinner.value as Number).toDouble() != s.temperature ||
        (maxTokensSpinner.value as Number).toInt()      != s.maxTokens   ||
        (numThreadsSpinner.value as Number).toInt()     != s.numThreads  ||
        useMmapCheck.isSelected                         != s.useMmap     ||
        (batchSizeSpinner.value as Number).toInt()      != s.batchSize   ||
        flashAttentionCheck.isSelected                  != s.flashAttention ||
        (gpuLayersSpinner.value as Number).toInt()      != s.gpuLayers   ||
        (contextSizeSpinner.value as Number).toInt()    != s.contextSize ||
        autoTuneCheck.isSelected                        != s.autoTune ||
        selectedResourceMode()                          != s.resourceMode

    private fun resetToDefaults() {
        val d = LlamatikAppSettings.State()
        temperatureSpinner.value       = d.temperature
        maxTokensSpinner.value         = minOf(d.maxTokens, maxTokensMax)
        numThreadsSpinner.value        = d.numThreads
        useMmapCheck.isSelected        = d.useMmap
        batchSizeSpinner.value         = d.batchSize
        flashAttentionCheck.isSelected = d.flashAttention
        gpuLayersSpinner.value         = d.gpuLayers
        contextSizeSpinner.value       = d.contextSize
        resourceBalancedRadio.isSelected = true
        autoTuneCheck.isSelected       = d.autoTune
        refreshAutoTune()
    }

    private fun selectedResourceMode(): String = when {
        resourceLowRadio.isSelected  -> "LOW"
        resourceFullRadio.isSelected -> "FULL"
        else                         -> "BALANCED"
    }

    private fun buildResourceModePanel(): JPanel = JPanel().apply {
        layout = javax.swing.BoxLayout(this, javax.swing.BoxLayout.Y_AXIS)
        isOpaque = false

        fun row(radio: JRadioButton, desc: String): JPanel = JPanel(BorderLayout(6, 0)).apply {
            isOpaque = false
            add(radio, BorderLayout.WEST)
            add(JBLabel("<html><span style='color:gray; font-size:90%;'>$desc</span></html>").apply {
                border = JBUI.Borders.emptyLeft(4)
            }, BorderLayout.CENTER)
        }

        add(row(resourceBalancedRadio, Strings.Inference.RESOURCE_MODE_BALANCED_DESC))
        add(javax.swing.Box.createVerticalStrut(2))
        add(row(resourceLowRadio,      Strings.Inference.RESOURCE_MODE_LOW_DESC))
        add(javax.swing.Box.createVerticalStrut(2))
        add(row(resourceFullRadio,     Strings.Inference.RESOURCE_MODE_FULL_DESC))
    }
}
