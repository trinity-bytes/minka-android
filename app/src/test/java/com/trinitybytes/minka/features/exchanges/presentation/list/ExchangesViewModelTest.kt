package com.trinitybytes.minka.features.exchanges.presentation.list

import androidx.lifecycle.SavedStateHandle
import com.trinitybytes.minka.features.exchanges.application.ObserveExchanges
import com.trinitybytes.minka.features.exchanges.application.RejectProposal
import com.trinitybytes.minka.features.exchanges.domain.ExchangeGroup
import com.trinitybytes.minka.features.exchanges.domain.ExchangeRole
import com.trinitybytes.minka.features.exchanges.domain.ExchangeStatus
import com.trinitybytes.minka.features.exchanges.domain.ExchangesError
import com.trinitybytes.minka.features.exchanges.presentation.FakeExchangesRepository
import com.trinitybytes.minka.features.exchanges.presentation.exchange
import com.trinitybytes.minka.navigation.ExchangesRequest
import com.trinitybytes.minka.navigation.ExchangesRequestEvent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
class ExchangesViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeExchangesRepository()
    private val handle = SavedStateHandle()

    @Before fun setUp() = Dispatchers.setMain(dispatcher)

    @After fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.started(): ExchangesViewModel {
        val model = ExchangesViewModel(ObserveExchanges(repository), RejectProposal(repository), handle)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { model.state.collect {} }
        runCurrent()
        return model
    }

    private fun seed() {
        repository.exchanges += exchange("answer")
        repository.exchanges += exchange("coord", ExchangeStatus.COORDINATING)
        repository.exchanges += exchange("rejected", ExchangeStatus.REJECTED)
    }

    @Test fun `loads the list into the Activos groups and Historial`() = runTest(dispatcher) {
        seed()
        val model = ExchangesViewModel(ObserveExchanges(repository), RejectProposal(repository), handle)
        assertTrue(model.state.value.loading)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { model.state.collect {} }
        runCurrent()
        val state = model.state.value
        assertFalse(state.loading)
        assertFalse(state.offline)
        assertEquals(listOf(ExchangeGroup.TO_ANSWER, ExchangeGroup.COORDINATING), state.sections.map { it.group })
        assertEquals(listOf("rejected"), state.history.map { it.id })
    }

    @Test fun `polls again every five seconds`() = runTest(dispatcher) {
        val model = started()
        assertEquals(1, repository.calls.count { it == "exchanges" })
        repository.exchanges += exchange("answer")
        advanceTimeBy(5_001)
        assertEquals(2, repository.calls.count { it == "exchanges" })
        assertEquals("answer", model.state.value.sections.single().exchanges.single().id)
    }

    @Test fun `a cached list shows at full contrast and flags offline (6_23)`() = runTest(dispatcher) {
        seed()
        repository.fromCache = true
        val model = started()
        assertTrue(model.state.value.offline)
        assertEquals(3, model.state.value.exchanges.size)
        assertFalse(model.state.value.failed)
    }

    @Test fun `a failed poll keeps the last list and marks it offline`() = runTest(dispatcher) {
        seed()
        val model = started()
        repository.listFailure = ExchangesError.Offline
        advanceTimeBy(5_001)
        assertTrue(model.state.value.offline)
        assertEquals(3, model.state.value.exchanges.size)
    }

    @Test fun `a first load without cache fails to the offline page`() = runTest(dispatcher) {
        repository.listFailure = ExchangesError.Offline
        val model = started()
        assertTrue(model.state.value.failed)
        assertTrue(model.state.value.offlineFailure)
    }

    @Test fun `a filter request narrows Activos to one listing and the chip clears it (6_27)`() = runTest(dispatcher) {
        seed()
        repository.exchanges += exchange("lamp", requestedId = "lamp")
        val model = started()
        model.selectTab(ExchangesTabKind.HISTORY)
        model.onRequest(ExchangesRequestEvent(1, ExchangesRequest.FilterByListing("lamp", "Lámpara")))
        runCurrent()
        assertEquals(ExchangesTabKind.ACTIVE, model.state.value.tab)
        assertEquals(ListingFilter("lamp", "Lámpara"), model.state.value.filter)
        assertEquals(listOf("lamp"), model.state.value.sections.flatMap { it.exchanges }.map { it.id })
        model.clearFilter()
        runCurrent()
        assertNull(model.state.value.filter)
        assertEquals(3, model.state.value.sections.flatMap { it.exchanges }.size)
    }

    @Test fun `a request is handled once, also after recreation`() = runTest(dispatcher) {
        seed()
        val model = started()
        val event = ExchangesRequestEvent(1, ExchangesRequest.FilterByListing("bike", "Bicicleta"))
        model.onRequest(event)
        model.clearFilter()
        model.onRequest(event)
        runCurrent()
        assertNull(model.state.value.filter)
        val recreated = started()
        recreated.onRequest(event)
        runCurrent()
        assertNull(recreated.state.value.filter)
    }

    @Test fun `a rejection hides the row and is sent when the undo window ends (6_26)`() = runTest(dispatcher) {
        seed()
        val model = started()
        model.onRequest(ExchangesRequestEvent(1, ExchangesRequest.Reject("answer", "Lucía M.")))
        runCurrent()
        assertEquals(PendingReject("answer", "Lucía M."), model.state.value.pendingReject)
        assertTrue(model.state.value.sections.flatMap { it.exchanges }.none { it.id == "answer" })
        advanceTimeBy(REJECT_UNDO_WINDOW.inWholeMilliseconds - 1)
        assertTrue(repository.calls.none { it.startsWith("reject") })

        advanceTimeBy(2)
        assertEquals(listOf("reject:answer"), repository.calls.filter { it.startsWith("reject") })
        assertNull(model.state.value.pendingReject)
        assertTrue(model.state.value.sections.flatMap { it.exchanges }.none { it.id == "answer" })
        assertEquals(ExchangeStatus.REJECTED, model.state.value.history.single { it.id == "answer" }.status)
    }

    @Test fun `Deshacer brings the proposal back and sends nothing`() = runTest(dispatcher) {
        seed()
        val model = started()
        model.onRequest(ExchangesRequestEvent(1, ExchangesRequest.Reject("answer", "Lucía M.")))
        runCurrent()
        model.undoReject()
        advanceTimeBy(REJECT_UNDO_WINDOW.inWholeMilliseconds + 1)
        assertTrue(repository.calls.none { it.startsWith("reject") })
        assertNull(model.state.value.pendingReject)
        assertEquals("answer", model.state.value.sections.first().exchanges.single().id)
    }

    @Test fun `a failed rejection brings the row back and reports it`() = runTest(dispatcher) {
        seed()
        val model = started()
        val events = mutableListOf<ExchangesEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { model.events.toList(events) }
        repository.actionFailure = ExchangesError.Offline
        model.onRequest(ExchangesRequestEvent(1, ExchangesRequest.Reject("answer", "Lucía M.")))
        advanceTimeBy(REJECT_UNDO_WINDOW.inWholeMilliseconds + 1)
        assertEquals(listOf(ExchangesEvent.RejectFailed), events)
        assertEquals("answer", model.state.value.sections.first().exchanges.single().id)
    }

    @Test fun `the selected tab survives recreation`() = runTest(dispatcher) {
        started().selectTab(ExchangesTabKind.HISTORY)
        assertEquals(ExchangesTabKind.HISTORY, started().state.value.tab)
    }

    @Test fun `the proposer's waiting proposal sits under Esperando respuesta`() = runTest(dispatcher) {
        repository.exchanges += exchange("wait", viewerRole = ExchangeRole.PROPOSER)
        val model = started()
        assertEquals(ExchangeGroup.WAITING, model.state.value.sections.single().group)
    }
}
