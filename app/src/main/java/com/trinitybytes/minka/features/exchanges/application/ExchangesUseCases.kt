package com.trinitybytes.minka.features.exchanges.application

import com.trinitybytes.minka.core.domain.Loaded
import com.trinitybytes.minka.core.domain.Outcome
import com.trinitybytes.minka.core.domain.map
import com.trinitybytes.minka.features.exchanges.domain.CloseResult
import com.trinitybytes.minka.features.exchanges.domain.CodeEntry
import com.trinitybytes.minka.features.exchanges.domain.Exchange
import com.trinitybytes.minka.features.exchanges.domain.ExchangeRole
import com.trinitybytes.minka.features.exchanges.domain.ExchangeStatus
import com.trinitybytes.minka.features.exchanges.domain.ExchangeThread
import com.trinitybytes.minka.features.exchanges.domain.ExchangesError
import com.trinitybytes.minka.features.exchanges.domain.ExchangesOutcome
import com.trinitybytes.minka.features.exchanges.domain.ExchangesRepository
import com.trinitybytes.minka.features.exchanges.domain.Rating
import com.trinitybytes.minka.features.exchanges.domain.needsActionCount
import java.time.Instant
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/** How often the list and an open thread refresh: there is no realtime channel (D10). */
val EXCHANGES_POLL_INTERVAL: Duration = 5.seconds

/** The viewer's exchanges for 6.04 Activos and Historial; group them with `Exchange.group`. */
class GetExchanges @Inject constructor(private val repository: ExchangesRepository) {
    suspend operator fun invoke() = repository.exchanges()
}

/**
 * The list, fetched now and then every [every] while collected (6.04). Each fetch first sends the closes
 * confirmed offline (6.15, "Se enviará solo cuando vuelvas a tener conexión"), so a row leaves "Pendiente de
 * enviar" as soon as the connection is back.
 */
class ObserveExchanges @Inject constructor(private val repository: ExchangesRepository) {
    operator fun invoke(every: Duration = EXCHANGES_POLL_INTERVAL) = flow {
        while (true) {
            repository.syncPendingCloses()
            emit(repository.exchanges())
            delay(every)
        }
    }
}

/**
 * How many exchanges need the viewer, for the M3 badge on Intercambios (D7), polled every [every]. Like the list,
 * each fetch first sends the closes confirmed offline, so the count does not wait on a screen that is not open.
 */
class ObserveNeedsActionCount @Inject constructor(private val repository: ExchangesRepository) {
    operator fun invoke(every: Duration = EXCHANGES_POLL_INTERVAL): Flow<ExchangesOutcome<Int>> = flow {
        while (true) {
            repository.syncPendingCloses()
            emit(repository.exchanges().map { it.value.needsActionCount() })
            delay(every)
        }
    }
}

/** One thread with its messages. */
class GetExchangeThread @Inject constructor(private val repository: ExchangesRepository) {
    suspend operator fun invoke(id: String) = repository.thread(id)
}

/**
 * The open thread, fetched now and then every [every] while the chat is visible (D10: polling). Like the list, each
 * fetch first sends the closes confirmed offline, so 6.15 moves on without leaving the closing screen.
 */
class ObserveExchangeThread @Inject constructor(private val repository: ExchangesRepository) {
    operator fun invoke(
        id: String,
        every: Duration = EXCHANGES_POLL_INTERVAL,
    ): Flow<ExchangesOutcome<Loaded<ExchangeThread>>> = flow {
        while (true) {
            repository.syncPendingCloses()
            emit(repository.thread(id))
            delay(every)
        }
    }
}

/** Whether the viewer already proposed on a listing: 4.01 then reads "Ver tu propuesta" (finding 25). */
class GetMyPendingProposal @Inject constructor(private val repository: ExchangesRepository) {
    suspend operator fun invoke(listingId: String) = repository.myPendingProposal(listingId)
}

/** Sends a proposal from 6.01: one or more of the viewer's active listings for someone else's listing. */
class ProposeExchange @Inject constructor(private val repository: ExchangesRepository) {
    suspend operator fun invoke(listingId: String, offeredIds: List<String>, message: String? = null) =
        repository.propose(listingId, offeredIds, message)
}

/** The owner accepts (6.07): the other proposals for the listing are declined and the listings reserved (D4). */
class AcceptProposal @Inject constructor(private val repository: ExchangesRepository) {
    suspend operator fun invoke(id: String) = repository.accept(id)
}

/** The owner declines a pending proposal ("Rechazar", finding 14). */
class RejectProposal @Inject constructor(private val repository: ExchangesRepository) {
    suspend operator fun invoke(id: String) = repository.reject(id)
}

/** The proposer withdraws a pending proposal ("Retirar propuesta", finding 9). */
class WithdrawProposal @Inject constructor(private val repository: ExchangesRepository) {
    suspend operator fun invoke(id: String) = repository.withdraw(id)
}

/** Cancels an accepted exchange (finding 13): the listings are "Activa" again. */
class CancelExchange @Inject constructor(private val repository: ExchangesRepository) {
    suspend operator fun invoke(id: String) = repository.cancel(id)
}

