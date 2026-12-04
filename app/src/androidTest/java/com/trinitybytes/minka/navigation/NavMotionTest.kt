package com.trinitybytes.minka.navigation

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.MotionDurationScale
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
import com.trinitybytes.minka.core.designsystem.motion.NavMotion
import com.trinitybytes.minka.core.designsystem.motion.LocalReducedMotion
import com.trinitybytes.minka.core.designsystem.theme.MinkaTheme
import kotlinx.serialization.Serializable
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@Serializable
private data object DetailKey : NavKey

@Serializable
private data object ModalKey : NavKey

private val motionStandIns: EntryProviderScope<NavKey>.(ShellNavigator) -> Unit = { navigator ->
    entry<HomeTab> {
        Column {
            Text("Inicio screen")
            Button(onClick = { navigator.open(DetailKey) }) { Text("Abrir detalle") }
            Button(onClick = { navigator.open(ModalKey) }) { Text("Abrir modal") }
        }
    }
    entry<DetailKey> { Text("Detalle screen") }
    entry<ModalKey>(metadata = NavMotion.modal()) { Text("Modal screen") }
    entry<SearchTab> { Text("Buscar screen") }
    entry<ExchangesTab> { Text("Intercambios screen") }
    entry<ProfileTab> { Text("Perfil screen") }
}

/** Manual-clock checks for destination endpoints and chrome ordering while navigation is still in flight. */
@RunWith(AndroidJUnit4::class)
class NavMotionTest {
    private var durationScale = 1f
    @get:Rule val compose = createComposeRule(effectContext = object : MotionDurationScale {
        override val scaleFactor: Float get() = durationScale
    })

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

    @Test fun chromeReturnsOnceTheModalHasExited() {
        compose.mainClock.autoAdvance = false
        compose.setContent { MinkaTheme { MinkaShell(tabEntries = motionStandIns) } }
        compose.mainClock.advanceTimeBy(1_000)
        compose.onNodeWithText("Abrir modal").performClick()
        compose.mainClock.advanceTimeBy(1_000)
        Espresso.pressBack()
        compose.mainClock.advanceTimeBy(80)
        compose.onNodeWithText("Modal screen").assertExists()
        compose.onNode(hasText("Buscar") and hasClickAction()).assertDoesNotExist()
        compose.onNodeWithText("Publicar").assertDoesNotExist()

        compose.mainClock.advanceTimeBy(192)
        compose.onNodeWithText("Modal screen").assertDoesNotExist()
        compose.onNode(hasText("Buscar") and hasClickAction()).assertExists()
        compose.onNodeWithText("Publicar", useUnmergedTree = true).assertExists()
    }

    @Test fun slowPopKeepsChromeHiddenWhileTheDepartingSceneStillDraws() {
        durationScale = 2f
        compose.mainClock.autoAdvance = false
        compose.setContent { MinkaTheme { MinkaShell(tabEntries = motionStandIns) } }
        compose.mainClock.advanceTimeBy(1_000)
        compose.onNodeWithText("Abrir detalle").performClick()
        compose.mainClock.advanceTimeBy(1_000)
        Espresso.pressBack()
        compose.mainClock.advanceTimeBy(288)
        compose.onNodeWithText("Detalle screen").assertExists()
        compose.onNode(hasText("Buscar") and hasClickAction()).assertDoesNotExist()
        compose.onNodeWithText("Publicar").assertDoesNotExist()
        compose.mainClock.advanceTimeBy(600)
        compose.onNodeWithText("Detalle screen").assertDoesNotExist()
        compose.onNode(hasText("Buscar") and hasClickAction()).assertIsDisplayed()
        compose.onNodeWithText("Publicar", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test fun interruptedPopDoesNotRevealChromeOverTheNextPush() {
        compose.mainClock.autoAdvance = false
        compose.setContent { MinkaTheme { MinkaShell(tabEntries = motionStandIns) } }
        compose.mainClock.advanceTimeBy(1_000)
        compose.onNodeWithText("Abrir detalle").performClick()
        compose.mainClock.advanceTimeBy(1_000)
        Espresso.pressBack()
        compose.mainClock.advanceTimeBy(96)
        compose.onNodeWithText("Detalle screen").assertExists()
        compose.onNode(hasText("Buscar") and hasClickAction()).assertDoesNotExist()
        compose.onNodeWithText("Publicar").assertDoesNotExist()

        compose.onNodeWithText("Abrir modal").performClick()
        compose.mainClock.advanceTimeBy(600)
        compose.onNodeWithText("Modal screen").assertIsDisplayed()
        compose.onNode(hasText("Buscar") and hasClickAction()).assertDoesNotExist()
        compose.onNodeWithText("Publicar").assertDoesNotExist()
        Espresso.pressBack()
        compose.mainClock.advanceTimeBy(600)
        compose.onNode(hasText("Buscar") and hasClickAction()).assertIsDisplayed()
        compose.onNodeWithText("Publicar", useUnmergedTree = true).assertIsDisplayed()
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
