package com.trinitybytes.minka.core.designsystem.motion

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SettleTest {
    @get:Rule val compose = createComposeRule()

    private fun pixels(): Int = compose.onNodeWithTag("settle").captureToImage().toPixelMap().buffer.contentHashCode()

    @Test fun reductionMidFlightSnapsToTheEndAndRestoringItNeverReplays() {
        var reduced by mutableStateOf(false)
        compose.mainClock.autoAdvance = false
        compose.setContent {
            CompositionLocalProvider(LocalReducedMotion provides reduced) {
                val settle = rememberOneShotSettle()
                Box(
                    Modifier
                        .testTag("settle")
                        .size(24.dp)
                        .graphicsLayer { alpha = settle.value }
                        .background(Color.Black),
                )
            }
        }
        compose.mainClock.advanceTimeBy(32)
        val entering = pixels()
        reduced = true
        compose.mainClock.advanceTimeBy(16)
        val snapped = pixels()
        reduced = false
        compose.mainClock.advanceTimeBy(32)
        val restored = pixels()
        compose.mainClock.advanceTimeBy(600)
        val end = pixels()
        assertNotEquals(entering, end)
        assertEquals(end, snapped)
        assertEquals(end, restored)
    }
}
