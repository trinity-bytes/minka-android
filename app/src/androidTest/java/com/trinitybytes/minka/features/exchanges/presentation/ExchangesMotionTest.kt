package com.trinitybytes.minka.features.exchanges.presentation

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.trinitybytes.minka.core.designsystem.motion.LocalReducedMotion
import com.trinitybytes.minka.core.designsystem.theme.MinkaTheme
import com.trinitybytes.minka.features.exchanges.domain.DeliveryState
import com.trinitybytes.minka.features.exchanges.domain.OutgoingMessage
import com.trinitybytes.minka.features.exchanges.domain.ClosingCode
import com.trinitybytes.minka.features.exchanges.domain.ExchangeRole
import com.trinitybytes.minka.features.exchanges.domain.ExchangeStatus
import com.trinitybytes.minka.features.exchanges.domain.Meeting
import com.trinitybytes.minka.features.exchanges.domain.MeetingState
import com.trinitybytes.minka.features.exchanges.domain.Message
import com.trinitybytes.minka.features.exchanges.domain.SafePoint
import com.trinitybytes.minka.features.exchanges.presentation.closing.Completed
import com.trinitybytes.minka.features.exchanges.presentation.closing.ShowCode
import com.trinitybytes.minka.features.exchanges.presentation.closing.ClosingActions
import com.trinitybytes.minka.features.exchanges.presentation.closing.ClosingContent
import com.trinitybytes.minka.features.exchanges.presentation.closing.ClosingMode
import com.trinitybytes.minka.features.exchanges.presentation.closing.ClosingUiState
import com.trinitybytes.minka.features.exchanges.presentation.closing.SuccessCheckTag
import com.trinitybytes.minka.features.exchanges.presentation.components.ExchangeStep
import com.trinitybytes.minka.features.exchanges.presentation.components.ExchangeStepper
import com.trinitybytes.minka.features.exchanges.presentation.components.StepperState
import com.trinitybytes.minka.features.exchanges.presentation.rating.RateActions
import com.trinitybytes.minka.features.exchanges.presentation.rating.RateContent
import com.trinitybytes.minka.features.exchanges.presentation.rating.RateUiState
import com.trinitybytes.minka.features.exchanges.presentation.thread.BubbleEnterProgress
import com.trinitybytes.minka.features.exchanges.presentation.thread.ExchangeThreadContent
import com.trinitybytes.minka.features.exchanges.presentation.thread.ThreadActions
import com.trinitybytes.minka.features.exchanges.presentation.thread.chatTimeline
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant

/**
 * Motion of the exchanges screens: end states after the clock advances, and the same states at once when motion
 * is reduced. No frame is asserted.
 */
@RunWith(AndroidJUnit4::class)
class ExchangesMotionTest {
    @get:Rule val compose = createComposeRule()

    private val kennedy = SafePoint("kennedy", "Parque Kennedy", "Miraflores", "Av. Larco 1", "8:00–20:00")
    private val first = Message.Text("m1", Instant.parse("2026-12-05T15:20:00Z"), ExchangeRole.PROPOSER, "Hola, ¿sigue la bici?")
    private val second = Message.Text("m2", Instant.parse("2026-12-05T15:25:00Z"), ExchangeRole.PROPOSER, "Llego en 10 minutos")
    private val secondDescription = "Lucía, 10:25: Llego en 10 minutos"

