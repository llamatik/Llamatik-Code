package com.llamatik.teammate.settings

import com.llamatik.agent.backends.auto.AutoTuner
import com.llamatik.agent.backends.auto.Hardware
import com.llamatik.agent.backends.auto.Suggestion
import java.io.File

/**
 * The inference settings actually used: the manual ones from [LlamatikAppSettings.State], or, when
 * [LlamatikAppSettings.State.autoTune] is on, the ones [AutoTuner] proposes for the loaded model and this machine.
 *
 * Auto-tuning replaces context size, batch size, GPU layers, flash attention and the thread count. Max tokens is
 * only capped (never raised above what the user set). The resource mode still limits CPU threads afterwards.
 */
object InferenceTuning {

    data class Effective(
        val contextSize: Int,
        val batchSize: Int,
        val numThreads: Int,
        val gpuLayers: Int,
        val flashAttention: Boolean,
        val maxTokens: Int,
        /** True when the values come from the tuner. */
        val tuned: Boolean,
        /** Why the tuner chose them; empty when not tuned. */
        val notes: List<String> = emptyList(),
    )

    private val hardware: Hardware by lazy { Hardware.detect() }

    private data class Key(val path: String, val length: Long, val modified: Long, val hardware: Hardware, val maxContext: Int)

    @Volatile private var cached: Pair<Key, Suggestion>? = null

    fun effective(s: LlamatikAppSettings.State, hw: Hardware? = null): Effective {
        val manual = Effective(
            s.contextSize, s.batchSize, s.numThreads, s.gpuLayers, s.flashAttention, s.maxTokens, tuned = false,
        )
        if (!s.autoTune) return manual
        val file = s.modelPath.takeIf { it.isNotBlank() }?.let(::File)?.takeIf { it.isFile } ?: return manual
        val suggestion = suggest(file, hw ?: hardware)
        return Effective(
            contextSize = suggestion.contextSize ?: s.contextSize,
            batchSize = suggestion.batchSize ?: s.batchSize,
            numThreads = suggestion.threads ?: s.numThreads,
            gpuLayers = suggestion.gpuLayers ?: s.gpuLayers,
            flashAttention = suggestion.flashAttention ?: s.flashAttention,
            maxTokens = minOf(s.maxTokens, suggestion.maxTokens ?: s.maxTokens),
            tuned = true,
            notes = suggestion.notes,
        )
    }

    /** The tuner reads the GGUF header, so the result is kept until the file or the machine changes. */
    private fun suggest(file: File, hw: Hardware): Suggestion {
        val key = Key(file.absolutePath, file.length(), file.lastModified(), hw, AutoTuner.DEFAULT_MAX_CONTEXT)
        cached?.let { (k, v) -> if (k == key) return v }
        return AutoTuner.tune(file, hw).also { cached = key to it }
    }
}
