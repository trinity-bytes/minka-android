package com.trinitybytes.minka.features.exchanges.infrastructure

import com.trinitybytes.minka.core.network.MockCall
import com.trinitybytes.minka.features.exchanges.domain.CloseResult
import com.trinitybytes.minka.features.exchanges.domain.CodeEntry
import com.trinitybytes.minka.features.exchanges.domain.Exchange
import com.trinitybytes.minka.features.exchanges.domain.ExchangeStatus
import com.trinitybytes.minka.features.exchanges.domain.ExchangesError
import com.trinitybytes.minka.features.exchanges.domain.Message
import com.trinitybytes.minka.features.exchanges.domain.PROPOSAL_LIFETIME
import com.trinitybytes.minka.features.exchanges.domain.Rating
import com.trinitybytes.minka.features.exchanges.domain.SystemEvent
import com.trinitybytes.minka.features.items.domain.ItemsError
import com.trinitybytes.minka.features.items.domain.Listing
import com.trinitybytes.minka.features.items.domain.ListingStatus
import com.trinitybytes.minka.core.domain.Outcome
import com.trinitybytes.minka.features.items.infrastructure.value
import io.ktor.http.HttpMethod
import java.time.Duration
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The exchange rules of S2/S3 through the real mock routes, between real (non-simulated) accounts. */
class ExchangeRulesTest {
    private val harness = ExchangesHarness()
    private val repository = harness.repository

    private suspend fun status(id: String): ListingStatus = harness.items.detail(id).value().value.status

    private suspend fun events(id: String) = repository.thread(id).ok().value.messages
        .filterIsInstance<Message.System>().map { it.event }

    /** Lucía owns the requested listing; [proposer] offers a listing of their own. */
    private suspend fun proposal(proposer: String, requested: Listing): Pair<Exchange, Listing> {
        val offered = harness.publishAs(proposer, "Libro de $proposer")
        harness.signInAs(proposer)
        return repository.propose(requested.id, listOf(offered.id), "Hola").ok() to offered
    }

    /** An accepted exchange between Lucía (owner) and Ana (proposer); signed in as Ana afterwards. */
    private suspend fun accepted(): Triple<Exchange, Listing, Listing> {
        val requested = harness.publishAs("lucia", "Lámpara")
        val (exchange, offered) = proposal("ana", requested)
        harness.signInAs("lucia")
        repository.accept(exchange.id).ok()
        harness.signInAs("ana")
        return Triple(exchange, requested, offered)
    }

    /** [accepted] plus a meeting Ana proposed and Lucía accepted. */
    private suspend fun meetingFixed(): Triple<Exchange, Listing, Listing> {
        val (exchange, requested, offered) = accepted()
        val point = repository.safePoints().ok().first()
        val proposed = repository.proposeMeeting(exchange.id, point.id, harness.clock.now.plus(1, ChronoUnit.DAYS))
            .ok()
        harness.signInAs("lucia")
        repository.acceptMeeting(exchange.id, proposed.meeting!!.id).ok()
        harness.signInAs("ana")
        return Triple(exchange, requested, offered)
    }

    private suspend fun codeOf(id: String, user: String): String {
        val previous = harness.sessions.session.value!!.user.id
        harness.signInAs(user)
        val code = repository.closingCode(id).ok()
        harness.signInAs(previous)
        return code.payload
    }

    @Test
    fun `accepting declines the other pending proposals with a notice and reserves every listing (D4)`() = runTest {
        val requested = harness.publishAs("lucia", "Lámpara")
        val (chosen, offered) = proposal("ana", requested)
        val (other, otherOffered) = proposal("carlos", requested)
        harness.signInAs("lucia")
        val result = repository.accept(chosen.id).ok()
        assertEquals(ExchangeStatus.COORDINATING, result.status)
        assertEquals(ListingStatus.RESERVED, result.requested.status)
        assertEquals(ListingStatus.RESERVED, result.offered.single().status)
        assertEquals(ListingStatus.RESERVED, status(requested.id))
        assertEquals(ListingStatus.RESERVED, status(offered.id))
        assertEquals(ListingStatus.ACTIVE, status(otherOffered.id))
        harness.signInAs("carlos")
        val declined = repository.thread(other.id).ok().value
        assertEquals(ExchangeStatus.REJECTED, declined.exchange.status)
        assertEquals(SystemEvent.AUTO_DECLINED, (declined.messages.last() as Message.System).event)
        assertTrue(declined.exchange.isReadOnly)
    }

