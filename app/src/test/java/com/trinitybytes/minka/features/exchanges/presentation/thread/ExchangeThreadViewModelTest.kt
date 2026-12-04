package com.trinitybytes.minka.features.exchanges.presentation.thread

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelStore
import com.trinitybytes.minka.features.exchanges.application.AcceptMeeting
import com.trinitybytes.minka.features.exchanges.application.AcceptProposal
import com.trinitybytes.minka.features.exchanges.application.BlockInExchange
import com.trinitybytes.minka.features.exchanges.application.CancelExchange
import com.trinitybytes.minka.features.exchanges.application.ChatDrafts
import com.trinitybytes.minka.features.exchanges.application.GetSafePoints
import com.trinitybytes.minka.features.exchanges.application.ObserveExchangeThread
import com.trinitybytes.minka.features.exchanges.application.ProposeMeeting
import com.trinitybytes.minka.features.exchanges.application.SendExchangeMessage
import com.trinitybytes.minka.features.exchanges.application.UnblockPerson
import com.trinitybytes.minka.features.exchanges.application.WithdrawMeeting
import com.trinitybytes.minka.features.exchanges.application.WithdrawProposal
import com.trinitybytes.minka.features.exchanges.domain.ContactKind
import com.trinitybytes.minka.features.exchanges.domain.DeliveryState
import com.trinitybytes.minka.features.exchanges.domain.ExchangeRole
import com.trinitybytes.minka.features.exchanges.domain.ExchangeStatus
import com.trinitybytes.minka.features.exchanges.domain.ExchangesError
import com.trinitybytes.minka.features.exchanges.domain.Meeting
import com.trinitybytes.minka.features.exchanges.domain.MeetingState
import com.trinitybytes.minka.features.exchanges.domain.SafePoint
import com.trinitybytes.minka.features.exchanges.infrastructure.MutableClock
import com.trinitybytes.minka.features.exchanges.presentation.ExchangeThreadRoute
import com.trinitybytes.minka.features.exchanges.presentation.FakeExchangesRepository
import com.trinitybytes.minka.features.exchanges.presentation.exchange
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ExchangeThreadViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeExchangesRepository()
    private val drafts = ChatDrafts()
    private val lima = ZoneId.of("America/Lima")

    /** Saturday 5 Dec 2026, 10:30 in Lima. */
    private val clock = MutableClock(Instant.parse("2026-12-05T15:30:00Z"))
    private val kennedy = SafePoint("kennedy", "Parque Kennedy", "Miraflores", "Av. Larco 1", "8:00–20:00")

    @Test fun `a throwing undo send restores the proposal without failing sibling work`() = runTest(dispatcher) {
        val unhandled = mutableListOf<Throwable>()
        val scope = CoroutineScope(dispatcher + SupervisorJob() + CoroutineExceptionHandler { _, error ->
            unhandled += error
        })
        try {
            val send = CompletableDeferred<Unit>()
            repository.exchanges += exchange("ex", viewerRole = ExchangeRole.PROPOSER)
            repository.withdrawGate = send
            val model = started(appScope = scope)
            val events = eventsOf(model)
            model.withdraw()
            runCurrent()
            assertTrue(model.state.value.withdrawing)
            advanceTimeBy(WITHDRAW_UNDO_WINDOW.inWholeMilliseconds + 1)
            val sibling = scope.async { delay(1); true }
            send.completeExceptionally(IllegalStateException("session read failed"))
            runCurrent()
            assertFalse(model.state.value.withdrawing)
            assertTrue(model.state.value.canWithdraw)
            assertEquals(listOf(ThreadEvent.ActionFailed), events)
            assertTrue(sibling.await())
            assertTrue(unhandled.isEmpty())
        } finally {
            scope.cancel()
        }
    }

    @Before fun setUp() = Dispatchers.setMain(dispatcher)

    @After fun tearDown() = Dispatchers.resetMain()

    private fun model(
        id: String,
        handle: SavedStateHandle = SavedStateHandle(),
        chatDrafts: ChatDrafts = drafts,
        appScope: CoroutineScope = CoroutineScope(dispatcher),
    ) = ExchangeThreadViewModel(
        ExchangeThreadRoute(id),
        ObserveExchangeThread(repository),
        AcceptProposal(repository),
        SendExchangeMessage(repository),
        WithdrawProposal(repository),
        CancelExchange(repository),
        GetSafePoints(repository),
        ProposeMeeting(repository),
        AcceptMeeting(repository),
        WithdrawMeeting(repository),
        BlockInExchange(repository),
        UnblockPerson(repository),
        handle,
        chatDrafts,
        clock,
        lima,
        appScope,
    )

    private fun TestScope.started(
        id: String = "ex",
        handle: SavedStateHandle = SavedStateHandle(),
        chatDrafts: ChatDrafts = drafts,
        appScope: CoroutineScope = CoroutineScope(dispatcher),
    ): ExchangeThreadViewModel {
        val model = model(id, handle, chatDrafts, appScope)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { model.state.collect {} }
        runCurrent()
        return model
    }

    private fun TestScope.eventsOf(model: ExchangeThreadViewModel): List<ThreadEvent> {
        val events = mutableListOf<ThreadEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { model.events.toList(events) }
        return events
    }

    private fun meeting(by: ExchangeRole, state: MeetingState = MeetingState.PROPOSED) =
        Meeting("meet", kennedy, Instant.parse("2026-12-06T15:00:00Z"), by, state)

    // region Proposal (6.07, T2)

    @Test fun `the owner can answer a pending proposal (6_07), the proposer cannot`() = runTest(dispatcher) {
        repository.exchanges += exchange("ex")
        repository.exchanges += exchange("mine", viewerRole = ExchangeRole.PROPOSER)
        assertTrue(started("ex").state.value.canAnswer)
        assertFalse(started("mine").state.value.canAnswer)
    }

    @Test fun `Aceptar accepts and the thread moves to coordination`() = runTest(dispatcher) {
        repository.exchanges += exchange("ex")
        val model = started()
        model.accept()
        runCurrent()
        assertEquals(listOf("accept:ex"), repository.calls.filter { it.startsWith("accept") })
        assertEquals(ExchangeStatus.COORDINATING, model.state.value.exchange?.status)
        assertFalse(model.state.value.canAnswer)
        assertFalse(model.state.value.acting)
    }

    @Test fun `a failed accept keeps the proposal and reports it`() = runTest(dispatcher) {
        repository.exchanges += exchange("ex")
        repository.actionFailure = ExchangesError.Offline
        val model = started()
        val events = eventsOf(model)
        model.accept()
        runCurrent()
        assertEquals(listOf(ThreadEvent.ActionFailed), events)
        assertEquals(ExchangeStatus.PENDING, model.state.value.exchange?.status)
        assertTrue(model.state.value.canAnswer)
    }

    @Test fun `an unknown thread shows the error page`() = runTest(dispatcher) {
        val model = started("missing")
        assertEquals(ExchangesError.NotFound, model.state.value.error)
        assertFalse(model.state.value.loading)
    }

    // endregion

    // region Chat (7.01–7.07)

    @Test fun `messages are allowed while pending (D6) and send needs text (finding 42)`() = runTest(dispatcher) {
        repository.exchanges += exchange("ex")
        val model = started()
        assertTrue(model.state.value.canCompose)
        assertFalse(model.state.value.canSend)
        model.onDraftChange("   ")
        runCurrent()
        assertFalse(model.state.value.canSend)
        model.send()
        runCurrent()
        assertEquals(emptyList<String>(), repository.calls.filter { it.startsWith("send") })
    }

    @Test fun `sending clears the draft and the message joins the chat once the server has it`() = runTest(dispatcher) {
        repository.exchanges += exchange("ex", ExchangeStatus.COORDINATING)
        val model = started()
        model.onDraftChange("  ¿Nos vemos el sábado?  ")
        runCurrent()
        model.send()
        runCurrent()
        assertEquals("", model.state.value.draft)
        assertEquals("", drafts["ex"])
        runCurrent()
        assertEquals(listOf("send:ex:¿Nos vemos el sábado?"), repository.calls.filter { it.startsWith("send") })
        val texts = model.state.value.timeline.filterIsInstance<ChatItem.Text>()
        assertEquals(listOf("¿Nos vemos el sábado?"), texts.map { it.message.text })
        assertTrue(texts.single().mine)
        assertTrue(model.state.value.timeline.none { it is ChatItem.Outgoing })
    }

    @Test fun `a message shows as sending until the server answers`() = runTest(dispatcher) {
        repository.exchanges += exchange("ex", ExchangeStatus.COORDINATING)
        val gate = CompletableDeferred<Unit>()
        repository.sendGate = gate
        val model = started()
        model.onDraftChange("Hola")
        runCurrent()
        model.send()
        runCurrent()
        val outgoing = model.state.value.timeline.filterIsInstance<ChatItem.Outgoing>().single().message
        assertEquals(DeliveryState.SENDING, outgoing.state)
        assertEquals("Hola", outgoing.text)
        gate.complete(Unit)
        runCurrent()
        assertTrue(model.state.value.timeline.none { it is ChatItem.Outgoing })
    }

    @Test fun `a failed message stays as not sent, then Reintentar sends it`() = runTest(dispatcher) {
        repository.exchanges += exchange("ex", ExchangeStatus.COORDINATING)
        repository.sendFailure = ExchangesError.Offline
        val model = started()
        model.onDraftChange("Hola")
        runCurrent()
        model.send()
        runCurrent()
        val failed = model.state.value.timeline.filterIsInstance<ChatItem.Outgoing>().single().message
        assertEquals(DeliveryState.FAILED, failed.state)
        assertTrue(repository.sent.isEmpty())

        repository.sendFailure = null
        model.retrySend(failed.localId)
        runCurrent()
        assertEquals(listOf("Hola"), repository.sent.map { it.text })
        assertTrue(model.state.value.timeline.none { it is ChatItem.Outgoing })
        assertEquals(listOf("Hola"), model.state.value.timeline.filterIsInstance<ChatItem.Text>().map { it.message.text })
    }

    @Test fun `Eliminar removes a failed message from this device only`() = runTest(dispatcher) {
        repository.exchanges += exchange("ex", ExchangeStatus.COORDINATING)
        repository.sendFailure = ExchangesError.Offline
        val model = started()
        model.onDraftChange("Hola")
        runCurrent()
        model.send()
        runCurrent()
        val failed = model.state.value.timeline.filterIsInstance<ChatItem.Outgoing>().single().message
        model.deleteFailed(failed.localId)
        runCurrent()
        assertTrue(model.state.value.timeline.none { it is ChatItem.Outgoing })
        assertEquals(1, repository.calls.count { it.startsWith("send") })
    }

    @Test fun `the draft of the open thread survives process death through the saved state`() = runTest(dispatcher) {
        repository.exchanges += exchange("ex", status = ExchangeStatus.COORDINATING)
        val handle = SavedStateHandle()
        val before = started("ex", handle)
        before.onDraftChange("Llego en 10 minutos")
        // The process dies: the in-memory drafts are gone, the saved state comes back as a new handle.
        val restored = SavedStateHandle(handle.keys().associateWith { handle.get<Any>(it) })
        val after = started("ex", restored, ChatDrafts())
        assertEquals("Llego en 10 minutos", after.state.value.draft)
    }

    @Test fun `sending clears the saved draft too`() = runTest(dispatcher) {
        repository.exchanges += exchange("ex", status = ExchangeStatus.COORDINATING)
        val handle = SavedStateHandle()
        val model = started("ex", handle)
        model.onDraftChange("Hola")
        model.send()
        runCurrent()
        val restored = SavedStateHandle(handle.keys().associateWith { handle.get<Any>(it) })
        assertEquals("", started("ex", restored, ChatDrafts()).state.value.draft)
    }

    @Test fun `the draft is kept per exchange, also after leaving the thread`() = runTest(dispatcher) {
        repository.exchanges += exchange("ex", ExchangeStatus.COORDINATING)
        repository.exchanges += exchange("other", ExchangeStatus.COORDINATING)
        started("ex").onDraftChange("Borrador de ex")
        runCurrent()
        assertEquals("Borrador de ex", started("ex").state.value.draft)
        assertEquals("", started("other").state.value.draft)
    }

    @Test fun `the chips hide while typing (finding 32)`() = runTest(dispatcher) {
        repository.exchanges += exchange("ex", ExchangeStatus.COORDINATING)
        val model = started()
        assertEquals(listOf(ChatTemplate.PROPOSE_PLACE, ChatTemplate.PROPOSE_TIME), model.state.value.suggestions)
        model.onDraftChange("H")
        runCurrent()
        assertEquals(emptyList<ChatTemplate>(), model.state.value.suggestions)
        assertEquals(listOf(ChatTemplate.PROPOSE_PLACE, ChatTemplate.PROPOSE_TIME), model.state.value.templates)
    }

    @Test fun `a phone or an email in the draft warns, and send stays enabled (D12)`() = runTest(dispatcher) {
        repository.exchanges += exchange("ex", ExchangeStatus.COORDINATING)
        val model = started()
        model.onDraftChange("Mi número es 987 654 321")
        runCurrent()
        assertEquals(ContactKind.PHONE, model.state.value.contactWarning)
        assertTrue(model.state.value.canSend)
        model.onDraftChange("ana@correo.pe")
        runCurrent()
        assertEquals(ContactKind.EMAIL, model.state.value.contactWarning)
        model.onDraftChange("Hola")
        runCurrent()
        assertNull(model.state.value.contactWarning)
    }

    // endregion

    // region Withdraw (6.31, 6.32)

    @Test fun `withdrawing reads Retirada at once and is sent when the undo window ends`() = runTest(dispatcher) {
        repository.exchanges += exchange("ex", viewerRole = ExchangeRole.PROPOSER)
        val model = started()
        assertTrue(model.state.value.canWithdraw)
        model.withdraw()
        runCurrent()
        assertTrue(model.state.value.withdrawing)
        assertEquals(ExchangeStatus.WITHDRAWN, model.state.value.exchange?.status)
        assertFalse(model.state.value.canCompose)
        assertEquals(emptyList<String>(), repository.calls.filter { it.startsWith("withdraw") })

        advanceTimeBy(WITHDRAW_UNDO_WINDOW.inWholeMilliseconds + 1)
        runCurrent()
        assertEquals(listOf("withdraw:ex"), repository.calls.filter { it.startsWith("withdraw") })
        assertFalse(model.state.value.withdrawing)
        assertEquals(ExchangeStatus.WITHDRAWN, model.state.value.exchange?.status)
    }

    @Test fun `Deshacer within the window sends nothing and the proposal is pending again`() = runTest(dispatcher) {
        repository.exchanges += exchange("ex", viewerRole = ExchangeRole.PROPOSER)
        val model = started()
        model.withdraw()
        advanceTimeBy(WITHDRAW_UNDO_WINDOW.inWholeMilliseconds - 1)
        model.undoWithdraw()
        advanceTimeBy(WITHDRAW_UNDO_WINDOW.inWholeMilliseconds)
        runCurrent()
        assertEquals(emptyList<String>(), repository.calls.filter { it.startsWith("withdraw") })
        assertEquals(ExchangeStatus.PENDING, model.state.value.exchange?.status)
        assertTrue(model.state.value.canWithdraw)
    }

    @Test fun `leaving the thread within the window still withdraws`() = runTest(dispatcher) {
        repository.exchanges += exchange("ex", viewerRole = ExchangeRole.PROPOSER)
        val model = started()
        model.withdraw()
        runCurrent()
        val store = ViewModelStore()
        store.put("thread", model)
        store.clear()
        runCurrent()
        assertEquals(listOf("withdraw:ex"), repository.calls.filter { it.startsWith("withdraw") })
    }

    @Test fun `Deshacer once the request started does not cancel it`() = runTest(dispatcher) {
        repository.exchanges += exchange("ex", viewerRole = ExchangeRole.PROPOSER)
        val gate = CompletableDeferred<Unit>()
        repository.withdrawGate = gate
        val model = started()
        model.withdraw()
        advanceTimeBy(WITHDRAW_UNDO_WINDOW.inWholeMilliseconds + 1)
        runCurrent()

        model.undoWithdraw()
        runCurrent()
        assertTrue(model.state.value.withdrawing)
        gate.complete(Unit)
        runCurrent()

        assertEquals(listOf("withdraw:ex"), repository.calls.filter { it.startsWith("withdraw") })
        assertEquals(ExchangeStatus.WITHDRAWN, repository.exchanges.single().status)
        assertFalse(model.state.value.withdrawing)
        assertEquals(ExchangeStatus.WITHDRAWN, model.state.value.exchange?.status)
    }

    @Test fun `only the proposer of a pending proposal can withdraw it`() = runTest(dispatcher) {
        repository.exchanges += exchange("owner")
        repository.exchanges += exchange("accepted", ExchangeStatus.COORDINATING, ExchangeRole.PROPOSER)
        assertFalse(started("owner").state.value.canWithdraw)
        assertFalse(started("accepted").state.value.canWithdraw)
    }

    // endregion

    // region Coordination (6.09, 6.10, 6.34–6.37)

    @Test fun `Proponer hora without a place starts with the safe points, then the day and time`() = runTest(dispatcher) {
        repository.exchanges += exchange("ex", ExchangeStatus.COORDINATING)
        repository.points = listOf(kennedy)
        val model = started()
        model.planTime()
        runCurrent()
        assertEquals(PlannerStep.POINT, model.state.value.planner?.step)
        assertEquals(listOf(kennedy), model.state.value.safePoints)
        model.confirmPoint()
        runCurrent()
        assertEquals(PlannerStep.POINT, model.state.value.planner?.step)
        model.selectPoint("kennedy")
        runCurrent()
        model.confirmPoint()
        runCurrent()
        assertEquals(PlannerStep.TIME, model.state.value.planner?.step)
        assertEquals(LocalDate.of(2026, 12, 5), model.state.value.planner?.day)
        assertFalse(model.state.value.canProposeMeeting)
    }

    @Test fun `a meeting is proposed for the chosen day and time in the device zone`() = runTest(dispatcher) {
        repository.exchanges += exchange("ex", ExchangeStatus.COORDINATING)
        repository.points = listOf(kennedy)
        val model = started()
        model.planPlace()
        runCurrent()
        model.selectPoint("kennedy")
        runCurrent()
        model.confirmPoint()
        runCurrent()
        model.selectDay(LocalDate.of(2026, 12, 6))
        runCurrent()
        model.selectTime(LocalTime.of(10, 0))
        runCurrent()
        assertTrue(model.state.value.canProposeMeeting)
        model.proposeMeetingNow()
        runCurrent()
        assertEquals(
            listOf("proposeMeeting:ex:kennedy:2026-12-06T15:00:00Z"),
            repository.calls.filter { it.startsWith("proposeMeeting") },
        )
        assertNull(model.state.value.planner)
        assertTrue(model.state.value.meetingWaiting)
    }

    @Test fun `a time when the point is closed or already past cannot be proposed`() = runTest(dispatcher) {
        repository.exchanges += exchange("ex", ExchangeStatus.COORDINATING)
        repository.points = listOf(kennedy)
        val model = started()
        model.planPlace()
        runCurrent()
        model.selectPoint("kennedy")
        runCurrent()
        model.confirmPoint()
        runCurrent()
        model.selectTime(LocalTime.of(10, 0))
        runCurrent()
        assertFalse(model.state.value.canProposeMeeting)
        model.selectDay(LocalDate.of(2026, 12, 6))
        runCurrent()
        model.selectTime(LocalTime.of(21, 0))
        runCurrent()
        assertFalse(model.state.value.canProposeMeeting)
        model.proposeMeetingNow()
        runCurrent()
        assertTrue(repository.calls.none { it.startsWith("proposeMeeting") })
    }

    @Test fun `Cambiar opens the day and time for the proposed place`() = runTest(dispatcher) {
        repository.exchanges += exchange("ex", ExchangeStatus.COORDINATING).copy(meeting = meeting(ExchangeRole.PROPOSER))
        repository.points = listOf(kennedy)
        val model = started()
        assertTrue(model.state.value.meetingToAnswer)
        model.changeMeeting()
        runCurrent()
        assertEquals(PlannerStep.TIME, model.state.value.planner?.step)
        assertEquals(kennedy, model.state.value.plannerPoint)
    }

    @Test fun `the recipient accepts the meeting, Encuentro fijado (6_37)`() = runTest(dispatcher) {
        repository.exchanges += exchange("ex", ExchangeStatus.COORDINATING).copy(meeting = meeting(ExchangeRole.PROPOSER))
        val model = started()
        model.withdrawMeetingNow()
        runCurrent()
        model.acceptMeetingNow()
        runCurrent()
        assertEquals(listOf("acceptMeeting:ex:meet"), repository.calls.filter { it.contains("Meeting") })
        assertTrue(model.state.value.meetingFixed)
        assertFalse(model.state.value.meetingToAnswer)
    }

    @Test fun `the sender waits and can only withdraw the meeting (6_34)`() = runTest(dispatcher) {
        repository.exchanges += exchange("ex", ExchangeStatus.COORDINATING).copy(meeting = meeting(ExchangeRole.OWNER))
        val model = started()
        assertTrue(model.state.value.meetingWaiting)
        model.acceptMeetingNow()
        runCurrent()
        model.withdrawMeetingNow()
        runCurrent()
        assertEquals(listOf("withdrawMeeting:ex:meet"), repository.calls.filter { it.contains("Meeting") })
        assertFalse(model.state.value.meetingWaiting)
    }

    // endregion

    // region Cancel and block (6.39, 6.40, 7.05, 7.08)

    @Test fun `cancelling an accepted exchange ends it and the thread turns read-only`() = runTest(dispatcher) {
        repository.exchanges += exchange("ex", ExchangeStatus.MEETING_FIXED)
        val model = started()
        assertTrue(model.state.value.canCancel)
        model.cancel()
        runCurrent()
        assertEquals(listOf("cancel:ex"), repository.calls.filter { it.startsWith("cancel") })
        assertEquals(ExchangeStatus.CANCELLED, model.state.value.exchange?.status)
        assertFalse(model.state.value.canCompose)
        assertFalse(model.state.value.canCancel)
    }

    @Test fun `a pending proposal cannot be cancelled, only answered or withdrawn`() = runTest(dispatcher) {
        repository.exchanges += exchange("ex")
        val model = started()
        assertFalse(model.state.value.canCancel)
        model.cancel()
        runCurrent()
        assertTrue(repository.calls.none { it.startsWith("cancel") })
    }

    @Test fun `blocking ends the exchange, blocks, and the thread is read-only until Desbloquear`() = runTest(dispatcher) {
        repository.exchanges += exchange("ex", ExchangeStatus.COORDINATING)
        val model = started()
        model.block()
        runCurrent()
        assertEquals(listOf("cancel:ex", "block:lucia"), repository.calls.filter { it.startsWith("cancel") || it.startsWith("block") })
        assertTrue(model.state.value.exchange!!.blockedByViewer)
        assertFalse(model.state.value.canCompose)

        model.unblock()
        runCurrent()
        assertEquals(listOf("unblock:lucia"), repository.calls.filter { it.startsWith("unblock") })
        assertFalse(model.state.value.exchange!!.blockedByViewer)
        assertEquals(ExchangeStatus.CANCELLED, model.state.value.exchange?.status)
        assertFalse(model.state.value.canCompose)
    }

    @Test fun `a failed block reports it and leaves the thread as it was`() = runTest(dispatcher) {
        repository.exchanges += exchange("ex", ExchangeStatus.COORDINATING)
        val model = started()
        val events = eventsOf(model)
        repository.actionFailure = ExchangesError.Offline
        model.block()
        runCurrent()
        assertEquals(listOf(ThreadEvent.ActionFailed), events)
        assertFalse(model.state.value.exchange!!.blockedByViewer)
        assertTrue(model.state.value.canCompose)
    }

    // endregion
}
