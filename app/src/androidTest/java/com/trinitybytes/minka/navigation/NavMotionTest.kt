package com.trinitybytes.minka.navigation

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.trinitybytes.minka.core.designsystem.motion.LocalReducedMotion
import com.trinitybytes.minka.core.designsystem.theme.MinkaTheme
import kotlinx.serialization.Serializable
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@Serializable
private data object DetailKey : NavKey

private val motionStandIns: EntryProviderScope<NavKey>.(ShellNavigator) -> Unit = { navigator ->
    entry<HomeTab> {
        Column {
            Text("Inicio screen")
            Button(onClick = { navigator.open(DetailKey) }) { Text("Abrir detalle") }
        }
    }
    entry<DetailKey> { Text("Detalle screen") }
    entry<SearchTab> { Text("Buscar screen") }
    entry<ExchangesTab> { Text("Intercambios screen") }
    entry<ProfileTab> { Text("Perfil screen") }
}

/**
 * Screen transitions end in the right place: the new screen is shown and the old one is gone once the
 * transition has run, and with reduced motion that takes a frame. The clock is manual, so the tests assert end
 * states, never a frame in between.
 */
@RunWith(AndroidJUnit4::class)
class NavMotionTest {
    @get:Rule val compose = createComposeRule()

    @Test fun switchingTabFadesThroughToTheNewTabAndRemovesTheOldOne() {
        compose.mainClock.autoAdvance = false
        compose.setContent { MinkaTheme { MinkaShell(tabEntries = motionStandIns) } }
        compose.mainClock.advanceTimeBy(1_000)
        compose.onNodeWithText("Inicio screen").assertIsDisplayed()
        compose.onNode(hasText("Buscar") and hasClickAction()).performClick()
        compose.mainClock.advanceTimeBy(1_000)
        compose.onNodeWithText("Buscar screen").assertIsDisplayed()
        compose.onNodeWithText("Inicio screen").assertDoesNotExist()
    }

    @Test fun aPushedScreenReplacesTheOneBelowAndBackReturnsToIt() {
        compose.mainClock.autoAdvance = false
        compose.setContent { MinkaTheme { MinkaShell(tabEntries = motionStandIns) } }
        compose.mainClock.advanceTimeBy(1_000)
        compose.onNodeWithText("Abrir detalle").performClick()
        compose.mainClock.advanceTimeBy(1_000)
        compose.onNodeWithText("Detalle screen").assertIsDisplayed()
        compose.onNodeWithText("Inicio screen").assertDoesNotExist()
        Espresso.pressBack()
        compose.mainClock.advanceTimeBy(1_000)
        compose.onNodeWithText("Inicio screen").assertIsDisplayed()
        compose.onNodeWithText("Detalle screen").assertDoesNotExist()
    }

    @Test fun withReducedMotionAPushCompletesWithinAFrame() {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            MinkaTheme {
                CompositionLocalProvider(LocalReducedMotion provides true) { MinkaShell(tabEntries = motionStandIns) }
            }
        }
        compose.mainClock.advanceTimeBy(1_000)
        compose.onNodeWithText("Abrir detalle").performClick()
        compose.mainClock.advanceTimeBy(64)
        compose.onNodeWithText("Detalle screen").assertIsDisplayed()
        compose.onNodeWithText("Inicio screen").assertDoesNotExist()
    }

    @Test fun withReducedMotionATabSwitchOnlyFadesAndFinishesQuickly() {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            MinkaTheme {
                CompositionLocalProvider(LocalReducedMotion provides true) { MinkaShell(tabEntries = motionStandIns) }
            }
        }
        compose.mainClock.advanceTimeBy(1_000)
        compose.onNode(hasText("Buscar") and hasClickAction()).performClick()
        compose.mainClock.advanceTimeBy(150)
        compose.onNodeWithText("Buscar screen").assertIsDisplayed()
        compose.onNodeWithText("Inicio screen").assertDoesNotExist()
    }
}
