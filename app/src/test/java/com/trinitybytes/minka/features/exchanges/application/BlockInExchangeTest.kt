package com.trinitybytes.minka.features.exchanges.application

import com.trinitybytes.minka.features.exchanges.domain.ExchangeStatus
import com.trinitybytes.minka.features.exchanges.domain.ExchangesError
import com.trinitybytes.minka.features.exchanges.infrastructure.ExchangesHarness
import com.trinitybytes.minka.features.exchanges.infrastructure.failure
import com.trinitybytes.minka.features.exchanges.infrastructure.ok
import com.trinitybytes.minka.features.items.domain.ListingStatus
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 7.05: "Bloquear" ends the exchange ("este intercambio se cancelará") and blocks (D8), through the mock API. */
class BlockInExchangeTest {
    private val harness = ExchangesHarness(user = "user-ana")
    private val repository = harness.repository
    private val block = BlockInExchange(repository)

    private suspend fun exchange(id: String) = repository.thread(id).ok().value.exchange

    @Test fun `an accepted exchange is cancelled, its listings freed, and the person blocked`() = runTest {
        val before = exchange("ex-seed-coordinating")
        block(before).ok()
        val after = exchange("ex-seed-coordinating")
        assertEquals(ExchangeStatus.CANCELLED, after.status)
        assertTrue(after.blockedByViewer)
        assertTrue(after.isReadOnly)
        assertEquals(listOf(ListingStatus.ACTIVE), after.offered.map { it.status })
        assertEquals(ListingStatus.ACTIVE, after.requested.status)
        assertEquals(setOf(before.counterpart.id), repository.blockedPeople().ok())
    }

    @Test fun `a pending proposal is rejected by the owner and withdrawn by the proposer`() = runTest {
        block(exchange("ex-seed-new-lucia")).ok()
        assertEquals(ExchangeStatus.REJECTED, exchange("ex-seed-new-lucia").status)
        block(exchange("ex-seed-sent")).ok()
        assertEquals(ExchangeStatus.WITHDRAWN, exchange("ex-seed-sent").status)
        assertTrue(exchange("ex-seed-sent").blockedByViewer)
    }

    @Test fun `an ended exchange only blocks`() = runTest {
        block(exchange("ex-seed-rejected")).ok()
        val after = exchange("ex-seed-rejected")
        assertEquals(ExchangeStatus.REJECTED, after.status)
        assertTrue(after.blockedByViewer)
    }

    @Test fun `when the exchange cannot end, nobody is blocked`() = runTest {
        val before = exchange("ex-seed-coordinating")
        harness.offline = true
        assertEquals(ExchangesError.Offline, block(before).failure())
        harness.offline = false
        assertEquals(emptySet<String>(), repository.blockedPeople().ok())
        assertEquals(ExchangeStatus.COORDINATING, exchange("ex-seed-coordinating").status)
    }

    @Test fun `when ending is refused while blocking would work, nobody is blocked`() = runTest {
        val stale = exchange("ex-seed-coordinating")
        repository.cancel(stale.id).ok()
        // The thread still shows it coordinating; the server already ended it, so cancelling again is refused.
        block(stale).failure()
        assertEquals(emptySet<String>(), repository.blockedPeople().ok())
        assertTrue(!exchange("ex-seed-coordinating").blockedByViewer)
    }

    @Test fun `unblocking keeps the ended exchange ended (D8)`() = runTest {
        val before = exchange("ex-seed-coordinating")
        block(before).ok()
        UnblockPerson(repository)(before.counterpart.id).ok()
        val after = exchange("ex-seed-coordinating")
        assertEquals(ExchangeStatus.CANCELLED, after.status)
        assertEquals(false, after.blockedByViewer)
    }

    @Test fun `the thread knows the counterpart's district for Cerca de (6_09)`() = runTest {
        assertEquals("Miraflores", exchange("ex-seed-coordinating").counterpartDistrict)
    }
}

/** The draft kept per exchange while the app runs (implementation note). */
class ChatDraftsTest {
    @Test fun `each exchange keeps its own draft and an empty one is forgotten`() {
        val drafts = ChatDrafts()
        drafts["a"] = "Hola"
        drafts["b"] = "¿Sábado?"
        assertEquals("Hola", drafts["a"])
        assertEquals("¿Sábado?", drafts["b"])
        drafts["a"] = ""
        assertEquals("", drafts["a"])
        assertEquals("", drafts["c"])
    }
}