    @Test
    fun `a reserved listing leaves the feed and cannot be proposed for or paused`() = runTest {
        val (_, requested, offered) = accepted()
        harness.signInAs("carlos")
        assertTrue(harness.items.feed().value().value.nearby.none { it.id == requested.id })
        val mine = harness.publishAs("carlos", "Radio")
        assertEquals(
            ExchangesError.ListingUnavailable,
            repository.propose(requested.id, listOf(mine.id), null).failure(),
        )
        harness.signInAs("ana")
        assertEquals(Outcome.Failure(ItemsError.Invalid), harness.items.setStatus(offered.id, ListingStatus.PAUSED))
        assertEquals(listOf(offered.id), harness.items.myListings(ListingStatus.RESERVED).value().value.map { it.id })
    }

    @Test
    fun `a pending proposal expires after seven days as Vencida (D5)`() = runTest {
        val requested = harness.publishAs("lucia", "Lámpara")
        val (exchange, offered) = proposal("ana", requested)
        harness.clock.advance(PROPOSAL_LIFETIME.minusMillis(1))
        assertEquals(ExchangeStatus.PENDING, repository.thread(exchange.id).ok().value.exchange.status)
        harness.clock.advance(Duration.ofMillis(1))
        val expired = repository.thread(exchange.id).ok().value.exchange
        assertEquals(ExchangeStatus.EXPIRED, expired.status)
        assertEquals(SystemEvent.EXPIRED, events(exchange.id).last())
        assertEquals(ListingStatus.ACTIVE, status(offered.id))
        harness.signInAs("lucia")
        assertEquals(ExchangesError.InvalidState, repository.accept(exchange.id).failure())
    }

    @Test
    fun `cancelling an accepted exchange frees both listings`() = runTest {
        val (exchange, requested, offered) = accepted()
        val cancelled = repository.cancel(exchange.id).ok()
        assertEquals(ExchangeStatus.CANCELLED, cancelled.status)
        assertEquals(ListingStatus.ACTIVE, status(requested.id))
        assertEquals(ListingStatus.ACTIVE, status(offered.id))
        assertEquals(SystemEvent.CANCELLED, events(exchange.id).last())
        assertEquals(ExchangesError.InvalidState, repository.cancel(exchange.id).failure())
    }

    @Test
    fun `the second confirmation completes the exchange and both listings read TRADED (4_05)`() = runTest {
        val (exchange, requested, offered) = meetingFixed()
        val first = repository.confirmClose(exchange.id, CodeEntry.Scanned(codeOf(exchange.id, "lucia"))).ok()
        assertEquals(ExchangeStatus.CLOSING, (first as CloseResult.Recorded).exchange.status)
        assertEquals(ListingStatus.RESERVED, status(requested.id))
        harness.signInAs("lucia")
        val second = repository.confirmClose(exchange.id, null).ok() as CloseResult.Recorded
        assertEquals(ExchangeStatus.COMPLETED, second.exchange.status)
        assertEquals(ListingStatus.TRADED, status(requested.id))
        assertEquals(ListingStatus.TRADED, status(offered.id))
        assertEquals(SystemEvent.COMPLETED, events(exchange.id).last())
        assertTrue(second.exchange.needsAction)
        harness.items.delete(requested.id)
        assertEquals(Outcome.Failure(ItemsError.NotFound), harness.items.detail(requested.id))
    }

