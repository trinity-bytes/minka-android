package com.trinitybytes.minka.features.exchanges.infrastructure

import com.trinitybytes.minka.core.domain.Loaded
import com.trinitybytes.minka.core.domain.Outcome
import com.trinitybytes.minka.core.network.ApiError
import com.trinitybytes.minka.core.network.ktorCall
import com.trinitybytes.minka.features.auth.domain.Session
import com.trinitybytes.minka.features.auth.domain.SessionStore
import com.trinitybytes.minka.features.exchanges.domain.CloseResult
import com.trinitybytes.minka.features.exchanges.domain.ClosingCode
import com.trinitybytes.minka.features.exchanges.domain.ClosingCodes
import com.trinitybytes.minka.features.exchanges.domain.ClosingTokens
import com.trinitybytes.minka.features.exchanges.domain.CodeEntry
import com.trinitybytes.minka.features.exchanges.domain.Exchange
import com.trinitybytes.minka.features.exchanges.domain.ExchangeThread
import com.trinitybytes.minka.features.exchanges.domain.ExchangesError
import com.trinitybytes.minka.features.exchanges.domain.ExchangesOutcome
import com.trinitybytes.minka.features.exchanges.domain.ExchangesRepository
import com.trinitybytes.minka.features.exchanges.domain.LocalCloseState
import com.trinitybytes.minka.features.exchanges.domain.Message
import com.trinitybytes.minka.features.exchanges.domain.PendingClose
import com.trinitybytes.minka.features.exchanges.domain.Rating
import com.trinitybytes.minka.features.exchanges.domain.Reviews
import com.trinitybytes.minka.features.exchanges.domain.SafePoint
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import java.time.Instant
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Exchanges over the Ktor client. The list and threads are network-first with the [ExchangesCache] as offline
 * fallback ([Loaded.fromCache], like items); writes need the network, except a close confirmed with a scanned
 * code this device can verify (D3), which waits in the cache and is sent by [syncPendingCloses].
 */
