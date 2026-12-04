package com.trinitybytes.minka.features.exchanges.presentation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.trinitybytes.minka.core.designsystem.motion.LocalReducedMotion
import com.trinitybytes.minka.core.designsystem.theme.MinkaTheme
import com.trinitybytes.minka.features.exchanges.domain.DeliveryState
import com.trinitybytes.minka.features.exchanges.domain.Exchange
import com.trinitybytes.minka.features.exchanges.domain.ExchangeRole
import com.trinitybytes.minka.features.exchanges.domain.ExchangeStatus
import com.trinitybytes.minka.features.exchanges.domain.Meeting
import com.trinitybytes.minka.features.exchanges.domain.MeetingState
import com.trinitybytes.minka.features.exchanges.domain.Message
import com.trinitybytes.minka.features.exchanges.domain.OutgoingMessage
import com.trinitybytes.minka.features.exchanges.domain.SafePoint
import com.trinitybytes.minka.features.exchanges.domain.SystemEvent
import com.trinitybytes.minka.features.exchanges.presentation.thread.ExchangeThreadContent
import com.trinitybytes.minka.features.exchanges.presentation.thread.ThreadActions
import com.trinitybytes.minka.features.exchanges.presentation.thread.ThreadUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant

/** The thread's chat, coordination and endings (6.08–6.10, 6.16, 6.29–6.40, 7.01–7.08). */
@RunWith(AndroidJUnit4::class)
class ExchangeThreadChatTest {
    @get:Rule val compose = createComposeRule()

    private val kennedy = SafePoint("kennedy", "Parque Kennedy", "Miraflores", "Av. Larco 1", "8:00–20:00")

    /** 10:20 and 10:22 on Saturday 5 Dec in Lima. */
    private val chat = listOf(
        Message.Text("m1", Instant.parse("2026-12-05T15:20:00Z"), ExchangeRole.PROPOSER, "Hola, ¿sigue disponible la bici?"),
        Message.Text("m2", Instant.parse("2026-12-05T15:22:00Z"), ExchangeRole.OWNER, "Sí. ¿El sábado en el Kennedy?"),
    )

    private fun show(state: ThreadUiState, actions: ThreadActions = ThreadActions()) {
        compose.setContent { MinkaTheme { ExchangeThreadContent(state, actions, SnackbarHostState(), SampleZone) } }
    }

    private fun coordinating(meeting: Meeting? = null): Exchange =
        exchange("ex", ExchangeStatus.COORDINATING).copy(meeting = meeting)

    @Test fun aNewDaysDividerFadesInWithTheFirstMessage() {
        val yesterday = chat.first().copy(sentAt = chat.first().sentAt.minusSeconds(86_400))
        var messages by mutableStateOf(listOf<Message>(yesterday))
        compose.mainClock.autoAdvance = false
        compose.setContent {
            MinkaTheme {
                CompositionLocalProvider(LocalReducedMotion provides false) {
                    ExchangeThreadContent(threadState(coordinating(), messages), ThreadActions(), SnackbarHostState(), SampleZone)
                }
            }
        }
        compose.mainClock.advanceTimeBy(500)
        compose.onAllNodesWithText("Hoy").assertCountEquals(0)
        messages = listOf(yesterday, chat.last())
        compose.mainClock.advanceTimeBy(48)
        val today = compose.onNodeWithText("Hoy")
        fun pixels() = today.captureToImage().toPixelMap().buffer.contentHashCode()
        val entering = pixels()
        compose.mainClock.advanceTimeBy(500)
        assertNotEquals("the inserted divider must not appear fully drawn immediately", entering, pixels())
        today.assertIsDisplayed()
    }

    @Test fun theChatShowsTheDayReadAndTheStepChips() {
        var drafted = ""
        show(
            threadState(coordinating(), chat, readAt = Instant.parse("2026-12-05T15:23:00Z")),
            ThreadActions(onDraftChange = { drafted = it }),
        )
        compose.onNodeWithText("Hoy").assertIsDisplayed()
        compose.onNodeWithText("Leído").assertIsDisplayed()
        compose.onNodeWithContentDescription("Tú, 10:22: Sí. ¿El sábado en el Kennedy?").assertIsDisplayed()
        compose.onNodeWithText("Proponer lugar").assertIsDisplayed()
        compose.onNodeWithText("Proponer hora").assertIsDisplayed()
        compose.onNodeWithContentDescription("Enviar").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Plantillas").assertIsDisplayed()
        compose.onNodeWithContentDescription("Escribe un mensaje").performTextInput("Hola")
        assertEquals("Hola", drafted)
    }

