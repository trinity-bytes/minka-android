package com.trinitybytes.minka.navigation

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavKey
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.trinitybytes.minka.core.designsystem.motion.minkaSharedPhoto
import com.trinitybytes.minka.core.designsystem.theme.MinkaTheme
import kotlinx.serialization.Serializable
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@Serializable
private data object SharedRoute : NavKey

@RunWith(AndroidJUnit4::class)
class RenderedNavMotionTest {
    @get:Rule val compose = createComposeRule()

    @Test fun populatedTabsWithTheSameRouteFadeWithoutHorizontalTravel() {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            MinkaTheme {
                ExpandedWindow {
                    MinkaShell(tabEntries = { navigator ->
                        entry<HomeTab> {
                            Button(onClick = { navigator.open(SharedRoute) }) { Text("Open from home") }
                        }
                        entry<SearchTab> {
                            Button(onClick = { navigator.open(SharedRoute) }) { Text("Open from search") }
                        }
                        entry<SharedRoute> {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Box(Modifier.size(60.dp).background(Color.Magenta))
                            }
                        }
                        entry<ExchangesTab> {}
                        entry<ProfileTab> {}
                    })
                }
            }
        }
        compose.mainClock.advanceTimeBy(1_000)
        compose.onNodeWithText("Open from home").performClick()
        compose.mainClock.advanceTimeBy(1_000)
        compose.onNode(hasText("Buscar") and hasClickAction()).performClick()
        compose.mainClock.advanceTimeBy(1_000)
        compose.onNodeWithText("Open from search").performClick()
        compose.mainClock.advanceTimeBy(1_000)
        val start = marker()
        assertTrue(start.columns.isNotEmpty())

        compose.onNode(hasText("Inicio") and hasClickAction()).performClick()
        val frames = List(4) {
            compose.mainClock.advanceTimeBy(64)
            marker()
        }
        assertTrue("A fade-through must change the marker's opacity", frames.any { it.peak < start.peak * 0.8f })
        val limits = (start.columns.first() - 2)..(start.columns.last() + 2)
        assertTrue("Neither tab should travel horizontally", frames.all { frame -> frame.columns.all { it in limits } })
        compose.mainClock.advanceTimeBy(1_000)
        assertTrue("The other populated tab should restore its marker", marker().peak > start.peak * 0.95f)
    }

    @Test fun compactPhotoCrossesTheSpaceBetweenItsEndpoints() = checkSharedPhoto(expanded = false)

    @Test fun expandedPhotoDoesNotCrossTheSpaceBetweenItsEndpoints() = checkSharedPhoto(expanded = true)

    @OptIn(ExperimentalSharedTransitionApi::class)
    private fun checkSharedPhoto(expanded: Boolean) {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            MinkaTheme {
                val shell: @androidx.compose.runtime.Composable () -> Unit = {
                    MinkaShell(tabEntries = { navigator ->
                        entry<HomeTab> {
                            Box(Modifier.fillMaxSize()) {
                                Box(Modifier.align(Alignment.CenterStart).size(76.dp).minkaSharedPhoto("cover")
                                    .background(Color.Magenta))
                                Button(onClick = { navigator.open(SharedRoute) }) { Text("Open photo") }
                            }
                        }
                        entry<SharedRoute> {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterEnd) {
                                Box(Modifier.size(76.dp).minkaSharedPhoto("cover").background(Color.Magenta))
                            }
                        }
                        entry<SearchTab> {}
                        entry<ExchangesTab> {}
                        entry<ProfileTab> {}
                    })
                }
                if (expanded) ExpandedWindow(content = shell) else shell()
            }
        }
        compose.mainClock.advanceTimeBy(1_000)
        val from = marker().columns.last()
        compose.onNodeWithText("Open photo").performClick()
        val frames = List(7) {
            compose.mainClock.advanceTimeBy(48)
            marker().columns
        }
        compose.mainClock.advanceTimeBy(1_000)
        val to = marker().columns.first()
        assertTrue("The endpoints must be separated", to > from)
        val middle = (from + to) / 2
        if (expanded) {
            assertFalse("Expanded content must not draw a flying photo", frames.any { middle in it })
        } else {
            assertTrue("Compact content must draw a flying photo", frames.any { middle in it })
        }
    }

    private data class Marker(val columns: List<Int>, val peak: Float)

    private fun marker(): Marker {
        val pixels = compose.onRoot().captureToImage().toPixelMap()
        val strengthByColumn = FloatArray(pixels.width) { x ->
            (pixels.height / 3 until pixels.height * 2 / 3).maxOf { y ->
                val pixel = pixels[x, y]
                minOf(pixel.red, pixel.blue) - pixel.green
            }
        }
        return Marker(strengthByColumn.indices.filter { strengthByColumn[it] > 0.30f }, strengthByColumn.max())
    }
}
