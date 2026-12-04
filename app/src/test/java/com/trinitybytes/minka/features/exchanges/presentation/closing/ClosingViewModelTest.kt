package com.trinitybytes.minka.features.exchanges.presentation.closing

import com.trinitybytes.minka.core.domain.Outcome
import com.trinitybytes.minka.features.exchanges.application.ConfirmClose
import com.trinitybytes.minka.features.exchanges.application.GetClosingCode
import com.trinitybytes.minka.features.exchanges.application.ObserveExchangeThread
import com.trinitybytes.minka.features.exchanges.application.RetryClose
import com.trinitybytes.minka.features.exchanges.domain.ClosingCode
import com.trinitybytes.minka.features.exchanges.domain.CloseResult
import com.trinitybytes.minka.features.exchanges.domain.CodeEntry
import com.trinitybytes.minka.features.exchanges.domain.ExchangeRole
import com.trinitybytes.minka.features.exchanges.domain.ExchangeStatus
import com.trinitybytes.minka.features.exchanges.domain.ExchangesError
import com.trinitybytes.minka.features.exchanges.domain.LocalCloseState
import com.trinitybytes.minka.features.exchanges.domain.PendingClose
import com.trinitybytes.minka.features.exchanges.presentation.FakeExchangesRepository
import com.trinitybytes.minka.features.exchanges.presentation.exchange
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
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

