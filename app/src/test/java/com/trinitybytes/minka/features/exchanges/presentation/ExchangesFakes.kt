package com.trinitybytes.minka.features.exchanges.presentation

import com.trinitybytes.minka.core.domain.Outcome
import com.trinitybytes.minka.features.exchanges.domain.ClosingCode
import com.trinitybytes.minka.features.exchanges.domain.CloseResult
import com.trinitybytes.minka.features.exchanges.domain.CodeEntry
import com.trinitybytes.minka.features.exchanges.domain.Exchange
import com.trinitybytes.minka.features.exchanges.domain.ExchangeListing
import com.trinitybytes.minka.features.exchanges.domain.ExchangeRole
import com.trinitybytes.minka.features.exchanges.domain.ExchangeStatus
import com.trinitybytes.minka.features.exchanges.domain.ExchangeThread
import com.trinitybytes.minka.features.exchanges.domain.ExchangesError
import com.trinitybytes.minka.features.exchanges.domain.ExchangesOutcome
import com.trinitybytes.minka.features.exchanges.domain.ExchangesRepository
import com.trinitybytes.minka.features.exchanges.domain.Message
import com.trinitybytes.minka.features.exchanges.domain.PendingClose
import com.trinitybytes.minka.features.exchanges.domain.Party
import com.trinitybytes.minka.features.exchanges.domain.Rating
import com.trinitybytes.minka.features.exchanges.domain.Reviews
import com.trinitybytes.minka.features.exchanges.domain.SafePoint
import com.trinitybytes.minka.features.items.domain.ListingStatus
import com.trinitybytes.minka.features.items.domain.Loaded
import java.time.Instant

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
            ?: Outcome.Success(Loaded(ExchangeThread(exchange, threadMessages), fromCache))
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

    override suspend fun reject(id: String) = change("reject", id, ExchangeStatus.REJECTED)

    private fun change(call: String, id: String, status: ExchangeStatus): ExchangesOutcome<Exchange> {
        calls += "$call:$id"
        actionFailure?.let { return Outcome.Failure(it) }
        val index = exchanges.indexOfFirst { it.id == id }
        if (index < 0) return Outcome.Failure(ExchangesError.NotFound)
        exchanges[index] = exchanges[index].copy(status = status, updatedAt = exchanges[index].updatedAt.plusSeconds(1))
        return Outcome.Success(exchanges[index])
    }

    override suspend fun withdraw(id: String): ExchangesOutcome<Exchange> = unused()
    override suspend fun cancel(id: String): ExchangesOutcome<Exchange> = unused()
    override suspend fun sendMessage(id: String, text: String): ExchangesOutcome<Message.Text> = unused()
    override suspend fun safePoints(): ExchangesOutcome<List<SafePoint>> = unused()
    override suspend fun proposeMeeting(id: String, pointId: String, at: Instant): ExchangesOutcome<Exchange> = unused()
    override suspend fun acceptMeeting(id: String, meetingId: String): ExchangesOutcome<Exchange> = unused()
    override suspend fun withdrawMeeting(id: String, meetingId: String): ExchangesOutcome<Exchange> = unused()
    override suspend fun closingCode(id: String): ExchangesOutcome<ClosingCode> = unused()
    override suspend fun confirmClose(id: String, entry: CodeEntry?): ExchangesOutcome<CloseResult> = unused()
    override suspend fun pendingCloses(): List<PendingClose> = unused()
    override suspend fun syncPendingCloses(): List<PendingClose> = unused()
    override suspend fun rate(id: String, rating: Rating): ExchangesOutcome<Exchange> = unused()
    override suspend fun reviewsOf(personId: String): ExchangesOutcome<Reviews> = unused()
    override suspend fun block(personId: String): ExchangesOutcome<Unit> = unused()
    override suspend fun unblock(personId: String): ExchangesOutcome<Unit> = unused()
    override suspend fun blockedPeople(): ExchangesOutcome<Set<String>> = unused()

    private fun unused(): Nothing = error("The presentation of T2 never calls this")
}
