package com.trinitybytes.minka.features.exchanges.infrastructure

import com.trinitybytes.minka.core.network.MinkaJson
import com.trinitybytes.minka.features.exchanges.domain.CloseResult
import com.trinitybytes.minka.features.exchanges.domain.CodeEntry
import com.trinitybytes.minka.features.exchanges.domain.ExchangeGroup
import com.trinitybytes.minka.features.exchanges.domain.ExchangeRole
import com.trinitybytes.minka.features.exchanges.domain.ExchangeStatus
import com.trinitybytes.minka.features.exchanges.domain.Message
import com.trinitybytes.minka.features.exchanges.domain.Rating
import com.trinitybytes.minka.features.exchanges.domain.needsActionCount
import com.trinitybytes.minka.features.items.domain.ListingStatus
import com.trinitybytes.minka.features.items.infrastructure.value
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SimulationAndSeedTest {
    private val harness = ExchangesHarness(user = "user-ana")
    private val repository = harness.repository

    private suspend fun exchange(id: String) = repository.thread(id).ok().value.exchange

    @Test
    fun `a simulated neighbor answers each of the viewer's steps on the next fetch`() = runTest {
        val proposed = repository.propose("seed-plates", listOf("seed-ana-bike"), null).ok()
        assertEquals(ExchangeStatus.PENDING, proposed.status)
        val accepted = exchange(proposed.id)
        assertEquals(ExchangeStatus.COORDINATING, accepted.status)
        assertEquals(ListingStatus.RESERVED, harness.items.detail("seed-plates").value().value.status)

        val point = repository.safePoints().ok().first().id
        val at = harness.clock.now.plus(1, ChronoUnit.DAYS)
        assertEquals(ExchangeStatus.COORDINATING, repository.proposeMeeting(proposed.id, point, at).ok().status)
        assertEquals(ExchangeStatus.MEETING_FIXED, exchange(proposed.id).status)

        repository.closingCode(proposed.id).ok()
        val scanned = exchange(proposed.id)
        assertEquals(ExchangeStatus.CLOSING, scanned.status)
        assertEquals(setOf(ExchangeRole.OWNER), scanned.confirmedBy)
        assertTrue(scanned.needsAction)
        val done = repository.confirmClose(proposed.id, null).ok() as CloseResult.Recorded
        assertEquals(ExchangeStatus.COMPLETED, done.exchange.status)
        assertEquals(ListingStatus.TRADED, harness.items.detail("seed-ana-bike").value().value.status)

        assertFalse(repository.rate(proposed.id, Rating(5)).ok().counterpartRated)
        assertTrue(exchange(proposed.id).counterpartRated)
        assertTrue(repository.reviewsOf("user-ana").ok().reviews.any { it.authorName == "Lucía Torres" })
    }

    @Test
    fun `a simulated neighbor confirms on the next fetch after the viewer confirms first`() = runTest {
        val id = "ex-seed-meeting-fixed"
        repository.thread(id).ok()
        val stored = MinkaJson.decodeFromString(ExchangesDb.serializer(), harness.storage.read("exchanges")!!)
        val code = stored.exchanges.first { it.id == id }.code
        val first = repository.confirmClose(id, CodeEntry.Typed(code)).ok() as CloseResult.Recorded
        assertEquals(ExchangeStatus.CLOSING, first.exchange.status)
        assertEquals(setOf(ExchangeRole.PROPOSER), first.exchange.confirmedBy)
        assertFalse(first.exchange.needsAction)
        assertEquals(ExchangeStatus.COMPLETED, exchange(id).status)
    }

    @Test
    fun `a simulated neighbor answers a message on the next fetch, once`() = runTest {
        val id = "ex-seed-coordinating"
        repository.sendMessage(id, "¿Mañana a las 5?").ok()
        repository.thread(id).ok()
        val messages = repository.thread(id).ok().value.messages.filterIsInstance<Message.Text>()
        assertEquals(MockExchangesServer.SIMULATED_REPLY, messages.last().text)
        assertEquals(ExchangeRole.OWNER, messages.last().author)
        assertEquals(1, messages.count { it.text == MockExchangesServer.SIMULATED_REPLY })
    }

    @Test
    fun `exchanges between real accounts never react by themselves`() = runTest {
        val other = ExchangesHarness(user = "ana")
        val requested = other.publishAs("lucia", "Lámpara")
        val offered = other.publishAs("ana", "Libro")
        val proposed = other.repository.propose(requested.id, listOf(offered.id), null).ok()
        repeat(3) { assertEquals(ExchangeStatus.PENDING, other.repository.thread(proposed.id).ok().value.exchange.status) }
    }

    @Test
    fun `the demo account starts with an exchange in every status`() = runTest {
        val list = repository.exchanges().ok().value
        assertEquals(ExchangeStatus.entries.toSet(), list.map { it.status }.toSet())
        assertEquals(ExchangeGroup.entries.toSet(), list.map { it.group }.toSet())
        // Two "Nueva" proposals, one meeting to answer, one close to confirm, one exchange to rate.
        assertEquals(5, list.needsActionCount())
        assertTrue(list.any { it.status == ExchangeStatus.PENDING && it.viewerRole == ExchangeRole.PROPOSER })
        assertTrue(list.any { it.status == ExchangeStatus.PENDING && it.viewerRole == ExchangeRole.OWNER })
    }

    @Test
    fun `seeded listings agree with the seeded exchanges`() = runTest {
        repository.exchanges().ok().value.forEach { exchange ->
            val expected = when {
                exchange.status.isCoordinating -> ListingStatus.RESERVED
                exchange.status == ExchangeStatus.COMPLETED -> ListingStatus.TRADED
                else -> null
            }
            if (expected != null) {
                (exchange.offered + exchange.requested).forEach { assertEquals(exchange.id, expected, it.status) }
            }
        }
    }

    @Test
    fun `accepting a seeded proposal declines the other one for the same bike (D4)`() = runTest {
        repository.accept("ex-seed-new-lucia").ok()
        assertEquals(ExchangeStatus.REJECTED, exchange("ex-seed-new-carlos").status)
        assertEquals(ListingStatus.RESERVED, harness.items.detail("seed-ana-bike").value().value.status)
    }

    @Test
    fun `seeded owners carry their reputation, hiding the average under three reviews (D9)`() = runTest {
        val nearby = harness.items.feed().value().value.nearby
        val lucia = nearby.first { it.owner.id == "seed-lucia" }.owner.reputation
        assertEquals(5, lucia.reviewCount)
        assertEquals(4.8, lucia.average!!, 0.001)
        assertEquals(23, lucia.exchangeCount)
        val rosa = nearby.first { it.owner.id == "seed-rosa" }.owner.reputation
        assertEquals(2, rosa.reviewCount)
        assertEquals(null, rosa.average)
    }
}
