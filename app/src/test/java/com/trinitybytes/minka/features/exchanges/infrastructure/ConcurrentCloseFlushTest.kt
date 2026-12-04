package com.trinitybytes.minka.features.exchanges.infrastructure

import com.trinitybytes.minka.core.network.minkaHttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The list poll and an open thread both flush offline closes; each attempt must count once. */
class ConcurrentCloseFlushTest {

    @Test fun twoConcurrentFlushesCountEachAttemptOnceAndStopAtThreeRetries() = runBlocking {
        val harness = ExchangesHarness()
        val calls = AtomicInteger()
        val failingServer = MockEngine { _ ->
            calls.incrementAndGet()
            delay(50)
            respond("{}", HttpStatusCode.InternalServerError)
        }
        val repository = KtorExchangesRepository(minkaHttpClient(failingServer), harness.sessions, harness.cache)
        harness.cache.savePendingCloses(
            "ana",
            listOf(PendingCloseDto("ex1", "MNK-TR-ABCD", attempts = 0, failed = false)),
        )

        suspend fun flushTwiceConcurrently() = awaitAll(
            async(Dispatchers.Default) { repository.syncPendingCloses() },
            async(Dispatchers.Default) { repository.syncPendingCloses() },
        )

        flushTwiceConcurrently()
        val afterTwo = harness.cache.pendingCloses("ana").single()
        assertEquals(2, calls.get())
        assertEquals(2, afterTwo.attempts)
        assertFalse(afterTwo.failed)

        flushTwiceConcurrently()
        val afterLimit = harness.cache.pendingCloses("ana").single()
        assertTrue(afterLimit.failed)
        assertEquals(3, afterLimit.attempts)
        assertEquals(3, calls.get())
    }
}
