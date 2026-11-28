package com.trinitybytes.minka.features.exchanges.domain

import com.trinitybytes.minka.core.domain.Outcome
import com.trinitybytes.minka.features.items.domain.Loaded
import java.time.Instant

sealed interface ExchangesError {
    data object Offline : ExchangesError

    data object Unauthorized : ExchangesError

    /** Unknown exchange, or the viewer does not take part in it. */
    data object NotFound : ExchangesError

    /** The request breaks a rule: no offered listing, own listing, bad rating, meeting in the past… */
    data object Invalid : ExchangesError

    /** The viewer already has a pending proposal on this listing (finding 25): open [exchangeId] instead. */
    data class AlreadyProposed(val exchangeId: String) : ExchangesError

    /** A listing is no longer available (reserved, paused, traded or deleted). */
    data object ListingUnavailable : ExchangesError

    /** The exchange is not in a status that allows this action. */
    data object InvalidState : ExchangesError

    /** "Este código no coincide" (finding 31), or a scan of another exchange's code. */
    data object WrongCode : ExchangesError

    /** One of the two blocked the other: the thread is read-only (D8). */
    data object Blocked : ExchangesError

    /** Already rated this exchange. */
    data object AlreadyRated : ExchangesError

    data object Unexpected : ExchangesError
}

typealias ExchangesOutcome<T> = Outcome<T, ExchangesError>

/** A close confirmed offline and waiting on this device (6.15). */
data class PendingClose(
    val exchangeId: String,
    val code: String,
    val attempts: Int = 0,
    val failed: Boolean = false,
)

/** Port to the exchanges service. Every call acts as the signed-in user; reads poll, nothing is pushed (D7, D10). */
interface ExchangesRepository {
    /** Every exchange of the viewer, most recently changed first; from the cache when offline. */
    suspend fun exchanges(): ExchangesOutcome<Loaded<List<Exchange>>>

    /** One thread; from the cache when offline. Opening it marks it read for "Leído". */
    suspend fun thread(id: String): ExchangesOutcome<Loaded<ExchangeThread>>

    /** The viewer's pending proposal on [listingId] ("Ver tu propuesta", finding 25), or null. */
    suspend fun myPendingProposal(listingId: String): ExchangesOutcome<Exchange?>

    suspend fun propose(listingId: String, offeredIds: List<String>, message: String?): ExchangesOutcome<Exchange>

    suspend fun accept(id: String): ExchangesOutcome<Exchange>

    suspend fun reject(id: String): ExchangesOutcome<Exchange>

    suspend fun withdraw(id: String): ExchangesOutcome<Exchange>

    suspend fun cancel(id: String): ExchangesOutcome<Exchange>

    suspend fun sendMessage(id: String, text: String): ExchangesOutcome<Message.Text>

    suspend fun safePoints(): ExchangesOutcome<List<SafePoint>>

    suspend fun proposeMeeting(id: String, pointId: String, at: Instant): ExchangesOutcome<Exchange>

    suspend fun acceptMeeting(id: String, meetingId: String): ExchangesOutcome<Exchange>

    suspend fun withdrawMeeting(id: String, meetingId: String): ExchangesOutcome<Exchange>

    /** The code to show (6.12); only once a meeting is fixed. */
    suspend fun closingCode(id: String): ExchangesOutcome<ClosingCode>

    /**
     * Confirms the close with the other person's code. Offline, a scanned code whose signature this device can
     * verify is kept and sent later ([CloseResult.PendingSync], D3); a typed or unverifiable one needs a
     * connection ([ExchangesError.Offline]) and a bad signature is [ExchangesError.WrongCode].
     */
    suspend fun confirmClose(id: String, entry: CodeEntry?): ExchangesOutcome<CloseResult>

    /** Closes confirmed offline that still wait on this device. */
    suspend fun pendingCloses(): List<PendingClose>

    /** Sends the closes confirmed offline; returns what still waits or failed. */
    suspend fun syncPendingCloses(): List<PendingClose>

    suspend fun rate(id: String, rating: Rating): ExchangesOutcome<Exchange>

    suspend fun reviewsOf(personId: String): ExchangesOutcome<Reviews>

    suspend fun block(personId: String): ExchangesOutcome<Unit>

    suspend fun unblock(personId: String): ExchangesOutcome<Unit>

    suspend fun blockedPeople(): ExchangesOutcome<Set<String>>
}