    @OptIn(ExperimentalTestApi::class)
    @Test fun withADraftTheChipsHideSendIsEnabledAndEnterSends() {
        var sent = 0
        show(threadState(coordinating(), chat, draft = "Llego pronto"), ThreadActions(onSend = { sent++ }))
        compose.onAllNodesWithText("Proponer lugar").assertCountEquals(0)
        compose.onNodeWithContentDescription("Enviar").assertIsEnabled().performClick()
        assertEquals(1, sent)
        compose.onNodeWithContentDescription("Escribe un mensaje").performClick()
        compose.onNodeWithContentDescription("Escribe un mensaje").performKeyInput { pressKey(Key.Enter) }
        assertEquals(2, sent)
    }

    @Test fun aPhoneInTheDraftWarnsAndSendStaysEnabled() {
        show(threadState(coordinating(), chat, draft = "Mi número es 987 654 321"))
        compose.onNodeWithText("Parece un número de teléfono").assertIsDisplayed()
        compose.onNodeWithText("Por tu seguridad, coordina por este chat. Puedes enviarlo igual.").assertIsDisplayed()
        compose.onNodeWithContentDescription("Enviar").assertIsEnabled()
    }

    @Test fun aFailedMessageOffersRetryAndDeleteAndASendingOneShowsItsClock() {
        val retried = mutableListOf<String>()
        val deleted = mutableListOf<String>()
        val outgoing = listOf(
            OutgoingMessage("l1", "Sábado a las 10", DeliveryState.FAILED),
            OutgoingMessage("l2", "O el domingo", DeliveryState.SENDING),
        )
        show(
            threadState(coordinating(), chat, outgoing),
            ThreadActions(onRetrySend = { retried += it }, onDeleteFailed = { deleted += it }),
        )
        compose.onNodeWithText("Enviando").assertIsDisplayed()
        compose.onNodeWithText("No enviado. Toca el mensaje para reintentar o eliminar.").assertIsDisplayed()
        compose.onNodeWithText("Sábado a las 10").performClick()
        compose.onNodeWithText("Reintentar").performClick()
        assertEquals(listOf("l1"), retried)
        compose.onNodeWithText("Sábado a las 10").performClick()
        compose.onNodeWithText("Eliminar").performClick()
        assertEquals(listOf("l1"), deleted)
    }

    @Test fun anEmptyChatGreetsAndPromisesNoPhonesNorEmails() {
        show(threadState(coordinating()))
        compose.onNodeWithText("Saluda a Lucía y propón un punto de encuentro").assertIsDisplayed()
        compose.onNodeWithText("Sin teléfonos ni correos").assertIsDisplayed()
    }

    @Test fun withAMeetingOnTheTableTheGreetingNoLongerAsksForAPlace() {
        val theirs = Meeting("meet", kennedy, Instant.parse("2026-12-05T15:00:00Z"), ExchangeRole.PROPOSER, MeetingState.PROPOSED)
        show(threadState(coordinating(theirs)))
        compose.onAllNodesWithText("Saluda a Lucía y propón un punto de encuentro").assertCountEquals(0)
        compose.onNodeWithText("Saluda a Lucía").assertExists()
        compose.onNodeWithText("Sin teléfonos ni correos").assertExists()
    }

    @Test fun theRecipientChangesOrAcceptsTheMeetingAndTheSenderCanOnlyWithdraw() {
        var accepted = false
        var changed = false
        val theirs = Meeting("meet", kennedy, Instant.parse("2026-12-05T15:00:00Z"), ExchangeRole.PROPOSER, MeetingState.PROPOSED)
        show(
            threadState(coordinating(theirs), chat),
            ThreadActions(onAcceptMeeting = { accepted = true }, onChangeMeeting = { changed = true }),
        )
        compose.onNodeWithText("Lucía propone").assertIsDisplayed()
        compose.onNodeWithText("Parque Kennedy · sáb 10:00").assertIsDisplayed()
        compose.onNodeWithText("Cambiar").performClick()
        compose.onNodeWithText("Aceptar").performClick()
        assertTrue(changed && accepted)
    }

    @Test fun theSenderSeesWaitingAndRetirar() {
        var withdrawn = false
        val mine = Meeting("meet", kennedy, Instant.parse("2026-12-05T15:00:00Z"), ExchangeRole.OWNER, MeetingState.PROPOSED)
        show(threadState(coordinating(mine), chat), ThreadActions(onWithdrawMeeting = { withdrawn = true }))
        compose.onNodeWithText("Tú propones").assertIsDisplayed()
        compose.onNodeWithText("Esperando respuesta de Lucía").assertIsDisplayed()
        compose.onAllNodesWithText("Aceptar").assertCountEquals(0)
        compose.onNodeWithText("Retirar").performClick()
        assertTrue(withdrawn)
    }

