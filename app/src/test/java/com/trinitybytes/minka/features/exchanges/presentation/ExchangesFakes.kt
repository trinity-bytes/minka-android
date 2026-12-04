package com.trinitybytes.minka.features.exchanges.presentation

import com.trinitybytes.minka.core.domain.Loaded
import com.trinitybytes.minka.core.domain.Outcome
import com.trinitybytes.minka.features.exchanges.domain.CloseResult
import com.trinitybytes.minka.features.exchanges.domain.ClosingCode
import com.trinitybytes.minka.features.exchanges.domain.CodeEntry
import com.trinitybytes.minka.features.exchanges.domain.Exchange
import com.trinitybytes.minka.features.exchanges.domain.ExchangeListing
import com.trinitybytes.minka.features.exchanges.domain.ExchangeRole
import com.trinitybytes.minka.features.exchanges.domain.ExchangeStatus
import com.trinitybytes.minka.features.exchanges.domain.ExchangeThread
import com.trinitybytes.minka.features.exchanges.domain.ExchangesError
import com.trinitybytes.minka.features.exchanges.domain.ExchangesOutcome
import com.trinitybytes.minka.features.exchanges.domain.ExchangesRepository
import com.trinitybytes.minka.features.exchanges.domain.Meeting
import com.trinitybytes.minka.features.exchanges.domain.MeetingState
import com.trinitybytes.minka.features.exchanges.domain.Message
import com.trinitybytes.minka.features.exchanges.domain.Party
import com.trinitybytes.minka.features.exchanges.domain.PendingClose
import com.trinitybytes.minka.features.exchanges.domain.Rating
import com.trinitybytes.minka.features.exchanges.domain.Reviews
import com.trinitybytes.minka.features.exchanges.domain.SafePoint
import com.trinitybytes.minka.features.items.domain.ListingStatus
import java.time.Instant
import kotlinx.coroutines.CompletableDeferred

val ANA_PARTY = Party("ana", "Ana Q.")
val LUCIA_PARTY = Party("lucia", "Lucía M.")

/** An exchange seen by Ana; by default Lucía proposes her mesa for Ana's bicicleta. */
fun exchange(
    id: String,
    status: ExchangeStatus = ExchangeStatus.PENDING,
    viewerRole: ExchangeRole = ExchangeRole.OWNER,
    requestedId: String = "bike",
    updatedAt: Instant = Instant.parse("2026-11-20T10:00:00Z"),
    viewerRated: Boolean = false,
    counterpart: Party = LUCIA_PARTY,
) = Exchange(
    id = id,
    requested = ExchangeListing(requestedId, "Bicicleta", "cover-$requestedId", ListingStatus.ACTIVE),
    offered = listOf(ExchangeListing("table-$id", "Mesa", "cover-table", ListingStatus.ACTIVE)),
    owner = if (viewerRole == ExchangeRole.OWNER) ANA_PARTY else counterpart,
    proposer = if (viewerRole == ExchangeRole.OWNER) counterpart else ANA_PARTY,
    viewerRole = viewerRole,
    status = status,
    createdAt = updatedAt,
    updatedAt = updatedAt,
    viewerRated = viewerRated,
)

/** In-memory exchanges service; only the calls the presentation makes are implemented. */
class FakeExchangesRepository : ExchangesRepository {
    var exchanges = mutableListOf<Exchange>()
    var listFailure: ExchangesError? = null
    var fromCache = false
    var threadMessages = emptyList<Message>()
    var actionFailure: ExchangesError? = null
    var pendingProposal: Exchange? = null
    val calls = mutableListOf<String>()

    override suspend fun exchanges(): ExchangesOutcome<Loaded<List<Exchange>>> {
        calls += "exchanges"
        return listFailure?.let { Outcome.Failure(it) } ?: Outcome.Success(Loaded(exchanges.toList(), fromCache))
    }

    override suspend fun thread(id: String): ExchangesOutcome<Loaded<ExchangeThread>> {
        calls += "thread:$id"
        val exchange = exchanges.firstOrNull { it.id == id } ?: return Outcome.Failure(ExchangesError.NotFound)
        return listFailure?.let { Outcome.Failure(it) }
            ?: Outcome.Success(Loaded(ExchangeThread(exchange, threadMessages + sent), fromCache))
    }

