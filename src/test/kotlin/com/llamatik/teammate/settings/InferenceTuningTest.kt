package com.llamatik.teammate.settings

import com.llamatik.agent.backends.auto.Hardware
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.RandomAccessFile

class InferenceTuningTest {
    @get:Rule val tmp = TemporaryFolder()

    private val m1Max32 = Hardware(32L shl 30, appleSilicon = true, performanceCores = 8, gpuMemoryBytes = 24L shl 30)
    private val gb = 1L shl 30

    private fun model(sizeBytes: Long): String {
        val f = tmp.newFile("model.gguf")
        RandomAccessFile(f, "rw").use { it.setLength(sizeBytes) } // sparse: not a real GGUF, so the tuner estimates
        return f.absolutePath
    }

    @Test fun offUsesTheManualValues() {
        val s = LlamatikAppSettings.State(autoTune = false, modelPath = model(15 * gb), contextSize = 8192, batchSize = 256)
        val e = InferenceTuning.effective(s, m1Max32)
        assertFalse(e.tuned)
        assertEquals(8192, e.contextSize)
        assertEquals(256, e.batchSize)
    }

    @Test fun missingModelFallsBackToManual() {
        val s = LlamatikAppSettings.State(autoTune = true, modelPath = "/no/such/model.gguf", contextSize = 8192)
        val e = InferenceTuning.effective(s, m1Max32)
        assertFalse(e.tuned)
        assertEquals(8192, e.contextSize)
    }

    @Test fun biggerModelGetsLessContextOnTheSameMachine() {
        val small = InferenceTuning.effective(LlamatikAppSettings.State(modelPath = model(5 * gb)), m1Max32)
        tmp.root.listFiles()!!.forEach { it.delete() }
        val big = InferenceTuning.effective(LlamatikAppSettings.State(modelPath = model(15 * gb)), m1Max32)
        assertTrue(small.tuned && big.tuned)
        assertTrue("${small.contextSize} should exceed ${big.contextSize}", small.contextSize > big.contextSize)
    }

    @Test fun appleSiliconGetsFlashAttentionAndAllLayers() {
        val e = InferenceTuning.effective(LlamatikAppSettings.State(modelPath = model(9 * gb)), m1Max32)
        assertTrue(e.flashAttention)
        assertEquals(-1, e.gpuLayers)
        assertEquals(8, e.numThreads)
    }

    @Test fun maxTokensIsCappedNeverRaised() {
        val e = InferenceTuning.effective(LlamatikAppSettings.State(modelPath = model(9 * gb), maxTokens = 256), m1Max32)
        assertEquals(256, e.maxTokens)
    }

    @Test fun contextNeverExceedsWhatTheMemoryAllows() {
        val e = InferenceTuning.effective(LlamatikAppSettings.State(modelPath = model(15 * gb)), m1Max32)
        // 32 GB Mac, 15 GB of weights: the tuned context must be well below the 32K ceiling.
        assertTrue(e.contextSize in 4096..24576)
    }
}
