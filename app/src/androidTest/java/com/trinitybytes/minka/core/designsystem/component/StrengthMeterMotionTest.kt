package com.trinitybytes.minka.core.designsystem.component

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.trinitybytes.minka.core.designsystem.theme.MinkaTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class StrengthMeterMotionTest {
    @get:Rule val compose = createComposeRule()

    @Test fun filledSegmentAndLabelFollowTheSameColorTimeline() {
        val level = mutableStateOf(StrengthLevel.Weak)
        var background = Color.Unspecified
        compose.mainClock.autoAdvance = false
        compose.setContent {
            MinkaTheme {
                background = MaterialTheme.colorScheme.surface
                Surface(color = background) {
                    MinkaStrengthMeter(level.value, Modifier.fillMaxWidth().testTag("meter"))
                }
            }
        }
        fun colors() = compose.onNodeWithTag("meter").captureToImage().toPixelMap().let { pixels ->
            val segments = listOf(0.06, 0.27, 0.45, 0.70).map { portion ->
                pixels[(pixels.width * portion).toInt(), pixels.height / 2]
            }
            val label = (pixels.width * 7 / 8 until pixels.width).flatMap { x ->
                (0 until pixels.height).map { y -> pixels[x, y] }
            }.filter { it != background }.groupingBy { it }.eachCount().maxBy { it.value }.key
            segments to label
        }

        val start = colors()
        compose.runOnIdle { level.value = StrengthLevel.Strong }
        compose.mainClock.advanceTimeBy(96)
        val moving = colors()
        assertNotEquals(start.second, moving.second)
        assertEquals("The already-filled segment should not lag the label", moving.second, moving.first.first())
        compose.mainClock.advanceTimeBy(600)
        val settled = colors()
        assertNotEquals(start.second, settled.second)
        assertEquals(List(4) { settled.second }, settled.first)
    }
}