    override suspend fun myPendingProposal(listingId: String): ExchangesOutcome<Exchange?> {
        calls += "myPendingProposal:$listingId"
        return Outcome.Success(pendingProposal)
    }

    override suspend fun propose(
        listingId: String,
        offeredIds: List<String>,
        message: String?,
    ): ExchangesOutcome<Exchange> {
        calls += "propose:$listingId:${offeredIds.joinToString(",")}:$message"
        actionFailure?.let { return Outcome.Failure(it) }
        val created = exchange("new", viewerRole = ExchangeRole.PROPOSER, requestedId = listingId)
        exchanges += created
        return Outcome.Success(created)
    }

    override suspend fun accept(id: String) = change("accept", id, ExchangeStatus.COORDINATING)

    /** When set, rejections wait for it, so a test can act while the request is in flight. */
    var rejectGate: CompletableDeferred<Unit>? = null

    override suspend fun reject(id: String): ExchangesOutcome<Exchange> {
        rejectGate?.await()
        return change("reject", id, ExchangeStatus.REJECTED)
    }

    private fun change(call: String, id: String, status: ExchangeStatus): ExchangesOutcome<Exchange> {
        calls += "$call:$id"
        actionFailure?.let { return Outcome.Failure(it) }
        val index = exchanges.indexOfFirst { it.id == id }
        if (index < 0) return Outcome.Failure(ExchangesError.NotFound)
        exchanges[index] = exchanges[index].copy(status = status, updatedAt = exchanges[index].updatedAt.plusSeconds(1))
        return Outcome.Success(exchanges[index])
    }

    /** When set, withdrawals wait for it, so a test can act while the request is in flight. */
    var withdrawGate: CompletableDeferred<Unit>? = null

    override suspend fun withdraw(id: String): ExchangesOutcome<Exchange> {
        withdrawGate?.await()
        return change("withdraw", id, ExchangeStatus.WITHDRAWN)
    }

    override suspend fun cancel(id: String) = change("cancel", id, ExchangeStatus.CANCELLED)

    /** Messages the fake accepted, in order; [sendFailure] makes the next sends fail. */
    val sent = mutableListOf<Message.Text>()
    var sendFailure: ExchangesError? = null

    /** When set, sends wait for it, so a test can see "Enviando". */
    var sendGate: CompletableDeferred<Unit>? = null

    override suspend fun sendMessage(id: String, text: String): ExchangesOutcome<Message.Text> {
        calls += "send:$id:$text"
        sendGate?.await()
        sendFailure?.let { return Outcome.Failure(it) }
        val message = Message.Text("srv-${sent.size + 1}", Instant.parse("2026-11-20T10:00:00Z"), viewerRoleOf(id), text)
        sent += message
        return Outcome.Success(message)
    }

    private fun viewerRoleOf(id: String) = exchanges.firstOrNull { it.id == id }?.viewerRole ?: ExchangeRole.OWNER

    var points = listOf(
        SafePoint("kennedy", "Parque Kennedy", "Miraflores", "Av. Larco 1", "8:00–20:00", "Comisaría a 100 m"),
        SafePoint("olivar", "Parque El Olivar", "San Isidro", "Av. La República", "6:00–20:00"),
    )

    override suspend fun safePoints(): ExchangesOutcome<List<SafePoint>> {
        calls += "safePoints"
        return actionFailure?.let { Outcome.Failure(it) } ?: Outcome.Success(points)
    }

    override suspend fun proposeMeeting(id: String, pointId: String, at: Instant): ExchangesOutcome<Exchange> {
        calls += "proposeMeeting:$id:$pointId:$at"
        val point = points.first { it.id == pointId }
        return update(id) {
            it.copy(
                status = ExchangeStatus.COORDINATING,
                meeting = Meeting("meet", point, at, it.viewerRole, MeetingState.PROPOSED),
            )
        }
    }