    @Test
    fun `the first confirmation needs the right code`() = runTest {
        val (exchange, _, _) = meetingFixed()
        val real = codeOf(exchange.id, "lucia").split("|")[2]
        val wrong = if (real == "MNK-TR-AAAA") "MNK-TR-CCCC" else "MNK-TR-AAAA"
        assertEquals(ExchangesError.WrongCode, repository.confirmClose(exchange.id, null).failure())
        assertEquals(ExchangesError.WrongCode, repository.confirmClose(exchange.id, CodeEntry.Typed(wrong)).failure())
        assertEquals(ExchangesError.WrongCode, repository.confirmClose(exchange.id, CodeEntry.Typed("hola")).failure())
        assertEquals(ExchangeStatus.MEETING_FIXED, repository.thread(exchange.id).ok().value.exchange.status)
        val typed = real.removePrefix("MNK-TR-").lowercase()
        val closing = repository.confirmClose(exchange.id, CodeEntry.Typed(typed)).ok() as CloseResult.Recorded
        assertEquals(ExchangeStatus.CLOSING, closing.exchange.status)
    }

    @Test
    fun `the closing code is only available once a meeting is fixed`() = runTest {
        val (exchange, _, _) = accepted()
        assertEquals(ExchangesError.InvalidState, repository.closingCode(exchange.id).failure())
    }

    @Test
    fun `offline, a scanned code with a valid signature waits and is sent later (D3)`() = runTest {
        val (exchange, _, _) = meetingFixed()
        repository.thread(exchange.id).ok()
        repository.exchanges().ok()
        val payload = codeOf(exchange.id, "lucia")
        harness.offline = true
        assertEquals(CloseResult.PendingSync, repository.confirmClose(exchange.id, CodeEntry.Scanned(payload)).ok())
        val cached = repository.exchanges().ok()
        assertTrue(cached.fromCache)
        assertEquals(
            com.trinitybytes.minka.features.exchanges.domain.LocalCloseState.PENDING_SYNC,
            cached.value.single { it.id == exchange.id }.localClose,
        )
        assertEquals(1, repository.syncPendingCloses().size)
        harness.offline = false
        assertTrue(repository.syncPendingCloses().isEmpty())
        val synced = repository.thread(exchange.id).ok().value.exchange
        assertEquals(ExchangeStatus.CLOSING, synced.status)
        assertNull(synced.localClose)
    }

    @Test
    fun `offline, a tampered scan is refused and a typed code needs a connection (D3)`() = runTest {
        val (exchange, _, _) = meetingFixed()
        repository.thread(exchange.id).ok()
        val payload = codeOf(exchange.id, "lucia")
        val tampered = payload.dropLast(2) + if (payload.endsWith("AA")) "BB" else "AA"
        val typed = payload.split("|")[2]
        harness.offline = true
        assertEquals(ExchangesError.WrongCode, repository.confirmClose(exchange.id, CodeEntry.Scanned(tampered)).failure())
        assertEquals(ExchangesError.Offline, repository.confirmClose(exchange.id, CodeEntry.Typed(typed)).failure())
        assertTrue(repository.pendingCloses().isEmpty())
        harness.offline = false
        assertEquals(ExchangeStatus.MEETING_FIXED, repository.thread(exchange.id).ok().value.exchange.status)
    }

    @Test
    fun `offline without a cached key nothing can be verified`() = runTest {
        val (exchange, _, _) = meetingFixed()
        val payload = codeOf(exchange.id, "lucia")
        harness.offline = true
        assertEquals(ExchangesError.Offline, repository.confirmClose(exchange.id, CodeEntry.Scanned(payload)).failure())
    }

    @Test
    fun `a scan of another exchange's code is refused`() = runTest {
        val (exchange, _, _) = meetingFixed()
        val payload = codeOf(exchange.id, "lucia").replace(exchange.id, "ex-other")
        assertEquals(ExchangesError.WrongCode, repository.confirmClose(exchange.id, CodeEntry.Scanned(payload)).failure())
    }

