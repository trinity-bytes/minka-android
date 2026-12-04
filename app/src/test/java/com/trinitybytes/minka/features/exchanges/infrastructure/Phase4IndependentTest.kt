package com.trinitybytes.minka.features.exchanges.infrastructure

import com.trinitybytes.minka.core.network.MockApi
import com.trinitybytes.minka.core.network.MockConnection
import com.trinitybytes.minka.core.network.MockReply
import com.trinitybytes.minka.core.network.MockRoute
import com.trinitybytes.minka.core.network.minkaHttpClient
import com.trinitybytes.minka.features.exchanges.domain.ExchangeStatus
import com.trinitybytes.minka.features.exchanges.domain.ExchangesError
import com.trinitybytes.minka.features.exchanges.domain.Message
import com.trinitybytes.minka.features.exchanges.domain.SystemEvent
import com.trinitybytes.minka.features.items.domain.ListingStatus
import com.trinitybytes.minka.features.items.infrastructure.value
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import kotlin.time.Duration
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class Phase4IndependentTest {
    @Test fun offlineDoesNotSpendTheThreeTransientFailureAttempts() = runTest {
        val h = ExchangesHarness()
        var offline = true
        var posts = 0
        val route = MockRoute(HttpMethod.Post, "exchanges/{id}/closing") {
            posts++
            MockReply.error(HttpStatusCode.InternalServerError, "maintenance")
        }
        val engine = MockApi(setOf(route), Duration.ZERO, MockConnection { offline }).engine()
        minkaHttpClient(engine).use { client ->
            val repo = KtorExchangesRepository(client, h.sessions, h.cache)
            val queued = PendingCloseDto("saved-exchange", "MNK-TR-7KPW")
            h.cache.savePendingCloses("ana", listOf(queued))
            repeat(2) {
                assertEquals(0, repo.syncPendingCloses().single().attempts)
                assertEquals(listOf(queued), h.cache.pendingCloses("ana"))
            }
            assertEquals(0, posts)
            offline = false
            for (attempt in 1..3) {
                val pending = repo.syncPendingCloses().single()
                assertEquals(attempt, pending.attempts)
                assertEquals(attempt == 3, pending.failed)
            }
            assertEquals(true, repo.syncPendingCloses().single().failed)
            assertEquals(3, posts)
        }
    }

    @Test fun cancelDoesNotResurrectTheAutoDeclinedProposal() = runTest {
        val h = ExchangesHarness()
        val r = h.repository
        val requested = h.publishAs("lucia", "Lámpara")
        val book = h.publishAs("ana", "Libro")
        val radio = h.publishAs("carlos", "Radio")
        h.signInAs("ana")
        val winner = r.propose(requested.id, listOf(book.id), null).ok()
        h.signInAs("carlos")
        val loser = r.propose(requested.id, listOf(radio.id), null).ok()
        h.signInAs("lucia")
        r.accept(winner.id).ok()
        assertEquals(ExchangeStatus.CANCELLED, r.cancel(winner.id).ok().status)
        assertEquals(ExchangesError.InvalidState, r.accept(loser.id).failure())
        for (id in listOf(requested.id, book.id, radio.id)) {
            assertEquals(ListingStatus.ACTIVE, h.items.detail(id).value().value.status)
        }
        h.signInAs("carlos")
        val old = r.thread(loser.id).ok().value
        assertEquals(ExchangeStatus.REJECTED, old.exchange.status)
        assertEquals(SystemEvent.AUTO_DECLINED, (old.messages.last() as Message.System).event)
        assertNull(r.myPendingProposal(requested.id).ok())
        assertEquals(ExchangeStatus.PENDING, r.propose(requested.id, listOf(radio.id), null).ok().status)
    }

    @Test fun emptyChatDoesNotChangeVisibleMessagesOrProposalState() = runTest {
        val h = ExchangesHarness()
        val r = h.repository
        val target = h.publishAs("lucia", "Lámpara")
        val offer = h.publishAs("ana", "Libro")
        val id = r.propose(target.id, listOf(offer.id), null).ok().id
        val before = r.thread(id).ok().value
        val stored = h.storage.read("exchanges")
        assertEquals(ExchangesError.Invalid, r.sendMessage(id, " \t\n ").failure())
        assertEquals(stored, h.storage.read("exchanges"))
        val after = r.thread(id).ok().value
        assertEquals(before.messages, after.messages)
        assertEquals(before.exchange, after.exchange)
        assertEquals("¿Sigue disponible?", r.sendMessage(id, "¿Sigue disponible?").ok().text)
        assertEquals(ExchangeStatus.PENDING, r.thread(id).ok().value.exchange.status)
    }
}
