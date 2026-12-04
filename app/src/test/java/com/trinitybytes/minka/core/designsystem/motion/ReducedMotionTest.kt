package com.trinitybytes.minka.core.designsystem.motion

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReducedMotionTest {
    @Test fun durationScaleZeroMeansReducedMotion() {
        assertTrue(isReducedMotion(0f))
    }

    @Test fun anyRunningDurationScaleKeepsMotion() {
        assertFalse(isReducedMotion(1f))
        assertFalse(isReducedMotion(0.5f))
        assertFalse(isReducedMotion(10f))
    }
}
