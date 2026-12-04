package com.trinitybytes.minka.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.trinitybytes.minka.core.designsystem.theme.MinkaTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The bar at 200 % font scale (the phase's mandatory check): one-line labels, a badge that stays off the icon. */
@RunWith(AndroidJUnit4::class)
class NavigationFontScaleTest {
    @get:Rule
    val compose = createComposeRule()

    private val items = listOf(
        MinkaNavigationItem("Inicio", Icons.Rounded.Home, selected = true, onClick = {}),
        MinkaNavigationItem("Buscar", Icons.Rounded.Search, selected = false, onClick = {}),
        MinkaNavigationItem("Intercambios", Icons.Rounded.SwapHoriz, selected = false, onClick = {}, badgeCount = 5),
        MinkaNavigationItem("Perfil", Icons.Rounded.Person, selected = false, onClick = {}),
    )

    private var fontScale by mutableFloatStateOf(1f)

    private fun show() {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = fontScale)) {
                MinkaTheme { Box(Modifier.width(411.dp)) { MinkaNavigationBar(items) } }
            }
        }
    }

    @Test
    fun theLabelStaysOnOneLine() {
        fontScale = 2f
        show()

        val results = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText("Intercambios").performSemanticsAction(SemanticsActions.GetTextLayoutResult) {
            it(results)
        }
        assertEquals(1, results.single().lineCount)
    }

    @Test
    fun theBadgeDoesNotGrowOverTheIconAtLargeFont() {
        show()
        val icon = compose.onNodeWithTag("navIcon-Intercambios", useUnmergedTree = true).getBoundsInRoot()
        val normal = compose.onNodeWithTag("navBadge-Intercambios", useUnmergedTree = true).getBoundsInRoot()

        compose.runOnIdle { fontScale = 2f }
        compose.waitForIdle()
        val large = compose.onNodeWithTag("navBadge-Intercambios", useUnmergedTree = true).getBoundsInRoot()
        val largeIcon = compose.onNodeWithTag("navIcon-Intercambios", useUnmergedTree = true).getBoundsInRoot()

        // M3 tucks a count badge into the icon's corner; at 200 % it must still sit where it sat at 100 %.
        assertTrue("badge width ${normal.width} -> ${large.width}", large.width <= normal.width + 1.dp)
        assertTrue(
            "overlap ${icon.right - normal.left} -> ${largeIcon.right - large.left}",
            largeIcon.right - large.left <= icon.right - normal.left + 1.dp,
        )
    }
}
