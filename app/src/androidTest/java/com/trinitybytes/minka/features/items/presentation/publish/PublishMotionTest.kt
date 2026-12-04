package com.trinitybytes.minka.features.items.presentation.publish

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.trinitybytes.minka.core.designsystem.motion.LocalReducedMotion
import com.trinitybytes.minka.core.designsystem.theme.MinkaTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The directional page swap: after the clock advances the new page is the one shown. */
@RunWith(AndroidJUnit4::class)
class PublishMotionTest {
    @get:Rule val compose = createComposeRule()

    private var state by mutableStateOf(PublishUiState(page = PublishPage.Basics))

    private fun show(reduced: Boolean) {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            CompositionLocalProvider(LocalReducedMotion provides reduced) {
                MinkaTheme { PublishContent(state, PublishActions(), SnackbarHostState()) }
            }
        }
    }

    @Test fun forwardPageChangeShowsTheNextPageAndTheStepLabel() {
        show(reduced = false)
        compose.mainClock.advanceTimeBy(100)
        compose.onNodeWithText("Paso 1 de 3 · Lo básico", substring = true).assertIsDisplayed()
        compose.runOnUiThread { state = state.copy(page = PublishPage.Wants) }
        compose.mainClock.advanceTimeBy(700)
        compose.onNodeWithText("¿Qué te gustaría a cambio?").assertIsDisplayed()
        compose.onNodeWithText("Paso 2 de 3", substring = true).assertIsDisplayed()
    }

    @Test fun backwardPageChangeShowsThePreviousPage() {
        state = state.copy(page = PublishPage.Review)
        show(reduced = false)
        compose.mainClock.advanceTimeBy(100)
        compose.onNodeWithText("Revisa tu publicación").assertIsDisplayed()
        compose.runOnUiThread { state = state.copy(page = PublishPage.Wants) }
        compose.mainClock.advanceTimeBy(700)
        compose.onNodeWithText("¿Qué te gustaría a cambio?").assertIsDisplayed()
        compose.onNodeWithText("Revisa tu publicación").assertDoesNotExist()
    }

    @Test fun reducedMotionSwapsThePageWithAShortFade() {
        show(reduced = true)
        compose.mainClock.advanceTimeBy(100)
        compose.runOnUiThread { state = state.copy(page = PublishPage.Review) }
        compose.mainClock.advanceTimeBy(300)
        compose.onNodeWithText("Revisa tu publicación").assertIsDisplayed()
        compose.onNodeWithText("Paso 3 de 3", substring = true).assertIsDisplayed()
    }
}