    @Test
    fun `a review stays hidden until both rated or seven days pass (D9)`() = runTest {
        val (exchange, _, _) = meetingFixed()
        repository.confirmClose(exchange.id, CodeEntry.Scanned(codeOf(exchange.id, "lucia"))).ok()
        harness.signInAs("lucia")
        repository.confirmClose(exchange.id, null).ok()
        val rated = repository.rate(exchange.id, Rating(4, "Puntual")).ok()
        assertTrue(rated.viewerRated)
        assertFalse(rated.needsAction)
        assertEquals(ExchangesError.AlreadyRated, repository.rate(exchange.id, Rating(5)).failure())
        assertTrue(repository.reviewsOf("ana").ok().reviews.isEmpty())
        harness.signInAs("ana")
        assertEquals(ExchangesError.Invalid, repository.rate(exchange.id, Rating(0)).failure())
        repository.rate(exchange.id, Rating(5)).ok()
        val anaReviews = repository.reviewsOf("ana").ok()
        assertEquals(listOf(4), anaReviews.reviews.map { it.stars })
        assertEquals(1, anaReviews.reputation.reviewCount)
        assertNull(anaReviews.reputation.average)
        assertEquals(1, anaReviews.reputation.exchangeCount)
    }

    @Test
    fun `a single review shows by itself seven days after completion (D9)`() = runTest {
        val (exchange, _, _) = meetingFixed()
        repository.confirmClose(exchange.id, CodeEntry.Scanned(codeOf(exchange.id, "lucia"))).ok()
        harness.signInAs("lucia")
        repository.confirmClose(exchange.id, null).ok()
        repository.rate(exchange.id, Rating(3)).ok()
        harness.clock.advance(Duration.ofDays(7).minusMillis(1))
        assertTrue(repository.reviewsOf("ana").ok().reviews.isEmpty())
        harness.clock.advance(Duration.ofMillis(1))
        assertEquals(listOf(3), repository.reviewsOf("ana").ok().reviews.map { it.stars })
    }

    @Test
    fun `a block makes the thread read-only and refuses messages, but still allows cancelling (D8)`() = runTest {
        val (exchange, requested, _) = accepted()
        harness.signInAs("lucia")
        repository.block("ana").ok()
        assertEquals(setOf("ana"), repository.blockedPeople().ok())
        harness.signInAs("ana")
        val thread = repository.thread(exchange.id).ok().value.exchange
        assertTrue(thread.blockedByCounterpart)
        assertTrue(thread.isReadOnly)
        assertFalse(thread.needsAction)
        assertEquals(ExchangesError.Blocked, repository.sendMessage(exchange.id, "¿Hola?").failure())
        val point = repository.safePoints().ok().first().id
        assertEquals(
            ExchangesError.Blocked,
            repository.proposeMeeting(exchange.id, point, harness.clock.now.plusSeconds(3_600)).failure(),
        )
        harness.signInAs("lucia")
        repository.unblock("ana").ok()
        harness.signInAs("ana")
        repository.sendMessage(exchange.id, "¿Hola?").ok()
        assertEquals(ExchangeStatus.CANCELLED, repository.cancel(exchange.id).ok().status)
        assertEquals(ListingStatus.ACTIVE, status(requested.id))
    }

    @Test
    fun `nobody else can read or act on an exchange`() = runTest {
        val requested = harness.publishAs("lucia", "Lámpara")
        val (exchange, _) = proposal("ana", requested)
        harness.signInAs("carlos")
        assertEquals(ExchangesError.NotFound, repository.thread(exchange.id).failure())
        assertEquals(ExchangesError.NotFound, repository.accept(exchange.id).failure())
        assertEquals(ExchangesError.NotFound, repository.sendMessage(exchange.id, "Hola").failure())
        assertTrue(repository.exchanges().ok().value.none { it.id == exchange.id })
        val route = harness.server.routes().first { it.method == HttpMethod.Get && it.match(listOf("exchanges")) != null }
        assertEquals(401, route.handler(MockCall(emptyMap(), "", null)).status.value)
    }

    @Test
    fun `only the owner accepts or rejects and only the proposer withdraws`() = runTest {
        val requested = harness.publishAs("lucia", "Lámpara")
        val (exchange, _) = proposal("ana", requested)
        assertEquals(ExchangesError.InvalidState, repository.accept(exchange.id).failure())
        assertEquals(ExchangesError.InvalidState, repository.reject(exchange.id).failure())
        harness.signInAs("lucia")
        assertEquals(ExchangesError.InvalidState, repository.withdraw(exchange.id).failure())
        assertEquals(ExchangeStatus.REJECTED, repository.reject(exchange.id).ok().status)
    }