@Suppress("TooManyFunctions")
class KtorExchangesRepository @Inject constructor(
    private val client: HttpClient,
    private val sessions: SessionStore,
    private val cache: ExchangesCache,
) : ExchangesRepository {

    override suspend fun exchanges(): ExchangesOutcome<Loaded<List<Exchange>>> = withSession { session ->
        val viewer = session.user.id
        val pending = safely { cache.pendingCloses(viewer) }.orEmpty()
        networkFirst(
            fetch = { get<List<ExchangeDto>, List<ExchangeDto>>(session, "exchanges") { it } },
            save = { cache.putList(viewer, it) },
            cached = { cache.list(viewer) },
        ) { list -> list.map { it.toDomain().withLocalClose(pending) } }
    }

    override suspend fun thread(id: String): ExchangesOutcome<Loaded<ExchangeThread>> = withSession { session ->
        val viewer = session.user.id
        val pending = safely { cache.pendingCloses(viewer) }.orEmpty()
        networkFirst(
            fetch = { get<ThreadDto, ThreadDto>(session, "exchanges/$id") { it } },
            save = { cache.putThread(viewer, it) },
            cached = { cache.thread(viewer, id) },
        ) { dto ->
            val thread = dto.toDomain()
            thread.copy(exchange = thread.exchange.withLocalClose(pending))
        }
    }

    override suspend fun myPendingProposal(listingId: String): ExchangesOutcome<Exchange?> = withSession { session ->
        when (val result = get<ExchangeDto, Exchange>(session, "me/proposals/$listingId", ExchangeDto::toDomain)) {
            is Outcome.Success -> result
            is Outcome.Failure -> if (result.error == ExchangesError.NotFound) Outcome.Success(null) else result
        }
    }

    override suspend fun propose(listingId: String, offeredIds: List<String>, message: String?) =
        exchangeCall { session -> post(session, "exchanges", ProposeRequest(listingId, offeredIds, message)) }

    override suspend fun accept(id: String) = exchangeCall { post(it, "exchanges/$id/acceptance") }

    override suspend fun reject(id: String) = exchangeCall { post(it, "exchanges/$id/rejection") }

    override suspend fun withdraw(id: String) = exchangeCall { post(it, "exchanges/$id/withdrawal") }

    override suspend fun cancel(id: String) = exchangeCall { post(it, "exchanges/$id/cancellation") }

    override suspend fun sendMessage(id: String, text: String): ExchangesOutcome<Message.Text> =
        withSession { session ->
            send<MessageDto, Message.Text>(MessageDto::toTextMessage) {
                post(session, "exchanges/$id/messages", MessageRequest(text))
            }
        }

    override suspend fun safePoints(): ExchangesOutcome<List<SafePoint>> = withSession { session ->
        get<List<SafePointDto>, List<SafePoint>>(session, "safe-points") { list -> list.map { it.toDomain() } }
    }

    override suspend fun proposeMeeting(id: String, pointId: String, at: Instant) =
        exchangeCall { post(it, "exchanges/$id/meetings", MeetingRequest(pointId, at.toEpochMilli())) }

    override suspend fun acceptMeeting(id: String, meetingId: String) =
        exchangeCall { post(it, "exchanges/$id/meetings/$meetingId/acceptance") }

    override suspend fun withdrawMeeting(id: String, meetingId: String) =
        exchangeCall { post(it, "exchanges/$id/meetings/$meetingId/withdrawal") }

    override suspend fun closingCode(id: String): ExchangesOutcome<ClosingCode> = withSession { session ->
        get<ClosingCodeDto, ClosingCode>(session, "exchanges/$id/closing", ClosingCodeDto::toDomain)
    }

    override suspend fun confirmClose(id: String, entry: CodeEntry?): ExchangesOutcome<CloseResult> =
        withSession { session ->
            val scanned = (entry as? CodeEntry.Scanned)?.let { ClosingCode.parse(it.payload) }
            val code = when (entry) {
                null -> null
                is CodeEntry.Scanned -> scanned?.takeIf { it.exchangeId == id }?.code
                    ?: return@withSession Outcome.Failure(ExchangesError.WrongCode)
                is CodeEntry.Typed -> ClosingCodes.normalize(entry.text)
                    ?: return@withSession Outcome.Failure(ExchangesError.WrongCode)
            }
            when (val result = postClose(session, id, code)) {
                is Outcome.Success -> {
                    forgetPendingClose(session, id)
                    Outcome.Success(CloseResult.Recorded(result.value))
                }
                is Outcome.Failure ->
                    if (result.error == ExchangesError.Offline && scanned != null) closeOffline(session, scanned)
                    else result
            }
        }

    // A flush owns its snapshot through the HTTP calls and writeback. No other queue writer may replace it.
    private val pendingCloseLock = Mutex()

    /** A close the server recorded no longer waits on this device ("Reintentar" of 6.48 succeeded). */
    private suspend fun forgetPendingClose(session: Session, id: String) = pendingCloseLock.withLock {
        forgetPendingCloseUnlocked(session.user.id, id)
    }

    private suspend fun forgetPendingCloseUnlocked(viewer: String, id: String) {
        val pending = safely { cache.pendingCloses(viewer) } ?: return
        if (pending.any { it.exchangeId == id }) {
            safely { cache.savePendingCloses(viewer, pending.filterNot { it.exchangeId == id }) }
        }
    }

    /** D3: offline, only a scan whose signature the cached key confirms is kept for later. */
    private suspend fun closeOffline(session: Session, scanned: ClosingCode): ExchangesOutcome<CloseResult> {
        val viewer = session.user.id
        val key = safely { cache.thread(viewer, scanned.exchangeId) }?.closingKey
            ?: return Outcome.Failure(ExchangesError.Offline)
        if (!ClosingTokens.verify(key, scanned.exchangeId, scanned.code, scanned.token)) {
            return Outcome.Failure(ExchangesError.WrongCode)
        }
        return pendingCloseLock.withLock { enqueuePendingCloseUnlocked(viewer, scanned) }
    }

    private suspend fun enqueuePendingCloseUnlocked(viewer: String, scanned: ClosingCode): ExchangesOutcome<CloseResult> {
        val pending = safely { cache.pendingCloses(viewer) } ?: return Outcome.Failure(ExchangesError.Offline)
        val stored = safely {
            cache.savePendingCloses(
                viewer,
                pending.filterNot { it.exchangeId == scanned.exchangeId } +
                    PendingCloseDto(scanned.exchangeId, scanned.code),
            )
        }
        return if (stored == null) Outcome.Failure(ExchangesError.Offline) else Outcome.Success(CloseResult.PendingSync)
    }

    override suspend fun pendingCloses(): List<PendingClose> {
        val session = sessions.session.first() ?: return emptyList()
        return safely { cache.pendingCloses(session.user.id) }.orEmpty().map { it.toDomain() }
    }

    override suspend fun syncPendingCloses(): List<PendingClose> = pendingCloseLock.withLock {
        val session = sessions.session.first() ?: return@withLock emptyList()
        syncPendingClosesUnlocked(session)
    }

    private suspend fun syncPendingClosesUnlocked(session: Session): List<PendingClose> {
        val viewer = session.user.id
        val pending = safely { cache.pendingCloses(viewer) }.orEmpty()
        val remaining = pending.mapNotNull { close ->
            if (close.failed) return@mapNotNull close
            when (val result = postClose(session, close.exchangeId, close.code)) {
                is Outcome.Success -> null
                is Outcome.Failure -> when (result.error) {
                    // "Se enviará solo cuando vuelvas a tener conexión": offline tries do not count.
                    ExchangesError.Offline -> close
                    ExchangesError.Unexpected -> close.copy(
                        attempts = close.attempts + 1,
                        failed = close.attempts + 1 >= MAX_SYNC_ATTEMPTS,
                    )
                    else -> close.copy(attempts = close.attempts + 1, failed = true)
                }
            }
        }
        safely { cache.savePendingCloses(viewer, remaining) }
        return remaining.map { it.toDomain() }
    }

    override suspend fun rate(id: String, rating: Rating): ExchangesOutcome<Exchange> {
        if (!rating.isValid) return Outcome.Failure(ExchangesError.Invalid)
        val body = RatingRequest(rating.stars, rating.comment, rating.tags)
        return exchangeCall { post(it, "exchanges/$id/review", body) }
    }

    override suspend fun reviewsOf(personId: String): ExchangesOutcome<Reviews> = withSession { session ->
        get<ReviewsDto, Reviews>(session, "people/$personId/reviews", ReviewsDto::toDomain)
    }

    override suspend fun block(personId: String): ExchangesOutcome<Unit> = withSession { session ->
        send<Boolean, Unit>({ }) { client.put("people/$personId/block") { authorize(session) } }
    }

    override suspend fun unblock(personId: String): ExchangesOutcome<Unit> = withSession { session ->
        send<Boolean, Unit>({ }) { client.delete("people/$personId/block") { authorize(session) } }
    }

    override suspend fun blockedPeople(): ExchangesOutcome<Set<String>> = withSession { session ->
        get<List<String>, Set<String>>(session, "me/blocks") { it.toSet() }
    }

    private suspend fun postClose(session: Session, id: String, code: String?): ExchangesOutcome<Exchange> =
        send<ExchangeDto, Exchange>(ExchangeDto::toDomain) {
            post(session, "exchanges/$id/closing", ConfirmCloseRequest(code))
        }

    private suspend fun exchangeCall(request: suspend (Session) -> HttpResponse): ExchangesOutcome<Exchange> =
        withSession { session -> send<ExchangeDto, Exchange>(ExchangeDto::toDomain) { request(session) } }

    private suspend fun <T> withSession(block: suspend (Session) -> ExchangesOutcome<T>): ExchangesOutcome<T> {
        val session = sessions.session.first() ?: return Outcome.Failure(ExchangesError.Unauthorized)
        return block(session)
    }

    /** Asks the network; on success refreshes the cache, and offline falls back to what the cache holds. */
    private suspend fun <D, T> networkFirst(
        fetch: suspend () -> ExchangesOutcome<D>,
        save: suspend (D) -> Unit,
        cached: suspend () -> D?,
        toDomain: (D) -> T,
    ): ExchangesOutcome<Loaded<T>> = when (val result = fetch()) {
        is Outcome.Success -> {
            safely { save(result.value) }
            Outcome.Success(Loaded(toDomain(result.value)))
        }
        is Outcome.Failure -> {
            val saved = if (result.error == ExchangesError.Offline) safely { cached() } else null
            if (saved != null) Outcome.Success(Loaded(toDomain(saved), fromCache = true)) else result
        }
    }

    /** A broken cache must never fail a request that otherwise worked. */
    private suspend fun <T> safely(block: suspend () -> T): T? = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    private suspend inline fun <reified D, T> get(
        session: Session,
        path: String,
        crossinline toDomain: (D) -> T,
    ): ExchangesOutcome<T> = send(toDomain) { client.get(path) { authorize(session) } }

    private suspend inline fun <reified D, T> send(
        crossinline toDomain: (D) -> T,
        crossinline request: suspend () -> HttpResponse,
    ): ExchangesOutcome<T> = ktorCall(
        toDomain,
        { it.body<ApiError>().toExchangesError() },
        ExchangesError.Offline,
        ExchangesError.Unexpected,
        { request() },
    )

    private suspend fun post(session: Session, path: String): HttpResponse =
        client.post(path) { authorize(session) }

    private suspend inline fun <reified B> post(session: Session, path: String, body: B): HttpResponse =
        client.post(path) {
            authorize(session)
            contentType(ContentType.Application.Json)
            setBody(body)
        }

    private fun HttpRequestBuilder.authorize(session: Session) {
        header(HttpHeaders.Authorization, "Bearer ${session.token}")
    }

    private fun ApiError.toExchangesError(): ExchangesError = when (code) {
        ExchangesErrorCodes.UNAUTHORIZED -> ExchangesError.Unauthorized
        ExchangesErrorCodes.NOT_FOUND -> ExchangesError.NotFound
        ExchangesErrorCodes.INVALID -> ExchangesError.Invalid
        ExchangesErrorCodes.ALREADY_PROPOSED ->
            resourceId?.let { ExchangesError.AlreadyProposed(it) } ?: ExchangesError.Unexpected
        ExchangesErrorCodes.LISTING_UNAVAILABLE -> ExchangesError.ListingUnavailable
        ExchangesErrorCodes.INVALID_STATE -> ExchangesError.InvalidState
        ExchangesErrorCodes.WRONG_CODE -> ExchangesError.WrongCode
        ExchangesErrorCodes.BLOCKED -> ExchangesError.Blocked
        ExchangesErrorCodes.ALREADY_RATED -> ExchangesError.AlreadyRated
        else -> ExchangesError.Unexpected
    }

    private companion object {
        /** After three failed attempts the close shows "No pudimos registrar el cierre" (finding 30). */
        const val MAX_SYNC_ATTEMPTS = 3
    }
}

private fun PendingCloseDto.toDomain() = PendingClose(exchangeId, code, attempts, failed)

private fun Exchange.withLocalClose(pending: List<PendingCloseDto>): Exchange {
    val close = pending.find { it.exchangeId == id } ?: return this
    return copy(localClose = if (close.failed) LocalCloseState.SYNC_FAILED else LocalCloseState.PENDING_SYNC)
}
