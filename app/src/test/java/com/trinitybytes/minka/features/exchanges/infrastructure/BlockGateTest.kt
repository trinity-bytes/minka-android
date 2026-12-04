package com.trinitybytes.minka.features.exchanges.infrastructure

import com.trinitybytes.minka.features.exchanges.domain.CodeEntry
import com.trinitybytes.minka.features.exchanges.domain.Exchange
import com.trinitybytes.minka.features.exchanges.domain.ExchangeStatus
import com.trinitybytes.minka.features.exchanges.domain.ExchangesError
import com.trinitybytes.minka.features.exchanges.domain.Rating
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** D8 (L3): once either side blocks, the mock refuses every change to the exchange except cancelling it. */
class BlockGateTest {
    private val harness = ExchangesHarness()
    private val repository = harness.repository

    /** Ana proposed Lucía's lámpara; Lucía owns it and has not answered. */
    private suspend fun pending(): Exchange {
        val requested = harness.publishAs("lucia", "Lámpara")
        val offered = harness.publishAs("ana", "Libro")
        harness.signInAs("ana")
        return repository.propose(requested.id, listOf(offered.id), null).ok()
    }

    private suspend fun accepted(): Exchange {
        val exchange = pending()
        harness.signInAs("lucia")
        repository.accept(exchange.id).ok()
        harness.signInAs("ana")
        return exchange
    }

    private suspend fun meetingFixed(): Exchange {
        val exchange = accepted()
        val point = repository.safePoints().ok().first()
        val meeting = repository.proposeMeeting(exchange.id, point.id, harness.clock.now.plus(1, ChronoUnit.DAYS)).ok()
        harness.signInAs("lucia")
        repository.acceptMeeting(exchange.id, meeting.meeting!!.id).ok()
        harness.signInAs("ana")
        return exchange
    }

    private suspend fun blockedBy(user: String, person: String) {
        harness.signInAs(user)
        repository.block(person).ok()
    }

    @Test
    fun `the owner cannot reject a proposal once the proposer blocked them`() = runTest {
        val exchange = pending()
        blockedBy("ana", "lucia")
        harness.signInAs("lucia")
        assertEquals(ExchangesError.Blocked, repository.reject(exchange.id).failure())
        assertEquals(ExchangeStatus.PENDING, repository.thread(exchange.id).ok().value.exchange.status)
    }

    @Test
    fun `the proposer cannot withdraw once the owner blocked them`() = runTest {
        val exchange = pending()
        blockedBy("lucia", "ana")
        harness.signInAs("ana")
        assertEquals(ExchangesError.Blocked, repository.withdraw(exchange.id).failure())
        assertEquals(ExchangeStatus.PENDING, repository.thread(exchange.id).ok().value.exchange.status)
    }

    @Test
    fun `nobody accepts a proposal across a block`() = runTest {
        val exchange = pending()
        blockedBy("ana", "lucia")
        harness.signInAs("lucia")
        assertEquals(ExchangesError.Blocked, repository.accept(exchange.id).failure())
    }

    @Test
    fun `meeting answers are refused across a block`() = runTest {
        val exchange = accepted()
        val point = repository.safePoints().ok().first()
        val meeting = repository.proposeMeeting(exchange.id, point.id, harness.clock.now.plus(1, ChronoUnit.DAYS)).ok()
        blockedBy("lucia", "ana")
        assertEquals(ExchangesError.Blocked, repository.acceptMeeting(exchange.id, meeting.meeting!!.id).failure())
        harness.signInAs("ana")
        assertEquals(ExchangesError.Blocked, repository.withdrawMeeting(exchange.id, meeting.meeting!!.id).failure())
    }

    @Test
    fun `closing and rating are refused across a block`() = runTest {
        val exchange = meetingFixed()
        harness.signInAs("lucia")
        val payload = repository.closingCode(exchange.id).ok().payload
        harness.signInAs("ana")
        repository.confirmClose(exchange.id, CodeEntry.Scanned(payload)).ok()
        harness.signInAs("lucia")
        repository.confirmClose(exchange.id, null).ok()
        blockedBy("ana", "lucia")
        harness.signInAs("lucia")
        assertEquals(ExchangesError.Blocked, repository.rate(exchange.id, Rating(5)).failure())
    }

    @Test
    fun `closing is refused across a block before the first confirmation`() = runTest {
        val exchange = meetingFixed()
        blockedBy("lucia", "ana")
        harness.signInAs("ana")
        assertEquals(ExchangesError.Blocked, repository.closingCode(exchange.id).failure())
        assertEquals(ExchangesError.Blocked, repository.confirmClose(exchange.id, null).failure())
    }

    @Test
    fun `cancelling stays allowed to both sides across a block`() = runTest {
        val exchange = meetingFixed()
        blockedBy("lucia", "ana")
        harness.signInAs("ana")
        assertEquals(ExchangeStatus.CANCELLED, repository.cancel(exchange.id).ok().status)
        val other = meetingFixed2()
        blockedBy("ana", "lucia")
        assertEquals(ExchangeStatus.CANCELLED, repository.cancel(other.id).ok().status)
    }

    /** A second coordinating exchange, in a world where the first block still stands. */
    private suspend fun meetingFixed2(): Exchange {
        harness.signInAs("lucia")
        repository.unblock("ana").ok()
        return meetingFixed()
    }
}
