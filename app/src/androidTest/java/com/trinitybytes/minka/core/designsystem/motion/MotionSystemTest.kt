package com.trinitybytes.minka.core.designsystem.motion

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.trinitybytes.minka.core.designsystem.component.MinkaButton
import com.trinitybytes.minka.core.designsystem.component.MinkaErrorState
import com.trinitybytes.minka.core.designsystem.component.MinkaFilterChip
import com.trinitybytes.minka.core.designsystem.component.MinkaNavigationBar
import com.trinitybytes.minka.core.designsystem.component.MinkaNavigationItem
import com.trinitybytes.minka.core.designsystem.component.MinkaStrengthMeter
import com.trinitybytes.minka.core.designsystem.component.StrengthLevel
import com.trinitybytes.minka.core.designsystem.theme.MinkaTheme
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * End states only, under a manual clock: infinite pulses never go idle, and no assertion depends on
 * a frame.
 */
@RunWith(AndroidJUnit4::class)
class MotionSystemTest {

    @get:Rule
    val compose = createComposeRule()

    @Before
    fun manualClock() {
        compose.mainClock.autoAdvance = false
    }

    private fun show(reduced: Boolean, content: @Composable () -> Unit) {
        compose.setContent {
            MinkaTheme {
                CompositionLocalProvider(LocalReducedMotion provides reduced) { content() }
            }
        }
    }

    // The badge sits inside the tab's icon, which clears semantics for the merged tree.
    private fun badge(text: String) = compose.onNodeWithText(text, useUnmergedTree = true)

    private fun settle() = compose.mainClock.advanceTimeBy(SETTLE_MS)

    private fun oneFrame() = compose.mainClock.advanceTimeByFrame()

    @Composable
    private fun NavWithBadge(count: Int) {
        MinkaNavigationBar(
            items = listOf(
                MinkaNavigationItem("Inicio", Icons.Rounded.Inbox, selected = true, onClick = {}, badgeCount = count),
            ),
        )
    }

    // --- navigation badge ---

    @Test
    fun badgeAppearsWhenTheCountGrowsAndLeavesAtZero() {
        var count by mutableIntStateOf(0)
        show(reduced = false) { NavWithBadge(count) }
        settle()
        badge("3").assertDoesNotExist()

        count = 3
        settle()
        badge("3").assertIsDisplayed()

        count = 0
        settle()
        badge("3").assertDoesNotExist()
    }

    @Test
    fun badgeNumberChangesToTheNewCount() {
        var count by mutableIntStateOf(3)
        show(reduced = false) { NavWithBadge(count) }
        settle()
        badge("3").assertIsDisplayed()

        count = 4
        settle()
        badge("4").assertIsDisplayed()
        badge("3").assertDoesNotExist()
    }

    @Test
    fun badgeAlreadyThereIsShownWithoutAnyAdvance() {
        show(reduced = false) { NavWithBadge(3) }
        badge("3").assertIsDisplayed()
    }

    @Test
    fun reducedMotionBadgeReachesItsEndStatesWithoutTravel() {
        var count by mutableIntStateOf(0)
        show(reduced = true) { NavWithBadge(count) }
        oneFrame()

        count = 3
        oneFrame()
        badge("3").assertIsDisplayed()

        count = 4
        compose.mainClock.advanceTimeBy(REDUCED_FADE_MS) // a number change keeps a short fade, no travel
        badge("3").assertDoesNotExist()
        badge("4").assertIsDisplayed()

        count = 0
        compose.mainClock.advanceTimeBy(REDUCED_FADE_MS)
        badge("4").assertDoesNotExist()
    }

    // --- bone ---

    @Test
    fun boneIsDrawnWhilePulsing() {
        show(reduced = false) { MinkaBone(Modifier.size(40.dp).testTag("bone")) }
        settle()
        compose.onNodeWithTag("bone").assertIsDisplayed()
    }

    @Test
    fun reducedMotionBoneIsDrawnStatic() {
        show(reduced = true) { MinkaBone(Modifier.size(40.dp).testTag("bone")) }
        oneFrame()
        compose.onNodeWithTag("bone").assertIsDisplayed()
    }

    // --- fade-through ---