    @Test fun aFixedMeetingIsPinnedAndClosingOffersTheThreeWays() {
        val codes = mutableListOf<String>()
        val fixed = Meeting("meet", kennedy, Instant.parse("2026-12-05T15:00:00Z"), ExchangeRole.OWNER, MeetingState.ACCEPTED)
        show(
            threadState(exchange("ex", ExchangeStatus.MEETING_FIXED).copy(meeting = fixed), chat),
            ThreadActions(onShowCode = { codes += "show:$it" }, onScanCode = { codes += "scan:$it" }),
        )
        compose.onNodeWithText("Sáb 5 dic, 10:00 · Parque Kennedy").assertIsDisplayed()
        compose.onNodeWithText("Llego en 10 min").assertIsDisplayed()
        compose.onNodeWithText("Cerrar el intercambio").performClick()
        compose.onNodeWithText("Mostrar mi código").assertIsDisplayed()
        compose.onNodeWithText("Escribir el código").assertIsDisplayed()
        compose.onNodeWithText("Escanear el de Lucía").performClick()
        assertEquals(listOf("scan:ex"), codes)
    }

    @Test fun cancellingAsksFirstAndVolverKeepsTheExchange() {
        var cancelled = 0
        show(threadState(coordinating(), chat), ThreadActions(onCancel = { cancelled++ }))
        compose.onNodeWithContentDescription("Más opciones").performClick()
        compose.onNodeWithText("Ver perfil de Lucía").assertIsDisplayed()
        compose.onNodeWithText("Cancelar intercambio").performClick()
        compose.onNodeWithText("¿Cancelar el intercambio?").assertIsDisplayed()
        compose.onNodeWithText("Lucía recibirá un aviso y tu bicicleta volverá a estar activa.").assertIsDisplayed()
        compose.onNodeWithText("Volver").performClick()
        assertEquals(0, cancelled)
        compose.onAllNodesWithText("¿Cancelar el intercambio?").assertCountEquals(0)

        compose.onNodeWithContentDescription("Más opciones").performClick()
        compose.onNodeWithText("Cancelar intercambio").performClick()
        compose.onNodeWithText("¿Cancelar el intercambio?").assertIsDisplayed()
        compose.onNodeWithText("Cancelar intercambio").performClick()
        assertEquals(1, cancelled)
    }

    @Test fun blockingAsksWithTwoActionsAndTheBlockedThreadOffersDesbloquear() {
        var blocked = false
        show(threadState(coordinating(), chat), ThreadActions(onBlock = { blocked = true }))
        compose.onNodeWithContentDescription("Más opciones").performClick()
        compose.onNodeWithText("Bloquear").performClick()
        compose.onNodeWithText("¿Bloquear a Lucía?").assertIsDisplayed()
        compose.onNodeWithText("No podrá escribirte ni proponerte intercambios, y este intercambio se cancelará.")
            .assertIsDisplayed()
        compose.onAllNodesWithText("Bloquear")[0].performClick()
        assertTrue(blocked)
    }

    @Test fun aBlockedThreadIsReadOnlyWithDesbloquear() {
        var unblocked = false
        val blocked = exchange("ex", ExchangeStatus.CANCELLED).copy(blockedByViewer = true)
        show(threadState(blocked, chat), ThreadActions(onUnblock = { unblocked = true }))
        compose.onNodeWithText("Bloqueaste a Lucía").assertIsDisplayed()
        compose.onNodeWithText("Lucía no puede escribirte ni proponerte intercambios, y no verás sus publicaciones.")
            .assertIsDisplayed()
        compose.onAllNodesWithText("Escribe un mensaje").assertCountEquals(0)
        compose.onNodeWithText("Desbloquear").performClick()
        assertTrue(unblocked)
    }

    @Test fun theProposerSeesARejectionReadOnlyWithSimilarItems() {
        var similar = false
        val rejected = exchange("ex", ExchangeStatus.REJECTED, ExchangeRole.PROPOSER)
        val notice = Message.System("s", Instant.parse("2026-12-05T15:25:00Z"), SystemEvent.REJECTED, ExchangeRole.OWNER)
        show(threadState(rejected, chat + notice), ThreadActions(onFindSimilar = { similar = true }))
        compose.onNodeWithText("Lucía rechazó tu propuesta").assertIsDisplayed()
        compose.onNodeWithText("Tus publicaciones ofrecidas siguen Activas.").assertIsDisplayed()
        compose.onAllNodesWithText("Escribe un mensaje").assertCountEquals(0)
        compose.onNodeWithText("Ver objetos similares").performClick()
        assertTrue(similar)
    }

