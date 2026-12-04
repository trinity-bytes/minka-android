package com.trinitybytes.minka.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.trinitybytes.minka.core.designsystem.component.FormMaxWidth
import org.junit.Assert.assertTrue

/** A 1280 × 800 dp tablet window in landscape: wide enough for the rail and list-detail. */
val TabletWindow = DpSize(1280.dp, 800.dp)

/**
 * Lays [content] out in a window of [size] on the phone emulator: the forced size gives the layout its room and
 * the window info makes `currentWindowAdaptiveInfo` (list-detail scenes) and `isExpandedWindow` agree with it.
 */
@Composable
fun ExpandedWindow(size: DpSize = TabletWindow, content: @Composable () -> Unit) {
    DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(size)) {
        val density = LocalDensity.current
        val real = LocalWindowInfo.current
        val info = remember(size, density, real) {
            object : WindowInfo {
                override val isWindowFocused: Boolean get() = real.isWindowFocused
                override val containerSize: IntSize
                    get() = with(density) { IntSize(size.width.roundToPx(), size.height.roundToPx()) }
                override val containerDpSize: DpSize get() = size
            }
        }
        CompositionLocalProvider(LocalWindowInfo provides info, content = content)
    }
}

/**
 * Asserts [node] (laid out in [ExpandedWindow] of [window]) lies inside a centered column of [FormMaxWidth], as
 * the expanded forms draw their panel. Pixels are compared, since the forced size scales the density.
 */
fun SemanticsNodeInteraction.assertInCenteredPanel(root: SemanticsNodeInteraction, window: DpSize = TabletWindow) {
    val bounds = fetchSemanticsNode().boundsInRoot
    val rootBounds = root.fetchSemanticsNode().boundsInRoot
    val scale = rootBounds.width / window.width.value
    val panelLeft = rootBounds.left + (window.width - FormMaxWidth).value / 2 * scale
    val panelRight = panelLeft + FormMaxWidth.value * scale
    assertTrue("left ${bounds.left} is outside the panel starting at $panelLeft", bounds.left >= panelLeft - 2f)
    assertTrue("right ${bounds.right} is outside the panel ending at $panelRight", bounds.right <= panelRight + 2f)
}
