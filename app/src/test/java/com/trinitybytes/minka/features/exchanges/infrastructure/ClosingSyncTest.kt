package com.trinitybytes.minka.features.exchanges.infrastructure

import com.trinitybytes.minka.core.network.MinkaJson
import com.trinitybytes.minka.core.network.minkaHttpClient
import com.trinitybytes.minka.features.exchanges.application.ObserveExchangeThread
import com.trinitybytes.minka.features.exchanges.application.ObserveExchanges
import com.trinitybytes.minka.features.exchanges.application.RetryClose
import com.trinitybytes.minka.features.exchanges.domain.CloseResult
import com.trinitybytes.minka.features.exchanges.domain.CodeEntry
import com.trinitybytes.minka.features.exchanges.domain.Exchange
import com.trinitybytes.minka.features.exchanges.domain.ExchangeStatus
import com.trinitybytes.minka.features.exchanges.domain.ExchangesError
import com.trinitybytes.minka.features.exchanges.domain.LocalCloseState
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import java.io.IOException
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 6.15 and 6.48 (finding 30, D3): how a close confirmed offline reaches the server. */
@OptIn(ExperimentalCoroutinesApi::class)
class ClosingSyncTest {
    private val harness = ExchangesHarness()
    private val repository = harness.repository

    /** Lucía owns, Ana proposed; a meeting is fixed and Ana is signed in with the thread cached. */
    private suspend fun meetingFixed(): Exchange {
        val requested = harness.publishAs("lucia", "Lámpara")
        val offered = harness.publishAs("ana", "Libro")
        harness.signInAs("ana")
        val exchange = repository.propose(requested.id, listOf(offered.id), null).ok()
        harness.signInAs("lucia")
        repository.accept(exchange.id).ok()
        harness.signInAs("ana")
        val point = repository.safePoints().ok().first()
        val meeting = repository.proposeMeeting(exchange.id, point.id, harness.clock.now.plus(1, ChronoUnit.DAYS)).ok()
        harness.signInAs("lucia")
        repository.acceptMeeting(exchange.id, meeting.meeting!!.id).ok()
        harness.signInAs("ana")
        repository.thread(exchange.id).ok()
        return exchange
    }

    private suspend fun luciaPayload(id: String): String {
        harness.signInAs("lucia")
        val code = repository.closingCode(id).ok()
        harness.signInAs("ana")
        return code.payload
    }

    @Test
    fun `the exchanges list sends a close saved offline once the connection is back`() = runTest {
        val exchange = meetingFixed()
        val payload = luciaPayload(exchange.id)
        harness.offline = true
        assertEquals(CloseResult.PendingSync, repository.confirmClose(exchange.id, CodeEntry.Scanned(payload)).ok())
        harness.offline = false

        val list = ObserveExchanges(repository)().first().ok().value

        assertTrue(repository.pendingCloses().isEmpty())
        val synced = list.single { it.id == exchange.id }
        assertEquals(ExchangeStatus.CLOSING, synced.status)
        assertNull(synced.localClose)
    }

    @Test
    fun `an open thread sends a close saved offline once the connection is back`() = runTest {
        val exchange = meetingFixed()
        val payload = luciaPayload(exchange.id)
        harness.offline = true
        assertEquals(CloseResult.PendingSync, repository.confirmClose(exchange.id, CodeEntry.Scanned(payload)).ok())
        assertEquals(
            LocalCloseState.PENDING_SYNC,
            ObserveExchangeThread(repository)(exchange.id).first().ok().value.exchange.localClose,
        )
        harness.offline = false

        val thread = ObserveExchangeThread(repository)(exchange.id).first().ok().value

        assertTrue(repository.pendingCloses().isEmpty())
        assertEquals(ExchangeStatus.CLOSING, thread.exchange.status)
        assertNull(thread.exchange.localClose)
    }

    @Test
    fun `Reintentar sends a failed close again and clears it on success (6_48)`() = runTest {
        val exchange = meetingFixed()
        val code = luciaPayload(exchange.id).split("|")[2]
        harness.cache.savePendingCloses("ana", listOf(PendingCloseDto(exchange.id, code, attempts = 3, failed = true)))
        assertEquals(LocalCloseState.SYNC_FAILED, repository.thread(exchange.id).ok().value.exchange.localClose)

        val result = RetryClose(repository)(exchange.id).ok() as CloseResult.Recorded

        assertEquals(ExchangeStatus.CLOSING, result.exchange.status)
        assertTrue(repository.pendingCloses().isEmpty())
        assertNull(repository.thread(exchange.id).ok().value.exchange.localClose)
    }

    @Test
    fun `a scan queued during a flush is sent by the next flush`() = runTest {
        val first = meetingFixed().id
        val second = meetingFixed().id
        val scan = CodeEntry.Scanned(luciaPayload(second))
        val firstScan = CodeEntry.Scanned(luciaPayload(first))
        harness.offline = true
        assertEquals(CloseResult.PendingSync, repository.confirmClose(first, firstScan).ok())

        val gate = CompletableDeferred<Unit>()
        val calls = mutableListOf<String>()
        val engine = MockEngine.create {
            dispatcher = StandardTestDispatcher(testScheduler)
            addHandler { request ->
                val id = request.url.encodedPath.substringBeforeLast('/').substringAfterLast('/')
                calls += id
                if (id == first) gate.await()
                if (id == second && calls.count { it == second } == 1) throw IOException("Offline scan")
                respond(closeResponse(id), headers = headersOf("Content-Type", "application/json"))
            }
        }
        minkaHttpClient(engine).use { client ->
            val repo = KtorExchangesRepository(client, harness.sessions, harness.cache)
            val flush = async { repo.syncPendingCloses() }
            runCurrent()
            assertEquals(listOf(first), calls)
            val enqueue = async { repo.confirmClose(second, scan) }
            runCurrent()
            assertEquals(listOf(first, second), calls)
            gate.complete(Unit)
            assertTrue(flush.await().isEmpty())
            assertEquals(CloseResult.PendingSync, enqueue.await().ok())
            assertEquals(second, repo.pendingCloses().single().exchangeId)
            assertTrue(repo.syncPendingCloses().isEmpty())
            assertTrue(repo.pendingCloses().isEmpty())
            assertEquals(listOf(first, second, second), calls)
        }
    }