    @Test fun anExpiredProposalSaysWhy() {
        val expired = exchange("ex", ExchangeStatus.EXPIRED, ExchangeRole.PROPOSER)
        val notice = Message.System("s", Instant.parse("2026-12-05T15:25:00Z"), SystemEvent.EXPIRED)
        show(threadState(expired, chat + notice))
        compose.onNodeWithText("Venció: Lucía no respondió en 7 días").assertIsDisplayed()
        compose.onNodeWithText("Vencida").assertIsDisplayed()
    }

    @Test fun cancelledByTheOtherFreesTheListingAndOpensIt() {
        val opened = mutableListOf<String>()
        val cancelled = exchange("ex", ExchangeStatus.CANCELLED)
        val notice = Message.System("s", Instant.parse("2026-12-05T15:25:00Z"), SystemEvent.CANCELLED, ExchangeRole.PROPOSER)
        show(threadState(cancelled, chat + notice), ThreadActions(onOpenListing = { opened += it }))
        compose.onNodeWithText("Lucía canceló el intercambio").assertIsDisplayed()
        compose.onNodeWithText("Tu bicicleta volvió a estar Activa.").assertIsDisplayed()
        compose.onNodeWithText("Activa").assertIsDisplayed()
        compose.onNodeWithText("Ver mi publicación").performClick()
        assertEquals(listOf("bike"), opened)
    }

    @Test fun theProposerCanWithdrawAPendingProposalFromTheMenu() {
        var withdrawn = false
        show(
            threadState(exchange("ex", viewerRole = ExchangeRole.PROPOSER), chat),
            ThreadActions(onWithdraw = { withdrawn = true }),
        )
        compose.onNodeWithContentDescription("Más opciones").performClick()
        compose.onAllNodesWithText("Cancelar intercambio").assertCountEquals(0)
        compose.onNodeWithText("Retirar propuesta").performClick()
        assertTrue(withdrawn)
    }

    @Test fun aWithdrawalWaitingForItsUndoReadsRetirada() {
        val withdrawing = threadState(exchange("ex", ExchangeStatus.WITHDRAWN, ExchangeRole.PROPOSER), chat)
            .copy(withdrawing = true)
        show(withdrawing)
        compose.onNodeWithText("Retirada").assertIsDisplayed()
        compose.onNodeWithText("Retiraste tu propuesta").assertIsDisplayed()
        compose.onNodeWithText("Deshacer").assertIsDisplayed()
    }

    @Test fun aShortWindowFoldsTheMeetingAndTheStepperIntoCompactRows() {
        var accepted = false
        val theirs = Meeting("meet", kennedy, Instant.parse("2026-12-05T15:00:00Z"), ExchangeRole.PROPOSER, MeetingState.PROPOSED)
        compose.setContent {
            MinkaTheme {
                // The keyboard or a phone in landscape leaves the thread about this tall.
                Box(Modifier.height(420.dp)) {
                    ExchangeThreadContent(
                        threadState(coordinating(theirs), chat),
                        ThreadActions(onAcceptMeeting = { accepted = true }),
                        SnackbarHostState(),
                        SampleZone,
                    )
                }
            }
        }
        compose.onNodeWithText("Paso 2 de 4 · Coordinación").assertIsDisplayed()
        compose.onNodeWithText("Parque Kennedy · sáb 10:00").assertIsDisplayed()
        compose.onAllNodesWithText("Cambiar").assertCountEquals(0)
        compose.onNodeWithText("Aceptar").performClick()
        assertTrue(accepted)
    }

    @Test fun aKeyboardSizedViewportKeepsTheMeetingActionAndComposerVisible() {
        val theirs = Meeting("meet", kennedy, Instant.parse("2026-12-05T15:00:00Z"), ExchangeRole.PROPOSER, MeetingState.PROPOSED)
        compose.setContent {
            MinkaTheme {
                Box(Modifier.height(150.dp)) {
                    ExchangeThreadContent(threadState(coordinating(theirs), chat), ThreadActions(), SnackbarHostState(), SampleZone)
                }
            }
        }
        compose.onNodeWithText("Aceptar").assertIsDisplayed().assertIsEnabled()
        compose.onNodeWithContentDescription("Escribe un mensaje").assertIsDisplayed()
    }

    @Test fun aTallWindowKeepsTheFullMeetingCardAndStepper() {
        val theirs = Meeting("meet", kennedy, Instant.parse("2026-12-05T15:00:00Z"), ExchangeRole.PROPOSER, MeetingState.PROPOSED)
        show(threadState(coordinating(theirs), chat))
        compose.onNodeWithText("Cambiar").assertIsDisplayed()
        compose.onAllNodesWithText("Paso 2 de 4 · Coordinación").assertCountEquals(0)
    }
}