    @Test
    fun `one pending proposal per proposer and listing (finding 25)`() = runTest {
        val requested = harness.publishAs("lucia", "Lámpara")
        val (first, offered) = proposal("ana", requested)
        assertEquals(first.id, repository.myPendingProposal(requested.id).ok()?.id)
        assertEquals(
            ExchangesError.AlreadyProposed(first.id),
            repository.propose(requested.id, listOf(offered.id), null).failure(),
        )
        repository.withdraw(first.id).ok()
        assertNull(repository.myPendingProposal(requested.id).ok())
        val again = repository.propose(requested.id, listOf(offered.id), null).ok()
        assertEquals(ExchangeStatus.PENDING, again.status)
    }

    @Test
    fun `a proposal needs own active listings for someone else's listing`() = runTest {
        val requested = harness.publishAs("lucia", "Lámpara")
        val foreign = harness.publishAs("carlos", "Radio")
        val own = harness.publishAs("ana", "Libro")
        assertEquals(ExchangesError.Invalid, repository.propose(requested.id, emptyList(), null).failure())
        assertEquals(ExchangesError.Invalid, repository.propose(requested.id, listOf(foreign.id), null).failure())
        assertEquals(ExchangesError.Invalid, repository.propose(own.id, listOf(own.id), null).failure())
        assertEquals(ExchangesError.NotFound, repository.propose("missing", listOf(own.id), null).failure())
    }

    @Test
    fun `messages are allowed while pending and refused once it ended (D6)`() = runTest {
        val requested = harness.publishAs("lucia", "Lámpara")
        val (exchange, _) = proposal("ana", requested)
        harness.signInAs("lucia")
        val sent = repository.sendMessage(exchange.id, "  ¿Sigue disponible?  ").ok()
        assertEquals("¿Sigue disponible?", sent.text)
        assertEquals(ExchangesError.Invalid, repository.sendMessage(exchange.id, "   ").failure())
        harness.signInAs("ana")
        val thread = repository.thread(exchange.id).ok().value
        assertEquals("¿Sigue disponible?", (thread.messages.last() as Message.Text).text)
        assertEquals(sent.id, thread.exchange.lastMessage?.id)
        repository.withdraw(exchange.id).ok()
        assertEquals(ExchangesError.InvalidState, repository.sendMessage(exchange.id, "Hola").failure())
    }

    @Test
    fun `only the recipient accepts a meeting and only its author withdraws it`() = runTest {
        val (exchange, _, _) = accepted()
        val point = repository.safePoints().ok().first().id
        val at = harness.clock.now.plus(2, ChronoUnit.DAYS)
        assertEquals(ExchangesError.Invalid, repository.proposeMeeting(exchange.id, point, harness.clock.now).failure())
        assertEquals(ExchangesError.Invalid, repository.proposeMeeting(exchange.id, "nowhere", at).failure())
        val meeting = repository.proposeMeeting(exchange.id, point, at).ok().meeting!!
        assertEquals(ExchangesError.InvalidState, repository.acceptMeeting(exchange.id, meeting.id).failure())
        harness.signInAs("lucia")
        assertTrue(repository.thread(exchange.id).ok().value.exchange.needsAction)
        assertEquals(ExchangesError.InvalidState, repository.withdrawMeeting(exchange.id, meeting.id).failure())
        val fixed = repository.acceptMeeting(exchange.id, meeting.id).ok()
        assertEquals(ExchangeStatus.MEETING_FIXED, fixed.status)
        assertEquals(at.toEpochMilli(), fixed.meeting!!.at.toEpochMilli())
    }

    @Test
    fun `opening a thread marks it read for the other person`() = runTest {
        val requested = harness.publishAs("lucia", "Lámpara")
        val (exchange, _) = proposal("ana", requested)
        assertNull(repository.thread(exchange.id).ok().value.counterpartReadAt)
        harness.signInAs("lucia")
        repository.thread(exchange.id).ok()
        harness.signInAs("ana")
        assertEquals(
            harness.clock.now.toEpochMilli(),
            repository.thread(exchange.id).ok().value.counterpartReadAt?.toEpochMilli(),
        )
    }
}
