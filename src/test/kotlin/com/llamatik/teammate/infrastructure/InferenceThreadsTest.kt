package com.llamatik.teammate.infrastructure

import org.junit.Assert.assertEquals
import org.junit.Test

class InferenceThreadsTest {
    @Test fun balancedIsCappedAtHalfThePhysicalCores() = assertEquals(5, InferenceThreads.effective("BALANCED", 8, 10))
    @Test fun balancedKeepsALowerConfiguredCount() = assertEquals(2, InferenceThreads.effective("BALANCED", 2, 10))
    @Test fun balancedNeverDropsBelowOne() = assertEquals(1, InferenceThreads.effective("BALANCED", 4, 1))
    @Test fun lowUsesAQuarterOfTheCores() = assertEquals(2, InferenceThreads.effective("LOW", 8, 10))
    @Test fun lowNeverDropsBelowOne() = assertEquals(1, InferenceThreads.effective("LOW", 8, 2))
    @Test fun fullUsesTheConfiguredCount() = assertEquals(8, InferenceThreads.effective("FULL", 8, 4))
    @Test fun unknownModeBehavesLikeBalanced() = assertEquals(5, InferenceThreads.effective("???", 8, 10))
    @Test fun physicalCoresIsPositive() = assert(InferenceThreads.physicalCores() >= 1)
}
