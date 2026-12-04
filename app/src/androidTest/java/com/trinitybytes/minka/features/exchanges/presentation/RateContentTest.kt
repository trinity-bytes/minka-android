package com.trinitybytes.minka.features.exchanges.presentation

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.trinitybytes.minka.core.designsystem.theme.MinkaTheme
import com.trinitybytes.minka.features.exchanges.domain.ExchangeStatus
import com.trinitybytes.minka.features.exchanges.presentation.rating.RateActions
import com.trinitybytes.minka.features.exchanges.presentation.rating.RateContent
import com.trinitybytes.minka.features.exchanges.presentation.rating.RateUiState
import com.trinitybytes.minka.navigation.ExpandedWindow
import com.trinitybytes.minka.navigation.assertInCenteredPanel
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** 6.17 and 6.46. */
@RunWith(AndroidJUnit4::class)
class RateContentTest {
    @get:Rule val compose = createComposeRule()

    private val completed = exchange("ex", status = ExchangeStatus.COMPLETED)

    @Test fun starsChipsAndSendReachTheViewModel() {
        val stars = mutableListOf<Int>()
        val tags = mutableListOf<String>()
        var sent = false
        var later = false
        compose.setContent {
            MinkaTheme {
                RateContent(
                    RateUiState(loading = false, exchange = completed, stars = 4, tags = listOf("Puntual")),
                    RateActions(
                        onStars = { stars += it },
                        onTag = { tags += it },
                        onSend = { sent = true },
                        onBack = { later = true },
                    ),
                    zone = SampleZone,
                )
            }
        }
        compose.onNodeWithText("¿Cómo te fue con Lucía?").assertIsDisplayed()
        compose.onNodeWithText("Lucía M.").assertIsDisplayed()
        compose.onNodeWithText("Muy bien").assertIsDisplayed()
        compose.onNodeWithContentDescription("4 estrellas").assertIsSelected()
        compose.onNodeWithContentDescription("5 estrellas").performClick()
        compose.onNodeWithText("Amable").performClick()
        compose.onNodeWithText("Comentario (máx. 200)").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Enviar calificación").performClick()
        compose.onNodeWithText("Más tarde").performClick()
        compose.runOnIdle {
            assertEquals(listOf(5), stars)
            assertEquals(listOf("Amable"), tags)
            assertEquals(true, sent)
            assertEquals(true, later)
        }
    }

    @Test fun noStarsShowsTheValidationMessage() {
        compose.setContent {
            MinkaTheme {
                RateContent(RateUiState(loading = false, exchange = completed, starsError = true), RateActions())
            }
        }
        compose.onNodeWithText("Elige de 1 a 5 estrellas").assertIsDisplayed()
    }

    @Test fun onAnExpandedWindowTheFormSitsInACenteredPanel() {
        compose.setContent {
            ExpandedWindow {
                MinkaTheme {
                    RateContent(
                        RateUiState(loading = false, exchange = completed, stars = 4),
                        RateActions(),
                        zone = SampleZone,
                        expanded = true,
                    )
                }
            }
        }
        compose.onNodeWithContentDescription("Volver").assertInCenteredPanel(compose.onRoot())
        compose.onNodeWithText("Enviar calificación").assertInCenteredPanel(compose.onRoot())
    }
}