    @Composable
    private fun FadeThroughHost(page: Int, reduced: Boolean) {
        AnimatedContent(
            targetState = page,
            transitionSpec = { fadeThrough(reduced) },
            label = "fadeThrough",
        ) { Text("page $it") }
    }

    @Test
    fun fadeThroughShowsTheNewContentAndRemovesTheOld() {
        var page by mutableIntStateOf(1)
        show(reduced = false) { FadeThroughHost(page, reduced = false) }
        settle()
        compose.onNodeWithText("page 1").assertIsDisplayed()

        page = 2
        settle()
        compose.onNodeWithText("page 2").assertIsDisplayed()
        compose.onNodeWithText("page 1").assertDoesNotExist()
    }

    @Test
    fun reducedFadeThroughIsDoneAfterAShortFade() {
        var page by mutableIntStateOf(1)
        show(reduced = true) { FadeThroughHost(page, reduced = true) }
        settle()

        page = 2
        compose.mainClock.advanceTimeBy(REDUCED_FADE_MS)
        compose.onNodeWithText("page 2").assertIsDisplayed()
        compose.onNodeWithText("page 1").assertDoesNotExist()
    }

    // --- press ---

    @Test
    fun pressScaleKeepsTheClickableWorking() {
        var clicks = 0
        show(reduced = false) {
            val source = remember { MutableInteractionSource() }
            Text(
                "card",
                Modifier
                    .testTag("card")
                    .minkaPressScale(source)
                    .clickable(interactionSource = source, indication = null) { clicks++ },
            )
        }
        compose.onNodeWithTag("card").performClick()
        settle()
        assertEquals(1, clicks)
    }

    @Test
    fun pressScaleDoesNothingWhenReducedButStillClicks() {
        var clicks = 0
        show(reduced = true) {
            val source = remember { MutableInteractionSource() }
            Text(
                "card",
                Modifier
                    .testTag("card")
                    .minkaPressScale(source)
                    .clickable(interactionSource = source, indication = null) { clicks++ },
            )
        }
        compose.onNodeWithTag("card").performClick()
        oneFrame()
        assertEquals(1, clicks)
    }

    @Test
    fun buttonStillRunsItsActionWithTheExpressivePress() {
        var clicks = 0
        show(reduced = false) { MinkaButton(text = "Publicar", onClick = { clicks++ }) }
        compose.onNodeWithText("Publicar").performClick()
        settle()
        assertEquals(1, clicks)
    }

    @Test
    fun filterChipStillTogglesWithPressScale() {
        var selected by mutableStateOf(false)
        show(reduced = false) { MinkaFilterChip(label = "Hogar", selected = selected, onClick = { selected = !selected }) }
        compose.onNodeWithText("Hogar").performClick()
        settle()
        assertEquals(true, selected)
    }

    // --- shared element ---

    @Test
    fun sharedPhotoIsANoOpWithoutAScope() {
        show(reduced = false) { Text("photo", Modifier.testTag("photo").minkaSharedPhoto("photo-1")) }
        compose.onNodeWithTag("photo").assertIsDisplayed()
    }

    // --- rise once, strength meter ---

    @Test
    fun errorStateEndsVisibleAfterItsRise() {
        show(reduced = false) { ErrorHost() }
        settle()
        compose.onNodeWithText("Sin conexion").assertIsDisplayed()
    }

    @Test
    fun reducedMotionErrorStateIsVisibleImmediately() {
        show(reduced = true) { ErrorHost() }
        oneFrame()
        compose.onNodeWithText("Sin conexion").assertIsDisplayed()
    }

    @Composable
    private fun ErrorHost() {
        MinkaErrorState(
            icon = Icons.Rounded.WifiOff,
            title = "Sin conexion",
            body = "Reintenta",
            actionText = "Reintentar",
            onAction = {},
        )
    }

    @Test
    fun strengthMeterShowsTheNewLevelLabelAfterTheFill() {
        var level by mutableStateOf(StrengthLevel.Weak)
        show(reduced = false) { Column { MinkaStrengthMeter(level) } }
        settle()
        level = StrengthLevel.Strong
        settle()
        compose.onNodeWithText("Fuerte", ignoreCase = true, substring = true).assertIsDisplayed()
    }

    private companion object {
        const val SETTLE_MS = 1_000L
        const val REDUCED_FADE_MS = 150L
    }
}