/** Sends a chat message; allowed from the proposal on (D6). */
class SendExchangeMessage @Inject constructor(private val repository: ExchangesRepository) {
    suspend operator fun invoke(id: String, text: String) = repository.sendMessage(id, text)
}

/** The safe points catalog of 6.09. */
class GetSafePoints @Inject constructor(private val repository: ExchangesRepository) {
    suspend operator fun invoke() = repository.safePoints()
}

/** Proposes a place and time (6.10); it replaces a proposal still waiting. */
class ProposeMeeting @Inject constructor(private val repository: ExchangesRepository) {
    suspend operator fun invoke(id: String, pointId: String, at: Instant) = repository.proposeMeeting(id, pointId, at)
}

/** The other side accepts the meeting: "Encuentro fijado". */
class AcceptMeeting @Inject constructor(private val repository: ExchangesRepository) {
    suspend operator fun invoke(id: String, meetingId: String) = repository.acceptMeeting(id, meetingId)
}

/** The author withdraws a meeting proposal ("Retirar", finding 23). */
class WithdrawMeeting @Inject constructor(private val repository: ExchangesRepository) {
    suspend operator fun invoke(id: String, meetingId: String) = repository.withdrawMeeting(id, meetingId)
}

/** The code and QR to show the other person (6.12). */
class GetClosingCode @Inject constructor(private val repository: ExchangesRepository) {
    suspend operator fun invoke(id: String) = repository.closingCode(id)
}

/**
 * Confirms the close (6.13, 6.14) with the other person's code; [entry] may be null only when the other person
 * already confirmed with the code.
 */
class ConfirmClose @Inject constructor(private val repository: ExchangesRepository) {
    suspend operator fun invoke(id: String, entry: CodeEntry?) = repository.confirmClose(id, entry)
}

/** Sends the closes confirmed offline (6.15) once the connection is back. */
class SyncPendingCloses @Inject constructor(private val repository: ExchangesRepository) {
    suspend operator fun invoke() = repository.syncPendingCloses()
}

/** "Reintentar" of 6.48: sends the close saved on this device again, with the code it was confirmed with. */
class RetryClose @Inject constructor(private val repository: ExchangesRepository) {
    suspend operator fun invoke(id: String): ExchangesOutcome<CloseResult> {
        val saved = repository.pendingCloses().firstOrNull { it.exchangeId == id }
            ?: return Outcome.Failure(ExchangesError.InvalidState)
        return repository.confirmClose(id, CodeEntry.Typed(saved.code))
    }
}

/** Rates the other person after completing (6.17); validates 1 to 5 stars. */
class RateExchange @Inject constructor(private val repository: ExchangesRepository) {
    suspend operator fun invoke(id: String, rating: Rating) = repository.rate(id, rating)
}

/** Someone's reputation and revealed reviews (11.04). */
class GetReviews @Inject constructor(private val repository: ExchangesRepository) {
    suspend operator fun invoke(personId: String) = repository.reviewsOf(personId)
}

/** Blocks someone (7.05): their threads become read-only (D8). */
class BlockPerson @Inject constructor(private val repository: ExchangesRepository) {
    suspend operator fun invoke(personId: String) = repository.block(personId)
}

/** "Desbloquear" from the blocked thread or 11.14 (D8). */
class UnblockPerson @Inject constructor(private val repository: ExchangesRepository) {
    suspend operator fun invoke(personId: String) = repository.unblock(personId)
}

/** The ids the viewer blocked, so 11.02 offers "Desbloquear" instead of "Bloquear". */
class GetBlockedPeople @Inject constructor(private val repository: ExchangesRepository) {
    suspend operator fun invoke() = repository.blockedPeople()
}

/**
 * 7.05 "Bloquear" from a thread: the exchange ends first ("este intercambio se cancelará"): an accepted one is
 * cancelled, a pending one rejected (owner) or withdrawn (proposer); then the counterpart is blocked (D8). A
 * failure to end it leaves the person unblocked.
 */
class BlockInExchange @Inject constructor(private val repository: ExchangesRepository) {
    suspend operator fun invoke(exchange: Exchange): ExchangesOutcome<Unit> {
        val ended = when {
            exchange.status.isCoordinating -> repository.cancel(exchange.id)
            exchange.status != ExchangeStatus.PENDING -> null
            exchange.viewerRole == ExchangeRole.OWNER -> repository.reject(exchange.id)
            else -> repository.withdraw(exchange.id)
        }
        if (ended is Outcome.Failure) return ended
        return repository.block(exchange.counterpart.id)
    }
}

/**
 * The unsent text of each chat, kept while the app runs so leaving a thread and coming back finds the draft
 * (implementation note "draft kept per exchange").
 */
@Singleton
class ChatDrafts @Inject constructor() {
    private val drafts = ConcurrentHashMap<String, String>()

    operator fun get(exchangeId: String): String = drafts[exchangeId].orEmpty()

    operator fun set(exchangeId: String, text: String) {
        if (text.isEmpty()) drafts.remove(exchangeId) else drafts[exchangeId] = text
    }
}
