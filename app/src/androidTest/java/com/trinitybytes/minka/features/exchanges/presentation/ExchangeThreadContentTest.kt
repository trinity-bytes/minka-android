package com.trinitybytes.minka.features.exchanges.presentation

import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.trinitybytes.minka.core.designsystem.theme.MinkaTheme
import com.trinitybytes.minka.features.exchanges.domain.Exchange
import com.trinitybytes.minka.features.exchanges.domain.ExchangeRole
import com.trinitybytes.minka.features.exchanges.domain.ExchangeStatus
import com.trinitybytes.minka.features.exchanges.domain.Message
import com.trinitybytes.minka.features.exchanges.presentation.components.ExchangeStep
import com.trinitybytes.minka.features.exchanges.presentation.components.ExchangeStepper
import com.trinitybytes.minka.features.exchanges.presentation.components.StepperState
import com.trinitybytes.minka.features.exchanges.presentation.thread.ExchangeThreadContent
import com.trinitybytes.minka.features.exchanges.presentation.thread.ThreadActions
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** 6.07 received proposal: header, stepper, offered items and the two answers. */
@RunWith(AndroidJUnit4::class)
class ExchangeThreadContentTest {
    @get:Rule val compose = createComposeRule()

    private fun show(exchange: Exchange, actions: ThreadActions) {
        val message = Message.Text("m1", Instant.EPOCH, ExchangeRole.PROPOSER, "¿Te sirve mi mesa?")
        val state = threadState(exchange, listOf(message))
        compose.setContent { MinkaTheme { ExchangeThreadContent(state, actions, SnackbarHostState(), SampleZone) } }
    }

    @Test fun theOwnerAcceptsRejectsAndOpensWhatIsOffered() {
        var accepted = false
        var rejected: Exchange? = null
        val opened = mutableListOf<String>()
        show(
            exchange("ex"),
            ThreadActions(
                onAccept = { accepted = true },
                onReject = { rejected = it },
                onOpenListing = { opened += it },
            ),
        )
        compose.onNodeWithText("Lucía M.").assertIsDisplayed()
        compose.onNodeWithText("Bicicleta ⇄ Mesa").assertIsDisplayed()
        compose.onNodeWithText("Nueva").assertIsDisplayed()
        compose.onNodeWithContentDescription("Paso 1 de 4: Propuesta").assertIsDisplayed()
        compose.onNodeWithText("Te ofrece").assertIsDisplayed()
        // A bubble reads as one sentence to TalkBack: who, when and what (7.01).
        compose.onNodeWithContentDescription("Lucía, 19:00: ¿Te sirve mi mesa?").assertIsDisplayed()

        compose.onNodeWithText("Mesa").performClick()
        assertEquals(listOf("table-ex"), opened)
        compose.onNodeWithText("Rechazar").performClick()
        assertEquals("ex", rejected?.id)
        compose.onNodeWithText("Aceptar").performClick()
        assertTrue(accepted)
    }

    @Test fun theProposerCannotAnswerTheirOwnProposal() {
        show(exchange("ex", viewerRole = ExchangeRole.PROPOSER), ThreadActions())
        compose.onNodeWithText("Ofreces").assertIsDisplayed()
        compose.onAllNodesWithText("Aceptar").assertCountEquals(0)
        compose.onAllNodesWithText("Rechazar").assertCountEquals(0)
    }

    @Test fun theStepperBecomesOneLineAtLargeFontScale() {
        compose.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(2f)) {
                MinkaTheme { ExchangeStepper(StepperState(ExchangeStep.COORDINATION)) }
            }
        }
        compose.onNodeWithText("Paso 2 de 4 · Coordinación").assertIsDisplayed()
        compose.onAllNodesWithText("Calificación").assertCountEquals(0)
    }

    @Test fun aRatedExchangeShowsEveryStepDone() {
        show(exchange("ex", ExchangeStatus.COMPLETED, viewerRated = true), ThreadActions())
        compose.onNodeWithContentDescription("Los 4 pasos completados").assertIsDisplayed()
        compose.onNodeWithText("Finalizado").assertIsDisplayed()
    }

    @Test fun aCompletedUnratedThreadOffersCalificar() {
        var rated: String? = null
        show(exchange("ex", status = ExchangeStatus.COMPLETED), ThreadActions(onRate = { rated = it }))
        compose.onNodeWithText("Calificar a Lucía").performClick()
        compose.runOnIdle { assertEquals("ex", rated) }
    }

    @Test fun aRatedCompletedThreadOffersNothing() {
        show(exchange("ex", status = ExchangeStatus.COMPLETED, viewerRated = true), ThreadActions())
        compose.onNodeWithText("Calificar a Lucía").assertDoesNotExist()
    }

    @Test fun aCloseSavedOfflineLeadsToItsStatusInsteadOfClosingAgain() {
        var status: String? = null
        show(
            exchange("ex", status = ExchangeStatus.MEETING_FIXED).copy(
                localClose = com.trinitybytes.minka.features.exchanges.domain.LocalCloseState.PENDING_SYNC,
            ),
            ThreadActions(onCloseStatus = { status = it }),
        )
        compose.onNodeWithText("Cerrar el intercambio").assertDoesNotExist()
        compose.onNodeWithText("Ver el cierre").performClick()
        compose.runOnIdle { assertEquals("ex", status) }
    }
}
