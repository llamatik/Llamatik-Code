package com.llamatik.teammate.infrastructure

/**
 * CPU thread cap for inference, by resource mode.
 *
 * Only CPU threads are limited. Layers offloaded to the GPU are not affected by the resource mode.
 */
object InferenceThreads {

    /**
     * Physical cores. macOS reports them exactly (Apple Silicon has no SMT). Elsewhere the JVM only knows logical
     * processors, so 2-way SMT is assumed; a machine without SMT is therefore treated as having half its cores.
     */
    fun physicalCores(): Int {
        val logical = Runtime.getRuntime().availableProcessors()
        if (System.getProperty("os.name").orEmpty().contains("Mac", ignoreCase = true)) {
            val fromSysctl = runCatching {
                val p = ProcessBuilder("sysctl", "-n", "hw.physicalcpu").redirectErrorStream(true).start()
                val out = p.inputStream.bufferedReader().readText().trim()
                p.waitFor()
                out.toIntOrNull()
            }.getOrNull()
            return fromSysctl?.takeIf { it > 0 } ?: logical
        }
        return maxOf(1, logical / 2)
    }

    /**
     *  FULL     -> the configured [numThreads], no cap
     *  LOW      -> a quarter of the physical cores (min 1)
     *  BALANCED -> at most half of the physical cores (min 1)
     */
    fun effective(resourceMode: String, numThreads: Int, physicalCores: Int): Int = when (resourceMode) {
        "FULL" -> numThreads
        "LOW" -> maxOf(1, physicalCores / 4)
        else -> maxOf(1, minOf(numThreads, physicalCores / 2))
    }
}
