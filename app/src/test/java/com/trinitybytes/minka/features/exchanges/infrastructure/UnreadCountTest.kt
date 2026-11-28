package com.trinitybytes.minka.features.exchanges.infrastructure

import com.trinitybytes.minka.features.items.infrastructure.value
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** The unread count of a 6.04 row: the counterpart's messages since the viewer last opened the thread. */
class UnreadCountTest {
    private val harness = ExchangesHarness()
    private val repository = harness.repository

    private suspend fun unread(id: String) = repository.exchanges().ok().value.single { it.id == id }.unreadCount

    @Test fun `counts the counterpart's messages until the viewer opens the thread`() = runTest {
        val requested = harness.publishAs("lucia", "Lámpara")
        val offered = harness.publishAs("ana", "Libro")
        harness.signInAs("ana")
        val exchange = repository.propose(requested.id, listOf(offered.id), "Hola").ok()
        assertEquals(0, unread(exchange.id))

        harness.signInAs("lucia")
        assertEquals(1, unread(exchange.id))
        repository.thread(exchange.id).ok()
        assertEquals(0, unread(exchange.id))
        harness.clock.advance(java.time.Duration.ofMinutes(1))
        repository.sendMessage(exchange.id, "¿Sigue disponible?").ok()
        repository.sendMessage(exchange.id, "Puedo hoy").ok()

        harness.signInAs("ana")
        assertEquals(2, unread(exchange.id))
        repository.thread(exchange.id).ok()
        assertEquals(0, unread(exchange.id))
    }
}
