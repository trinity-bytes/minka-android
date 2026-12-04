package com.trinitybytes.minka.features.exchanges.presentation

import com.trinitybytes.minka.features.exchanges.application.ObserveNeedsActionCount
import com.trinitybytes.minka.features.exchanges.domain.ExchangeRole
import com.trinitybytes.minka.features.exchanges.domain.ExchangeStatus
import com.trinitybytes.minka.features.exchanges.domain.ExchangesError
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ExchangesBadgeViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeExchangesRepository()

    @Before fun setUp() = Dispatchers.setMain(dispatcher)

    @After fun tearDown() = Dispatchers.resetMain()

    @Test fun `counts the exchanges that need the viewer, kept when a poll fails`() = runTest(dispatcher) {
        repository.exchanges += exchange("new") // a proposal to answer
        repository.exchanges += exchange("rate", ExchangeStatus.COMPLETED) // to rate
        repository.exchanges += exchange("sent", viewerRole = ExchangeRole.PROPOSER) // waits for the other
        repository.exchanges += exchange("rated", ExchangeStatus.COMPLETED, viewerRated = true)
        val model = ExchangesBadgeViewModel(ObserveNeedsActionCount(repository))
        assertEquals(0, model.count.value)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { model.count.collect {} }
        runCurrent()
        assertEquals(2, model.count.value)

        repository.listFailure = ExchangesError.Offline
        advanceTimeBy(5_001)
        assertEquals(2, model.count.value)

        repository.listFailure = null
        repository.exchanges.removeAt(0)
        advanceTimeBy(5_001)
        assertEquals(1, model.count.value)
    }

    @Test fun `each poll first sends the closes confirmed offline, like the list and the thread`() = runTest(dispatcher) {
        val model = ExchangesBadgeViewModel(ObserveNeedsActionCount(repository))
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { model.count.collect {} }
        runCurrent()
        assertEquals(listOf("syncPendingCloses", "exchanges"), repository.calls)
    }
}
