package com.trinitybytes.minka.features.exchanges.presentation

import com.trinitybytes.minka.core.domain.Loaded
import com.trinitybytes.minka.core.domain.Outcome
import com.trinitybytes.minka.features.exchanges.domain.ExchangeStatus
import com.trinitybytes.minka.features.exchanges.domain.ExchangesError
import com.trinitybytes.minka.features.exchanges.domain.ExchangesOutcome
import java.time.Instant
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class PolledTest {
    private fun ok(value: String, fromCache: Boolean = false): ExchangesOutcome<Loaded<String>> =
        Outcome.Success(Loaded(value, fromCache))

    private fun failed(error: ExchangesError): ExchangesOutcome<Loaded<String>> = Outcome.Failure(error)

    private suspend fun Flow<Polled<String>>.all(): List<Polled<String>> = toList()

    @Test fun `starts loading, then holds each success`() = runTest {
        val polled = flowOf(0).polled { flowOf(ok("a"), ok("b", fromCache = true)) }.all()
        assertEquals(
            listOf(Polled(), Polled(false, "a"), Polled(false, "b", offline = true)),
            polled,
        )
    }

    @Test fun `a first failure carries its error and no value`() = runTest {
        val polled = flowOf(0).polled { flowOf(failed(ExchangesError.NotFound)) }.all()
        assertEquals(Polled<String>(false, null, false, ExchangesError.NotFound), polled.last())
    }

    @Test fun `a later failure keeps the value, flags offline only for no connection, and hides the error`() = runTest {
        val offline = flowOf(0).polled { flowOf(ok("a"), failed(ExchangesError.Offline)) }.all().last()
        assertEquals(Polled(false, "a", offline = true, error = null), offline)
        val other = flowOf(0).polled { flowOf(ok("a"), failed(ExchangesError.NotFound)) }.all().last()
        assertEquals(Polled(false, "a", offline = false, error = null), other)
    }

    @Test fun `a success after a failure clears the offline flag`() = runTest {
        val polled = flowOf(0).polled { flowOf(ok("a"), failed(ExchangesError.Offline), ok("b")) }.all().last()
        assertEquals(Polled(false, "b"), polled)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test fun `a new retry observes again and keeps what it had meanwhile`() = runTest {
        val retries = MutableStateFlow(0)
        var calls = 0
        val seen = mutableListOf<Polled<String>>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            retries.polled { flow { emit(ok("poll-${++calls}")) } }.toList(seen)
        }
        assertEquals(listOf(null, "poll-1"), seen.map { it.value })
        retries.value = 1
        assertEquals(listOf(null, "poll-1", "poll-2"), seen.map { it.value })
    }

    @Test fun `a recorded exchange stands until a newer one is fetched`() {
        val fetched = exchange("ex", updatedAt = Instant.parse("2026-11-20T10:00:00Z"))
        val recorded = fetched.copy(status = ExchangeStatus.COORDINATING, updatedAt = fetched.updatedAt.plusSeconds(1))
        assertSame(recorded, fetched.overlay(recorded))
        assertSame(recorded, recorded.overlay(recorded))
        val newer = fetched.copy(status = ExchangeStatus.CANCELLED, updatedAt = recorded.updatedAt.plusSeconds(1))
        assertSame(newer, newer.overlay(recorded))
        assertSame(fetched, fetched.overlay(null))
        assertSame(fetched, fetched.overlay(exchange("other").copy(updatedAt = recorded.updatedAt)))
    }

    @Test fun `a fetched exchange with the same updatedAt replaces the recorded one`() {
        // Blocking does not bump updatedAt, so a poll after "cancel, then block" carries the block at the same time.
        val recorded = exchange("ex", status = ExchangeStatus.CANCELLED)
        val fetched = recorded.copy(blockedByViewer = true)
        val shown = fetched.overlay(recorded)
        assertSame(fetched, shown)
        assertEquals(true, shown.blockedByViewer)
    }
}