/** 6.12–6.15 and 6.41–6.48: closing an exchange with the other person's code. */
@OptIn(ExperimentalCoroutinesApi::class)
class ClosingViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeExchangesRepository()

    @Before fun setUp() = Dispatchers.setMain(dispatcher)

    @After fun tearDown() = Dispatchers.resetMain()

    private fun model(mode: ClosingMode, status: ExchangeStatus = ExchangeStatus.MEETING_FIXED): ClosingViewModel {
        if (repository.exchanges.none { it.id == "ex" }) repository.exchanges += exchange("ex", status = status)
        return ClosingViewModel(
            ClosingRoute("ex", mode),
            ObserveExchangeThread(repository),
            GetClosingCode(repository),
            ConfirmClose(repository),
            RetryClose(repository),
        )
    }

    /** Collects the state like the screen does, so the thread is polled. */
    private fun TestScope.started(viewModel: ClosingViewModel): ClosingViewModel {
        backgroundScope.launch { viewModel.state.collect {} }
        runCurrent()
        return viewModel
    }

    /** The state once every pending update ran. */
    private fun TestScope.now(viewModel: ClosingViewModel): ClosingUiState {
        runCurrent()
        return viewModel.state.value
    }

    private val confirmations get() = repository.calls.filter { it.startsWith("confirmClose") }

    @Test
    fun `6_12 shows the code and its signed QR payload`() = runTest(dispatcher) {
        val viewModel = started(model(ClosingMode.SHOW))
        assertEquals(ClosingStage.SHOW_CODE, now(viewModel).stage)
        assertEquals(ClosingCode("ex", "MNK-TR-7KPW", "token"), now(viewModel).code)
        assertEquals("MNK-TR-", now(viewModel).code!!.code.take(7))
    }

    @Test
    fun `a code that could not be loaded says so and loads again on retry`() = runTest(dispatcher) {
        repository.actionFailure = ExchangesError.Offline
        val viewModel = started(model(ClosingMode.SHOW))
        assertNull(now(viewModel).code)
        assertTrue(now(viewModel).codeFailed)

        repository.actionFailure = null
        viewModel.reload()
        assertEquals("MNK-TR-7KPW", now(viewModel).code?.code)
        assertFalse(now(viewModel).codeFailed)
    }

    @Test
    fun `typing keeps only four characters of the closing alphabet, in capitals`() = runTest(dispatcher) {
        val viewModel = started(model(ClosingMode.TYPE))
        viewModel.onTypedChange("0o1-ab8c9d")
        assertEquals("AC9D", now(viewModel).typed)
        viewModel.onTypedChange("7kpwxyz")
        assertEquals("7KPW", now(viewModel).typed)
    }

    @Test
    fun `a valid typed code asks to confirm first and sends only on Confirmar intercambio`() = runTest(dispatcher) {
        val viewModel = started(model(ClosingMode.TYPE))
        viewModel.onTypedChange("7kpw")
        viewModel.submitTyped()
        runCurrent()
        assertEquals(ClosingStage.CONFIRM, now(viewModel).stage)
        assertFalse(now(viewModel).counterpartConfirmed)
        assertTrue(confirmations.isEmpty())

        viewModel.confirm()
        runCurrent()
        assertEquals(listOf("confirmClose:ex:${CodeEntry.Typed("MNK-TR-7KPW")}"), confirmations)
        assertEquals(ClosingStage.WAITING, now(viewModel).stage)
    }

    @Test
    fun `an incomplete code shows the error and asks nothing`() = runTest(dispatcher) {
        val viewModel = started(model(ClosingMode.TYPE))
        viewModel.onTypedChange("7k")
        viewModel.submitTyped()
        assertTrue(now(viewModel).typedError)
        assertEquals(ClosingStage.TYPE, now(viewModel).stage)
        viewModel.onTypedChange("7kp")
        assertFalse(now(viewModel).typedError)
        assertTrue(confirmations.isEmpty())
    }

    @Test
    fun `a code that does not match goes back to the field with 6_43`() = runTest(dispatcher) {
        val viewModel = started(model(ClosingMode.TYPE))
        repository.closeOutcome = Outcome.Failure(ExchangesError.WrongCode)
        viewModel.onTypedChange("7kpm")
        viewModel.submitTyped()
        viewModel.confirm()
        runCurrent()
        assertEquals(ClosingStage.TYPE, now(viewModel).stage)
        assertTrue(now(viewModel).typedError)
        assertEquals("7KPM", now(viewModel).typed)
    }

    @Test
    fun `a scan of another exchange shows 6_42 and a scan of this one asks to confirm`() = runTest(dispatcher) {
        val viewModel = started(model(ClosingMode.SCAN))
        assertEquals(ClosingStage.SCAN, now(viewModel).stage)
        viewModel.onScanned("MNK1|ex-other|MNK-TR-7KPW|token")
        assertTrue(now(viewModel).scanError)
        viewModel.onScanned("not a minka code")
        assertTrue(now(viewModel).scanError)
        assertEquals(ClosingStage.SCAN, now(viewModel).stage)

        val payload = ClosingCode("ex", "MNK-TR-7KPW", "token").payload
        viewModel.onScanned(payload)
        assertFalse(now(viewModel).scanError)
        assertEquals(ClosingStage.CONFIRM, now(viewModel).stage)
        viewModel.confirm()
        runCurrent()
        assertEquals(listOf("confirmClose:ex:${CodeEntry.Scanned(payload)}"), confirmations)
    }

    @Test
    fun `when the other person confirmed first, confirming needs no code and completes it`() = runTest(dispatcher) {
        repository.exchanges += exchange("ex", status = ExchangeStatus.CLOSING).copy(
            confirmedBy = setOf(ExchangeRole.PROPOSER),
        )
        val viewModel = started(model(ClosingMode.SHOW))
        assertEquals(ClosingStage.CONFIRM, now(viewModel).stage)
        assertTrue(now(viewModel).counterpartConfirmed)
        viewModel.confirm()
        runCurrent()
        assertEquals(listOf("confirmClose:ex:null"), confirmations)
        assertEquals(ClosingStage.COMPLETED, now(viewModel).stage)
    }

    @Test
    fun `the code screen moves on by itself when the other person scans it`() = runTest(dispatcher) {
        val viewModel = started(model(ClosingMode.SHOW))
        assertEquals(ClosingStage.SHOW_CODE, now(viewModel).stage)
        repository.exchanges[0] = repository.exchanges[0].copy(
            status = ExchangeStatus.CLOSING,
            confirmedBy = setOf(ExchangeRole.PROPOSER),
        )
        dispatcher.scheduler.advanceTimeBy(5_001)
        runCurrent()
        assertEquals(ClosingStage.CONFIRM, now(viewModel).stage)
    }

    @Test
    fun `Todavía no confirms nothing and goes back to the thread`() = runTest(dispatcher) {
        val viewModel = started(model(ClosingMode.TYPE))
        viewModel.onTypedChange("7kpw")
        viewModel.submitTyped()
        val event = backgroundScope.launch { assertEquals(ClosingEvent.Back, viewModel.events.first()) }
        viewModel.notYet()
        runCurrent()
        assertTrue(event.isCompleted)
        assertNull(now(viewModel).entry)
        assertTrue(confirmations.isEmpty())
    }

    @Test
    fun `offline, a verified scan is saved and shows 6_15`() = runTest(dispatcher) {
        val viewModel = started(model(ClosingMode.SCAN))
        repository.closeOutcome = Outcome.Success(CloseResult.PendingSync)
        viewModel.onScanned(ClosingCode("ex", "MNK-TR-7KPW", "token").payload)
        viewModel.confirm()
        runCurrent()
        assertEquals(ClosingStage.SAVED_OFFLINE, now(viewModel).stage)
    }

    @Test
    fun `offline, a typed code cannot be confirmed and says so`() = runTest(dispatcher) {
        val viewModel = started(model(ClosingMode.TYPE))
        repository.closeOutcome = Outcome.Failure(ExchangesError.Offline)
        val event = backgroundScope.launch { assertEquals(ClosingEvent.NeedsConnection, viewModel.events.first()) }
        viewModel.onTypedChange("7kpw")
        viewModel.submitTyped()
        viewModel.confirm()
        runCurrent()
        assertTrue(event.isCompleted)
        assertEquals(ClosingStage.CONFIRM, now(viewModel).stage)
        assertFalse(now(viewModel).confirming)
    }

    @Test
    fun `a close that could not be registered offers Reintentar (6_48)`() = runTest(dispatcher) {
        repository.exchanges += exchange("ex", status = ExchangeStatus.MEETING_FIXED).copy(
            localClose = LocalCloseState.SYNC_FAILED,
        )
        repository.pending = listOf(PendingClose("ex", "MNK-TR-7KPW", attempts = 3, failed = true))
        val viewModel = started(model(ClosingMode.STATUS))
        assertEquals(ClosingStage.SYNC_FAILED, now(viewModel).stage)
        viewModel.retry()
        runCurrent()
        assertEquals(listOf("confirmClose:ex:${CodeEntry.Typed("MNK-TR-7KPW")}"), confirmations)
        assertEquals(ClosingStage.WAITING, now(viewModel).stage)
    }

    @Test
    fun `a close saved offline reads 6_15 from the thread too`() = runTest(dispatcher) {
        repository.exchanges += exchange("ex", status = ExchangeStatus.MEETING_FIXED).copy(
            localClose = LocalCloseState.PENDING_SYNC,
        )
        assertEquals(ClosingStage.SAVED_OFFLINE, now(started(model(ClosingMode.STATUS))).stage)
    }
}