    private fun setContent(reduced: Boolean, content: @Composable () -> Unit) {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            MinkaTheme { CompositionLocalProvider(LocalReducedMotion provides reduced) { content() } }
        }
    }

    private fun pixels(node: SemanticsNodeInteraction): Int =
        node.captureToImage().toPixelMap().buffer.contentHashCode()

    private fun thread(messages: List<Message>) =
        threadState(exchange("ex", ExchangeStatus.COORDINATING), messages)

    // Chat

    @Test fun aNewMessageIsTheNewestBubbleOnceTheEnterFinishes() {
        var messages by mutableStateOf(listOf<Message>(first))
        setContent(reduced = false) {
            ExchangeThreadContent(thread(messages), ThreadActions(), SnackbarHostState(), SampleZone)
        }
        compose.mainClock.advanceTimeBy(500)
        compose.onAllNodesWithText(secondDescription).assertCountEquals(0)
        messages = listOf(first, second)
        compose.mainClock.advanceTimeBy(1_000)
        compose.onNodeWithContentDescription(secondDescription).assertIsDisplayed()
        compose.onNodeWithContentDescription("Lucía, 10:20: Hola, ¿sigue la bici?").assertIsDisplayed()
    }

    @Test fun anOutgoingBubbleKeepsEnteringWhenTheServerConfirmsIt() {
        val outgoing = OutgoingMessage("local-1", "Confirmo", DeliveryState.SENDING)
        val confirmed = second.copy(id = "server-1", author = ExchangeRole.OWNER, text = outgoing.text)
        val exchange = exchange("ex", ExchangeStatus.COORDINATING)
        var state by mutableStateOf(thread(listOf(first)))
        setContent(reduced = false) {
            ExchangeThreadContent(state, ThreadActions(), SnackbarHostState(), SampleZone)
        }
        compose.mainClock.advanceTimeByFrame()
        val history = hasContentDescription("Lucía, 10:20: Hola, ¿sigue la bici?")
        check(progress(history) == 1f)

        state = threadState(exchange, listOf(first), outgoing = listOf(outgoing))
        compose.mainClock.advanceTimeBy(64)
        val pending = progress(hasText(outgoing.text))
        check(pending > 0f && pending < 1f) { "Pending progress: $pending" }

        state = threadState(exchange, listOf(first, confirmed), readAt = confirmed.sentAt).copy(
            timeline = chatTimeline(
                listOf(first, confirmed), emptyList(), exchange.viewerRole, confirmed.sentAt, SampleZone,
                localIdsByMessageId = mapOf(confirmed.id to outgoing.localId),
            ),
        )
        compose.mainClock.advanceTimeByFrame()
        val sent = hasContentDescription("Tú, 10:25: Confirmo")
        val afterConfirmation = progress(sent)
        check(afterConfirmation >= pending && afterConfirmation < 1f) {
            "Enter must continue, not snap or restart: $pending -> $afterConfirmation"
        }
        compose.mainClock.advanceTimeBy(200)
        check(progress(sent) == 1f)
        check(progress(history) == 1f)
    }

    private fun progress(bubble: SemanticsMatcher): Float =
        compose.onNode(SemanticsMatcher.keyIsDefined(BubbleEnterProgress) and hasAnyDescendant(bubble), useUnmergedTree = true)
            .fetchSemanticsNode().config[BubbleEnterProgress]

    @Test fun aNewMessageIsThereAtOnceWhenMotionIsReduced() {
        var messages by mutableStateOf(listOf<Message>(first))
        setContent(reduced = true) {
            ExchangeThreadContent(thread(messages), ThreadActions(), SnackbarHostState(), SampleZone)
        }
        compose.mainClock.advanceTimeByFrame()
        messages = listOf(first, second)
        compose.mainClock.advanceTimeByFrame()
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithContentDescription(secondDescription).assertIsDisplayed()
        check(progress(hasContentDescription(secondDescription)) == 1f)
    }

    @Test fun aProposedMeetingBecomesThePinnedOneAfterItsTransition() {
        val proposed = Meeting("meet", kennedy, Instant.parse("2026-12-05T15:00:00Z"), ExchangeRole.PROPOSER, MeetingState.PROPOSED)
        var accepted by mutableStateOf(false)
        setContent(reduced = false) {
            val exchange = if (accepted) {
                exchange("ex", ExchangeStatus.MEETING_FIXED).copy(meeting = proposed.copy(state = MeetingState.ACCEPTED))
            } else {
                exchange("ex", ExchangeStatus.COORDINATING).copy(meeting = proposed)
            }
            ExchangeThreadContent(threadState(exchange, listOf(first)), ThreadActions(), SnackbarHostState(), SampleZone)
        }
        compose.mainClock.advanceTimeBy(500)
        compose.onNodeWithText("Lucía propone").assertIsDisplayed()
        accepted = true
        compose.mainClock.advanceTimeBy(1_000)
        compose.onAllNodesWithText("Lucía propone").assertCountEquals(0)
        compose.onNodeWithText("Sáb 5 dic, 10:00 · Parque Kennedy").assertIsDisplayed()
    }

    // Stepper

    @Test fun theStepperReadsTheNewStepAfterItAdvances() {
        var step by mutableStateOf(ExchangeStep.PROPOSAL)
        setContent(reduced = false) { ExchangeStepper(StepperState(step)) }
        compose.mainClock.advanceTimeBy(500)
        compose.onNodeWithContentDescription("Paso 1 de 4: Propuesta").assertIsDisplayed()
        step = ExchangeStep.COORDINATION
        compose.mainClock.advanceTimeBy(1_000)
        compose.onNodeWithContentDescription("Paso 2 de 4: Coordinación").assertIsDisplayed()
    }

    @Test fun theStepperAdvancesAtOnceWhenMotionIsReduced() {
        var step by mutableStateOf(ExchangeStep.PROPOSAL)
        setContent(reduced = true) { ExchangeStepper(StepperState(step)) }
        compose.mainClock.advanceTimeByFrame()
        step = ExchangeStep.COORDINATION
        compose.mainClock.advanceTimeByFrame()
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithContentDescription("Paso 2 de 4: Coordinación").assertIsDisplayed()
    }

    // Closing

    private val fixed = exchange("ex", status = ExchangeStatus.MEETING_FIXED)

    private fun closing(mode: ClosingMode, status: ExchangeStatus = ExchangeStatus.MEETING_FIXED, code: ClosingCode? = null) =
        ClosingUiState(mode = mode, loading = false, exchange = fixed.copy(status = status), code = code)

    @Test fun theSuccessStageShowsTheCheckAfterTheStageChange() {
        var state by mutableStateOf(closing(ClosingMode.SHOW))
        setContent(reduced = false) { ClosingContent(state, ClosingActions(), zone = SampleZone) }
        compose.mainClock.advanceTimeBy(500)
        state = closing(ClosingMode.SHOW, ExchangeStatus.COMPLETED)
        compose.mainClock.advanceTimeBy(2_000)
        compose.onNodeWithText("¡Trueque completado!").assertIsDisplayed()
        compose.onNodeWithTag(SuccessCheckTag).assertIsDisplayed()
    }

    @Test fun theSuccessStageIsSettledAtOnceWhenMotionIsReduced() {
        var state by mutableStateOf(closing(ClosingMode.SHOW))
        setContent(reduced = true) { ClosingContent(state, ClosingActions(), zone = SampleZone) }
        compose.mainClock.advanceTimeByFrame()
        state = closing(ClosingMode.SHOW, ExchangeStatus.COMPLETED)
        // The reduced fade-through is 90 ms and nothing pops after it.
        compose.mainClock.advanceTimeBy(200)
        compose.onNodeWithText("¡Trueque completado!").assertIsDisplayed()
        compose.onNodeWithTag(SuccessCheckTag).assertIsDisplayed()
    }

    @Test fun theCodeIsRevealedWhenItArrives() {
        var state by mutableStateOf(closing(ClosingMode.SHOW))
        setContent(reduced = false) { ClosingContent(state, ClosingActions(), zone = SampleZone) }
        compose.mainClock.advanceTimeBy(500)
        compose.onAllNodesWithText("MNK-TR-7KPW").assertCountEquals(0)
        state = closing(ClosingMode.SHOW, code = ClosingCode("ex", "MNK-TR-7KPW", "token"))
        compose.mainClock.advanceTimeBy(1_000)
        compose.onNodeWithText("MNK-TR-7KPW").assertIsDisplayed()
        compose.onNodeWithContentDescription("Código QR para cerrar el intercambio").assertIsDisplayed()
    }

    @Test fun theCodeIsThereAtOnceWhenMotionIsReduced() {
        var state by mutableStateOf(closing(ClosingMode.SHOW))
        setContent(reduced = true) { ClosingContent(state, ClosingActions(), zone = SampleZone) }
        compose.mainClock.advanceTimeByFrame()
        state = closing(ClosingMode.SHOW, code = ClosingCode("ex", "MNK-TR-7KPW", "token"))
        compose.mainClock.advanceTimeByFrame()
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithText("MNK-TR-7KPW").assertIsDisplayed()
    }

    @Test fun enablingReductionSettlesTheDelayedSuccessPopWithoutReplaying() {
        var reduced by mutableStateOf(false)
        setContent(reduced = false) {
            CompositionLocalProvider(LocalReducedMotion provides reduced) {
                Completed(fixed.copy(status = ExchangeStatus.COMPLETED), "Lucía", ClosingActions(), SampleZone)
            }
        }
        val check = compose.onNodeWithTag(SuccessCheckTag)
        compose.mainClock.advanceTimeBy(48)
        val waiting = pixels(check)
        reduced = true
        compose.mainClock.advanceTimeBy(48)
        val reducedFrame = pixels(check)
        reduced = false
        compose.mainClock.advanceTimeBy(80)
        val restored = pixels(check)
        compose.mainClock.advanceTimeBy(800)
        val end = pixels(check)
        assertNotEquals("the success pop should have been waiting before reduction", waiting, end)
        assertEquals("reducing motion must finish the pop immediately", end, reducedFrame)
        assertEquals("restoring motion must not restart the pop", end, restored)
    }

    @Test fun enablingReductionFinishesAnActiveCodeRevealWithoutReplaying() {
        var reduced by mutableStateOf(false)
        var state by mutableStateOf(closing(ClosingMode.SHOW))
        setContent(reduced = false) {
            CompositionLocalProvider(LocalReducedMotion provides reduced) {
                ShowCode(state, "Lucía", ClosingActions())
            }
        }
        compose.mainClock.advanceTimeBy(500)
        state = closing(ClosingMode.SHOW, code = ClosingCode("ex", "MNK-TR-7KPW", "token"))
        val qr = compose.onNodeWithContentDescription("Código QR para cerrar el intercambio")
        compose.mainClock.advanceTimeBy(48)
        val entering = pixels(qr)
        reduced = true
        compose.mainClock.advanceTimeBy(32)
        val reducedFrame = pixels(qr)
        reduced = false
        compose.mainClock.advanceTimeBy(32)
        val restored = pixels(qr)
        compose.mainClock.advanceTimeBy(500)
        val end = pixels(qr)
        assertNotEquals("the code must be entering before reduction", entering, end)
        assertEquals("reducing motion must finish the reveal immediately", end, reducedFrame)
        assertEquals("restoring motion must not restart the reveal", end, restored)
    }

    // Rating

    @Test fun enablingReductionStopsTheStarPopWithoutReplaying() {
        var reduced by mutableStateOf(false)
        var stars by mutableStateOf(4)
        setContent(reduced = false) {
            CompositionLocalProvider(LocalReducedMotion provides reduced) {
                RateContent(
                    RateUiState(loading = false, exchange = exchange("ex", ExchangeStatus.COMPLETED), stars = stars),
                    RateActions(onStars = { stars = it }),
                    zone = SampleZone,
                )
            }
        }
        compose.mainClock.advanceTimeBy(500)
        // Star 4 stays filled when the rating goes to 5, so only its pop (after a 90 ms stagger) moves its pixels.
        val neighbor = compose.onNodeWithContentDescription("4 estrellas")
        val settled = pixels(neighbor)
        compose.onNodeWithContentDescription("5 estrellas").performClick()
        compose.mainClock.advanceTimeBy(144)
        val popping = pixels(neighbor)
        reduced = true
        compose.mainClock.advanceTimeBy(16)
        val reducedFrame = pixels(neighbor)
        reduced = false
        compose.mainClock.advanceTimeBy(32)
        val restored = pixels(neighbor)
        compose.mainClock.advanceTimeBy(600)
        val end = pixels(neighbor)
        assertNotEquals("the neighbor star should be popping before reduction", settled, popping)
        assertEquals("reducing motion must settle the star immediately", end, reducedFrame)
        assertEquals("restoring motion must not replay the selection", end, restored)
    }

    @Test fun selectingAStarSelectsItAfterThePop() {
        var stars by mutableStateOf(0)
        setContent(reduced = false) {
            RateContent(
                RateUiState(loading = false, exchange = exchange("ex", ExchangeStatus.COMPLETED), stars = stars),
                RateActions(onStars = { stars = it }),
                zone = SampleZone,
            )
        }
        compose.mainClock.advanceTimeBy(500)
        compose.onNodeWithContentDescription("4 estrellas").assertIsNotSelected()
        compose.onNodeWithContentDescription("4 estrellas").performClick()
        compose.mainClock.advanceTimeBy(1_000)
        compose.onNodeWithContentDescription("4 estrellas").assertIsSelected()
        compose.onNodeWithContentDescription("5 estrellas").assertIsNotSelected()
        compose.onNodeWithText("Muy bien").assertIsDisplayed()
    }

    @Test fun selectingAStarIsImmediateWhenMotionIsReduced() {
        var stars by mutableStateOf(0)
        setContent(reduced = true) {
            RateContent(
                RateUiState(loading = false, exchange = exchange("ex", ExchangeStatus.COMPLETED), stars = stars),
                RateActions(onStars = { stars = it }),
                zone = SampleZone,
            )
        }
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithContentDescription("2 estrellas").performClick()
        compose.mainClock.advanceTimeByFrame()
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithContentDescription("2 estrellas").assertIsSelected()
    }
}