    override suspend fun acceptMeeting(id: String, meetingId: String): ExchangesOutcome<Exchange> {
        calls += "acceptMeeting:$id:$meetingId"
        return update(id) {
            it.copy(status = ExchangeStatus.MEETING_FIXED, meeting = it.meeting?.copy(state = MeetingState.ACCEPTED))
        }
    }

    override suspend fun withdrawMeeting(id: String, meetingId: String): ExchangesOutcome<Exchange> {
        calls += "withdrawMeeting:$id:$meetingId"
        return update(id) { it.copy(meeting = it.meeting?.copy(state = MeetingState.WITHDRAWN)) }
    }

    private fun update(id: String, transform: (Exchange) -> Exchange): ExchangesOutcome<Exchange> {
        actionFailure?.let { return Outcome.Failure(it) }
        val index = exchanges.indexOfFirst { it.id == id }
        if (index < 0) return Outcome.Failure(ExchangesError.NotFound)
        exchanges[index] = transform(exchanges[index])
        return Outcome.Success(exchanges[index])
    }

    /** The code 6.12 shows for every exchange. */
    var closingCode = "MNK-TR-7KPW"

    override suspend fun closingCode(id: String): ExchangesOutcome<ClosingCode> {
        calls += "closingCode:$id"
        return actionFailure?.let { Outcome.Failure(it) } ?: Outcome.Success(ClosingCode(id, closingCode, "token"))
    }

    /** When set, the next confirmations answer this instead of recording the viewer's confirmation. */
    var closeOutcome: ExchangesOutcome<CloseResult>? = null

    override suspend fun confirmClose(id: String, entry: CodeEntry?): ExchangesOutcome<CloseResult> {
        calls += "confirmClose:$id:$entry"
        closeOutcome?.let { return it }
        return when (val updated = update(id) { it.copy(confirmedBy = it.confirmedBy + it.viewerRole).closed() }) {
            is Outcome.Success -> Outcome.Success(CloseResult.Recorded(updated.value))
            is Outcome.Failure -> updated
        }
    }

    private fun Exchange.closed() = copy(
        status = if (confirmedBy.size == 2) ExchangeStatus.COMPLETED else ExchangeStatus.CLOSING,
        localClose = null,
        updatedAt = updatedAt.plusSeconds(1),
    )

    var pending = emptyList<PendingClose>()

    override suspend fun pendingCloses(): List<PendingClose> {
        calls += "pendingCloses"
        return pending
    }
    override suspend fun syncPendingCloses(): List<PendingClose> {
        calls += "syncPendingCloses"
        return emptyList()
    }
    val ratings = mutableListOf<Pair<String, Rating>>()

    override suspend fun rate(id: String, rating: Rating): ExchangesOutcome<Exchange> {
        calls += "rate:$id"
        ratings += id to rating
        return update(id) { it.copy(viewerRated = true, updatedAt = it.updatedAt.plusSeconds(1)) }
    }
    var reviews: ExchangesOutcome<Reviews> = Outcome.Success(Reviews(com.trinitybytes.minka.features.items.domain.Reputation.None, emptyList()))

    override suspend fun reviewsOf(personId: String): ExchangesOutcome<Reviews> {
        calls += "reviewsOf:$personId"
        return reviews
    }
    override suspend fun block(personId: String): ExchangesOutcome<Unit> = setBlocked("block", personId, true)

    override suspend fun unblock(personId: String): ExchangesOutcome<Unit> = setBlocked("unblock", personId, false)

    private fun setBlocked(call: String, personId: String, blocked: Boolean): ExchangesOutcome<Unit> {
        calls += "$call:$personId"
        actionFailure?.let { return Outcome.Failure(it) }
        exchanges.replaceAll { if (it.counterpart.id == personId) it.copy(blockedByViewer = blocked) else it }
        if (blocked) this.blocked += personId else this.blocked -= personId
        return Outcome.Success(Unit)
    }
    val blocked = mutableSetOf<String>()

    override suspend fun blockedPeople(): ExchangesOutcome<Set<String>> {
        calls += "blockedPeople"
        return Outcome.Success(blocked.toSet())
    }

    private fun unused(): Nothing = error("The presentation never calls this")
}