    @Test
    fun `a successful retry during a flush stays removed`() = runTest {
        val first = meetingFixed().id
        val second = meetingFixed().id
        val code = luciaPayload(second).split("|")[2]
        harness.cache.savePendingCloses(
            "ana", listOf(PendingCloseDto(first, "MNK-TR-ABCD"), PendingCloseDto(second, code, 3, true)),
        )
        val gate = CompletableDeferred<Unit>()
        val calls = mutableListOf<String>()
        val engine = MockEngine.create {
            dispatcher = StandardTestDispatcher(testScheduler)
            addHandler { request ->
                val id = request.url.encodedPath.substringBeforeLast('/').substringAfterLast('/')
                calls += id
                if (id == first) gate.await()
                respond(closeResponse(id), headers = headersOf("Content-Type", "application/json"))
            }
        }
        minkaHttpClient(engine).use { client ->
            val repo = KtorExchangesRepository(client, harness.sessions, harness.cache)
            val flush = async { repo.syncPendingCloses() }
            runCurrent()
            assertEquals(listOf(first), calls)
            val retry = async { RetryClose(repo)(second) }
            runCurrent()
            assertEquals(listOf(first, second), calls)
            gate.complete(Unit)
            assertEquals(second, flush.await().single().exchangeId)
            assertEquals(second, (retry.await().ok() as CloseResult.Recorded).exchange.id)
            assertTrue(repo.pendingCloses().isEmpty())
            assertTrue(repo.syncPendingCloses().isEmpty())
            assertEquals(listOf(first, second), calls)
        }
    }

    @Test
    fun `a second flush and a scan wait for the running flush and nothing is sent twice or lost`() = runTest {
        val first = meetingFixed().id
        val second = meetingFixed().id
        val scan = CodeEntry.Scanned(luciaPayload(second))
        harness.cache.savePendingCloses("ana", listOf(PendingCloseDto(first, "MNK-TR-ABCD")))
        val gate = CompletableDeferred<Unit>()
        val calls = mutableListOf<String>()
        val engine = MockEngine.create {
            dispatcher = StandardTestDispatcher(testScheduler)
            addHandler { request ->
                val id = request.url.encodedPath.substringBeforeLast('/').substringAfterLast('/')
                calls += id
                if (id == first) gate.await()
                if (id == second) throw IOException("Offline scan")
                respond(closeResponse(id), headers = headersOf("Content-Type", "application/json"))
            }
        }
        minkaHttpClient(engine).use { client ->
            val repo = KtorExchangesRepository(client, harness.sessions, harness.cache)
            val running = async { repo.syncPendingCloses() }
            runCurrent()
            val waiting = async { repo.syncPendingCloses() }
            val enqueue = async { repo.confirmClose(second, scan) }
            runCurrent()
            assertEquals(1, calls.count { it == first })
            gate.complete(Unit)
            running.await()
            waiting.await()
            assertEquals(CloseResult.PendingSync, enqueue.await().ok())
            assertEquals(1, calls.count { it == first })
            assertEquals(listOf(second), repo.pendingCloses().map { it.exchangeId })
        }
    }

    @Test
    fun `a flush cancelled while it holds the queue releases it and loses nothing`() = runTest {
        val first = meetingFixed().id
        val second = meetingFixed().id
        val scan = CodeEntry.Scanned(luciaPayload(second))
        harness.cache.savePendingCloses("ana", listOf(PendingCloseDto(first, "MNK-TR-ABCD")))
        var block = true
        val gate = CompletableDeferred<Unit>()
        val engine = MockEngine.create {
            dispatcher = StandardTestDispatcher(testScheduler)
            addHandler { request ->
                val id = request.url.encodedPath.substringBeforeLast('/').substringAfterLast('/')
                if (id == first && block) gate.await()
                if (id == second && block) throw IOException("Offline scan")
                respond(closeResponse(id), headers = headersOf("Content-Type", "application/json"))
            }
        }
        minkaHttpClient(engine).use { client ->
            val repo = KtorExchangesRepository(client, harness.sessions, harness.cache)
            val flush = async { repo.syncPendingCloses() }
            runCurrent()
            val enqueue = async { repo.confirmClose(second, scan) }
            runCurrent()
            flush.cancelAndJoin()
            assertEquals(CloseResult.PendingSync, enqueue.await().ok())
            assertEquals(setOf(first, second), repo.pendingCloses().map { it.exchangeId }.toSet())
            block = false
            assertTrue(repo.syncPendingCloses().isEmpty())
            assertTrue(repo.pendingCloses().isEmpty())
        }
    }

    private suspend fun closeResponse(id: String) =
        MinkaJson.encodeToString(ExchangeDto.serializer(), harness.cache.thread("ana", id)!!.exchange)

    @Test
    fun `Reintentar without a saved close is refused`() = runTest {
        val exchange = meetingFixed()
        assertEquals(ExchangesError.InvalidState, RetryClose(repository)(exchange.id).failure())
    }
}
