package com.trinitybytes.minka.features.exchanges.presentation.thread

import com.trinitybytes.minka.features.exchanges.application.AcceptProposal
import com.trinitybytes.minka.features.exchanges.application.ObserveExchangeThread
import com.trinitybytes.minka.features.exchanges.domain.ExchangeRole
import com.trinitybytes.minka.features.exchanges.domain.ExchangeStatus
import com.trinitybytes.minka.features.exchanges.domain.ExchangesError
import com.trinitybytes.minka.features.exchanges.presentation.ExchangeThreadRoute
import com.trinitybytes.minka.features.exchanges.presentation.FakeExchangesRepository
import com.trinitybytes.minka.features.exchanges.presentation.exchange
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ExchangeThreadViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeExchangesRepository()

    @Before fun setUp() = Dispatchers.setMain(dispatcher)

    @After fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.started(id: String = "ex"): ExchangeThreadViewModel {
        val model = ExchangeThreadViewModel(
            ExchangeThreadRoute(id),
            ObserveExchangeThread(repository),
            AcceptProposal(repository),
        )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { model.state.collect {} }
        runCurrent()
        return model
    }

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
        val events = mutableListOf<ThreadEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { model.events.toList(events) }
        model.accept()
        runCurrent()
        assertEquals(listOf(ThreadEvent.AcceptFailed), events)
        assertEquals(ExchangeStatus.PENDING, model.state.value.exchange?.status)
        assertTrue(model.state.value.canAnswer)
    }

    @Test fun `an unknown thread shows the error page`() = runTest(dispatcher) {
        val model = started("missing")
        assertEquals(ExchangesError.NotFound, model.state.value.error)
        assertFalse(model.state.value.loading)
    }
}
