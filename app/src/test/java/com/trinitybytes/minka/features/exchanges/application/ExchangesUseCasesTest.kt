package com.trinitybytes.minka.features.exchanges.application

import com.trinitybytes.minka.core.domain.Outcome
import com.trinitybytes.minka.features.exchanges.domain.ExchangeThread
import com.trinitybytes.minka.features.exchanges.domain.ExchangesOutcome
import com.trinitybytes.minka.features.exchanges.domain.ExchangesRepository
import com.trinitybytes.minka.features.exchanges.infrastructure.ExchangesHarness
import com.trinitybytes.minka.features.exchanges.infrastructure.ok
import com.trinitybytes.minka.features.items.domain.Loaded
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class ExchangesUseCasesTest {
    @Test
    fun `the open thread is fetched now and then once per interval while collected (D10)`() = runTest {
        val harness = ExchangesHarness(user = "user-ana")
        val seeded = harness.repository.thread("ex-seed-coordinating").ok().value
        val fetchedAt = mutableListOf<Long>()
        val repository = object : ExchangesRepository by harness.repository {
            override suspend fun thread(id: String): ExchangesOutcome<Loaded<ExchangeThread>> {
                fetchedAt += currentTime
                return Outcome.Success(Loaded(seeded))
            }
        }
        val job = launch { ObserveExchangeThread(repository)("ex-seed-coordinating", every = 5.seconds).take(3).toList() }
        runCurrent()
        assertEquals(listOf(0L), fetchedAt)
        advanceTimeBy(4_999)
        assertEquals(listOf(0L), fetchedAt)
        advanceTimeBy(5_002)
        job.join()
        assertEquals(listOf(0L, 5_000L, 10_000L), fetchedAt)
    }

    @Test
    fun `the badge counts the exchanges that need the viewer (D7)`() = runTest {
        val harness = ExchangesHarness(user = "user-ana")
        val count = ObserveNeedsActionCount(harness.repository)().take(1).toList().single().ok()
        assertEquals(5, count)
    }
}
