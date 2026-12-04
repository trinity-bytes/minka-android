package com.trinitybytes.minka.features.exchanges.infrastructure

import com.trinitybytes.minka.core.network.ApiError
import com.trinitybytes.minka.core.network.MockCall
import com.trinitybytes.minka.core.network.MockDocument
import com.trinitybytes.minka.core.network.MockReply
import com.trinitybytes.minka.core.network.MockRoute
import com.trinitybytes.minka.core.network.MockSessions
import com.trinitybytes.minka.core.network.MockStorage
import com.trinitybytes.minka.core.network.MockUserNames
import com.trinitybytes.minka.features.exchanges.domain.ClosingCodes
import com.trinitybytes.minka.features.exchanges.domain.ClosingTokens
import com.trinitybytes.minka.features.exchanges.domain.ExchangeRole
import com.trinitybytes.minka.features.exchanges.domain.ExchangeStatus
import com.trinitybytes.minka.features.exchanges.domain.MeetingState
import com.trinitybytes.minka.features.exchanges.domain.PROPOSAL_LIFETIME
import com.trinitybytes.minka.features.exchanges.domain.Rating
import com.trinitybytes.minka.features.exchanges.domain.SystemEvent
import com.trinitybytes.minka.features.items.domain.ListingStatus
import com.trinitybytes.minka.features.items.infrastructure.ReputationDto
import com.trinitybytes.minka.features.items.infrastructure.TradedListing
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import java.security.SecureRandom
import java.time.Clock
import kotlin.random.Random
import kotlin.random.asKotlinRandom

/** The listings side of an exchange: the items server, seen only through what exchanges need. */
interface ExchangeListings {
    suspend fun find(ids: Collection<String>): Map<String, TradedListing>

    /** Moves the listings among [ids] whose status is one of [from] to [to]. */
    suspend fun move(ids: Collection<String>, from: Set<ListingStatus>, to: ListingStatus)
}

/**
 * The exchanges half of the in-app mock API (flows 06 and 07): proposals, the thread, meetings, closing with
 * a code, ratings and blocks. Only the two participants can read or act on an exchange; anybody else gets
 * 404, and a request without a session 401.
 *
 * Rules: accepting a proposal declines the other pending proposals for that listing with a notice and reserves
 * the requested and offered listings (D4); cancelling frees them; completing marks them traded; a proposal
 * nobody answers expires after seven days (D5); messages are allowed from the proposal on (D6); a block makes
 * the threads between the two read-only, except for cancelling (D8); one pending proposal per proposer and
 * listing (finding 25).
 *
 * Counterpart simulation: the seeded neighbors (ids accepted by [simulated], `seed-*` by default) are not real
 * accounts, so the server plays their part, deterministically, on the viewer's **next request** after the
 * viewer acts. Each viewer action schedules one reaction on the exchange:
 * - the viewer proposes to a simulated owner: the owner accepts;
 * - the viewer proposes a meeting: the counterpart accepts it ("Encuentro fijado");
 * - the viewer opens the closing code (6.12): the counterpart scans it and confirms first;
 * - the viewer confirms the close first: the counterpart confirms, which completes the exchange;
 * - the viewer rates: the counterpart rates too (5 stars), which reveals both reviews (D9);
 * - the viewer sends messages: the counterpart answers them with one [SIMULATED_REPLY].
 * A demo therefore reaches every state without a second device; exchanges between real accounts never react.
 */
@Suppress("TooManyFunctions", "LargeClass")
class MockExchangesServer(
    storage: MockStorage,
    private val sessions: MockSessions,
    private val clock: Clock,
    private val names: MockUserNames,
    private val listings: ExchangeListings,
    private val reviews: MockReviewBook,
    private val random: Random = SecureRandom().asKotlinRandom(),
    private val simulated: (String) -> Boolean = { it.startsWith(SIMULATED_PREFIX) },
) {
    private val document = MockDocument(storage, STORAGE_KEY, ExchangesDb.serializer()) {
        ExchangesDb(seedExchanges(clock.millis(), random).toMutableList())
    }

    fun routes(): Set<MockRoute> = setOf(
        route(HttpMethod.Get, "exchanges") { _, user -> list(user) },
        route(HttpMethod.Post, "exchanges") { call, user -> propose(user, call.body()) },
        route(HttpMethod.Get, "exchanges/{id}") { call, user -> thread(user, call.pathParam("id")) },
        route(HttpMethod.Get, "me/proposals/{listingId}") { call, user ->
            myPendingProposal(user, call.pathParam("listingId"))
        },
        gatedRoute(HttpMethod.Post, "exchanges/{id}/acceptance") { call, user -> accept(user, call.pathParam("id")) },
        gatedRoute(HttpMethod.Post, "exchanges/{id}/rejection") { call, user -> reject(user, call.pathParam("id")) },
        gatedRoute(HttpMethod.Post, "exchanges/{id}/withdrawal") { call, user -> withdraw(user, call.pathParam("id")) },
        route(HttpMethod.Post, "exchanges/{id}/cancellation") { call, user -> cancel(user, call.pathParam("id")) },
        gatedRoute(HttpMethod.Post, "exchanges/{id}/messages") { call, user ->
            sendMessage(user, call.pathParam("id"), call.body<MessageRequest>().text)
        },
        route(HttpMethod.Get, "safe-points") { _, _ -> MockReply.json(HttpStatusCode.OK, SAFE_POINTS) },
        gatedRoute(HttpMethod.Post, "exchanges/{id}/meetings") { call, user ->
            proposeMeeting(user, call.pathParam("id"), call.body())
        },
        gatedRoute(HttpMethod.Post, "exchanges/{id}/meetings/{meetingId}/acceptance") { call, user ->
            answerMeeting(user, call.pathParam("id"), call.pathParam("meetingId"), accept = true)
        },
        gatedRoute(HttpMethod.Post, "exchanges/{id}/meetings/{meetingId}/withdrawal") { call, user ->
            answerMeeting(user, call.pathParam("id"), call.pathParam("meetingId"), accept = false)
        },
        gatedRoute(HttpMethod.Get, "exchanges/{id}/closing") { call, user -> closingCode(user, call.pathParam("id")) },
        gatedRoute(HttpMethod.Post, "exchanges/{id}/closing") { call, user ->
            confirmClose(user, call.pathParam("id"), call.body<ConfirmCloseRequest>().code)
        },
        gatedRoute(HttpMethod.Post, "exchanges/{id}/review") { call, user ->
            rate(user, call.pathParam("id"), call.body())
        },
        route(HttpMethod.Get, "people/{id}/reviews") { call, _ ->
            MockReply.json(HttpStatusCode.OK, reviews.reviewsOf(call.pathParam("id")))
        },
        route(HttpMethod.Put, "people/{id}/block") { call, user -> setBlocked(user, call.pathParam("id"), true) },
        route(HttpMethod.Delete, "people/{id}/block") { call, user -> setBlocked(user, call.pathParam("id"), false) },
        route(HttpMethod.Get, "me/blocks") { _, user ->
            document.read { db -> MockReply.json(HttpStatusCode.OK, db.blocks[user].orEmpty().toList()) }
        },
    )

    /** Resolves the session, settles expiries and due counterpart reactions, then runs [handler]. */
    private fun route(method: HttpMethod, path: String, handler: suspend (MockCall, String) -> MockReply) =
        MockRoute(method, path) { call ->
            val user = call.bearerToken()?.let { sessions.userFor(it) }
            if (user == null) {
                error(HttpStatusCode.Unauthorized, ExchangesErrorCodes.UNAUTHORIZED)
            } else {
                settle(user)
                handler(call, user)
            }
        }

    /**
     * The one block gate (D8, L3): a route that changes an exchange answers 403 "blocked" while either side blocks
     * the other. Only cancelling and reading use [route], so nobody stays stuck with reserved listings.
     */
    private fun gatedRoute(method: HttpMethod, path: String, handler: suspend (MockCall, String) -> MockReply) =
        route(method, path) { call, user ->
            val refused = document.read { db ->
                db.find(user, call.pathParam("id"))?.let { db.blockedBetween(it.ownerId, it.proposerId) } == true
            }
            if (refused) blocked() else handler(call, user)
        }

    // region Reads

    private suspend fun list(user: String): MockReply {
        val (own, blocks) = document.read { db -> db.of(user).sortedByDescending { it.updatedAt } to db.blocks }
        val context = context(own, blocks)
        return MockReply.json(HttpStatusCode.OK, own.map { it.toDto(user, context) })
    }

    private suspend fun thread(user: String, id: String): MockReply {
        val now = clock.millis()
        val found = document.update { db ->
            db.find(user, id)?.also { it.readAt[user] = now }?.let { it to db.blocks }
        } ?: return notFound()
        val (exchange, blocks) = found
        val dto = exchange.toDto(user, context(listOf(exchange), blocks))
        val key = exchange.key.takeIf { exchange.status.isCoordinating }
        val messages = exchange.messages.map { it.toDto() }
        val readAt = exchange.readAt[exchange.counterpartOf(user)]
        return MockReply.json(HttpStatusCode.OK, ThreadDto(dto, messages, readAt, key))
    }

    private suspend fun myPendingProposal(user: String, listingId: String): MockReply {
        val (found, blocks) = document.read { db ->
            db.exchanges.find {
                it.proposerId == user && it.listing.id == listingId && it.status == ExchangeStatus.PENDING
            } to db.blocks
        }
        return found?.let { reply(user, it, blocks) } ?: notFound()
    }

    // endregion

    // region Proposals

    private suspend fun propose(user: String, request: ProposeRequest): MockReply {
        val offeredIds = request.offeredIds.distinct()
        val known = listings.find(offeredIds + request.listingId)
        val requested = known[request.listingId] ?: return notFound()
        val offered = offeredIds.map { known[it] ?: return invalid() }
        when {
            offered.isEmpty() || requested.ownerId == user || offered.any { it.ownerId != user } -> return invalid()
            requested.status != ListingStatus.ACTIVE || offered.any { it.status != ListingStatus.ACTIVE } ->
                return error(HttpStatusCode.Conflict, ExchangesErrorCodes.LISTING_UNAVAILABLE)
        }
        val message = request.message?.trim()?.takeIf { it.isNotEmpty() }
        if (message != null && message.length > MAX_MESSAGE_LENGTH) return invalid()
        val proposerName = names.nameOf(user) ?: offered.first().ownerName
        val now = clock.millis()
        val result = document.update { db ->
            db.exchanges.find {
                it.proposerId == user && it.listing.id == requested.id && it.status == ExchangeStatus.PENDING
            }?.let { return@update Failure(alreadyProposed(it.id)) }
            if (db.blockedBetween(user, requested.ownerId)) return@update Failure(blocked())
            val exchange = StoredExchange(
                id = "ex-${random.nextLong().toULong().toString(ID_RADIX)}",
                listing = requested.toRef(),
                offered = offered.map { it.toRef() },
                ownerId = requested.ownerId,
                ownerName = requested.ownerName,
                proposerId = user,
                proposerName = proposerName,
                status = ExchangeStatus.PENDING,
                createdAt = now,
                updatedAt = now,
                code = ClosingCodes.generate(random),
                key = ClosingTokens.newKey(random),
            )
            exchange.event(SystemEvent.PROPOSED, ExchangeRole.PROPOSER, now)
            message?.let { exchange.text(ExchangeRole.PROPOSER, it, now) }
            if (simulated(exchange.ownerId)) exchange.reactions.add(Reaction.ACCEPT_PROPOSAL)
            db.exchanges.add(exchange)
            Done(exchange.id)
        }
        return finish(user, result, HttpStatusCode.Created)
    }

    private suspend fun accept(user: String, id: String): MockReply {
        val statuses = statusesOf(user, id)
        return act(user, id) { db, exchange, role, effects ->
            when {
                role != ExchangeRole.OWNER || exchange.status != ExchangeStatus.PENDING -> invalidState()
                exchange.listingIds.any { statuses[it] != ListingStatus.ACTIVE } ->
                    error(HttpStatusCode.Conflict, ExchangesErrorCodes.LISTING_UNAVAILABLE)
                else -> null.also { acceptIn(db, exchange, effects) }
            }
        }
    }

    private suspend fun reject(user: String, id: String): MockReply = act(user, id) { _, exchange, role, _ ->
        if (role != ExchangeRole.OWNER || exchange.status != ExchangeStatus.PENDING) {
            invalidState()
        } else {
            exchange.end(ExchangeStatus.REJECTED, SystemEvent.REJECTED, role, clock.millis())
            null
        }
    }

    private suspend fun withdraw(user: String, id: String): MockReply = act(user, id) { _, exchange, role, _ ->
        if (role != ExchangeRole.PROPOSER || exchange.status != ExchangeStatus.PENDING) {
            invalidState()
        } else {
            exchange.end(ExchangeStatus.WITHDRAWN, SystemEvent.WITHDRAWN, role, clock.millis())
            null
        }
    }

    /** Allowed while blocked, so nobody stays stuck with reserved listings (D8). */
    private suspend fun cancel(user: String, id: String): MockReply = act(user, id) { _, exchange, role, effects ->
        if (!exchange.status.isCoordinating) {
            invalidState()
        } else {
            exchange.end(ExchangeStatus.CANCELLED, SystemEvent.CANCELLED, role, clock.millis())
            effects.moves += Move(exchange.listingIds, setOf(ListingStatus.RESERVED), ListingStatus.ACTIVE)
            null
        }
    }

    // endregion

    // region Chat and meetings

    private suspend fun sendMessage(user: String, id: String, raw: String): MockReply {
        val text = raw.trim()
        if (text.isEmpty() || text.length > MAX_MESSAGE_LENGTH) return invalid()
        val result = document.update { db ->
            val exchange = db.find(user, id) ?: return@update Failure(notFound())
            val role = exchange.roleOf(user)!!
            when {
                exchange.status.isFinal -> Failure(invalidState())
                else -> {
                    val message = exchange.text(role, text, clock.millis())
                    if (simulated(exchange.idOf(role.other)) && Reaction.REPLY !in exchange.reactions) {
                        exchange.reactions.add(Reaction.REPLY)
                    }
                    Sent(message)
                }
            }
        }
        return when (result) {
            is Sent -> MockReply.json(HttpStatusCode.Created, result.message.toDto())
            is Failure -> result.reply
            else -> notFound()
        }
    }

    private suspend fun proposeMeeting(user: String, id: String, request: MeetingRequest): MockReply {
        if (SAFE_POINTS.none { it.id == request.pointId } || request.at <= clock.millis()) return invalid()
        return act(user, id) { db, exchange, role, _ ->
            when {
                exchange.status != ExchangeStatus.COORDINATING && exchange.status != ExchangeStatus.MEETING_FIXED ->
                    invalidState()
                else -> {
                    val now = clock.millis()
                    exchange.meeting = StoredMeeting(
                        id = "${exchange.id}-meet${exchange.messages.size + 1}",
                        pointId = request.pointId,
                        at = request.at,
                        proposedBy = role,
                        state = MeetingState.PROPOSED,
                    )
                    exchange.status = ExchangeStatus.COORDINATING
                    exchange.event(SystemEvent.MEETING_PROPOSED, role, now)
                    exchange.schedule(Reaction.ACCEPT_MEETING, role)
                    null
                }
            }
        }
    }

    private suspend fun answerMeeting(user: String, id: String, meetingId: String, accept: Boolean): MockReply =
        act(user, id) { db, exchange, role, _ ->
            val meeting = exchange.meeting?.takeIf { it.id == meetingId && it.state == MeetingState.PROPOSED }
            val allowed = if (accept) meeting?.proposedBy == role.other else meeting?.proposedBy == role
            when {
                meeting == null || !allowed || exchange.status != ExchangeStatus.COORDINATING -> invalidState()
                accept -> null.also { exchange.acceptMeeting(role, clock.millis()) }
                else -> {
                    meeting.state = MeetingState.WITHDRAWN
                    exchange.event(SystemEvent.MEETING_WITHDRAWN, role, clock.millis())
                    null
                }
            }
        }

    // endregion

    // region Closing and rating

    private suspend fun closingCode(user: String, id: String): MockReply {
        val result = document.update { db ->
            val exchange = db.find(user, id) ?: return@update Failure(notFound())
            val role = exchange.roleOf(user)!!
            when {
                exchange.status != ExchangeStatus.MEETING_FIXED && exchange.status != ExchangeStatus.CLOSING ->
                    Failure(invalidState())
                else -> {
                    if (role.other !in exchange.confirmedBy) exchange.schedule(Reaction.CONFIRM_CLOSE, role)
                    val token = ClosingTokens.sign(exchange.key, exchange.id, exchange.code)
                    Code(ClosingCodeDto(exchange.id, exchange.code, token))
                }
            }
        }
        return when (result) {
            is Code -> MockReply.json(HttpStatusCode.OK, result.code)
            is Failure -> result.reply
            else -> notFound()
        }
    }

    /**
     * The first confirmation needs the other person's code; the second may omit it, because the first already
     * proved both phones met. Repeating a confirmation is harmless, so an offline close can be retried.
     */
    private suspend fun confirmClose(user: String, id: String, rawCode: String?): MockReply {
        val code = rawCode?.let { ClosingCodes.normalize(it) ?: return wrongCode() }
        return act(user, id) { db, exchange, role, effects ->
            when {
                role in exchange.confirmedBy &&
                    (exchange.status == ExchangeStatus.CLOSING || exchange.status == ExchangeStatus.COMPLETED) -> null
                exchange.status != ExchangeStatus.MEETING_FIXED && exchange.status != ExchangeStatus.CLOSING ->
                    invalidState()
                code != null && code != exchange.code -> wrongCode()
                code == null && role.other !in exchange.confirmedBy -> wrongCode()
                else -> {
                    confirmIn(exchange, role, effects)
                    if (exchange.status == ExchangeStatus.CLOSING) exchange.schedule(Reaction.CONFIRM_CLOSE, role)
                    null
                }
            }
        }
    }

    private suspend fun rate(user: String, id: String, request: RatingRequest): MockReply {
        val rating = Rating(request.stars, request.comment?.trim()?.takeIf { it.isNotEmpty() }, request.tags)
        if (!rating.isValid || (rating.comment?.length ?: 0) > MAX_MESSAGE_LENGTH) return invalid()
        val raters = reviews.ratersOf(listOf(id))[id].orEmpty()
        val authorName = names.nameOf(user)
        return act(user, id) { _, exchange, role, effects ->
            when {
                exchange.status != ExchangeStatus.COMPLETED -> invalidState()
                user in raters -> error(HttpStatusCode.Conflict, ExchangesErrorCodes.ALREADY_RATED)
                else -> {
                    val name = authorName ?: exchange.nameOf(role)
                    effects.reviews += exchange.review(user, name, rating, clock.millis())
                    exchange.schedule(Reaction.RATE, role)
                    null
                }
            }
        }
    }

    private suspend fun setBlocked(user: String, person: String, blocked: Boolean): MockReply {
        if (person == user) return invalid()
        document.update { db ->
            val list = db.blocks.getOrPut(user) { mutableListOf() }
            list.remove(person)
            if (blocked) list.add(person)
        }
        return MockReply.json(HttpStatusCode.OK, true)
    }

    // endregion

    // region State changes shared by the viewer's actions and the simulated counterpart

    private fun acceptIn(db: ExchangesDb, exchange: StoredExchange, effects: Effects) {
        val now = clock.millis()
        exchange.status = ExchangeStatus.COORDINATING
        exchange.event(SystemEvent.ACCEPTED, ExchangeRole.OWNER, now)
        effects.moves += Move(exchange.listingIds, setOf(ListingStatus.ACTIVE), ListingStatus.RESERVED)
        db.exchanges.filter {
            it.id != exchange.id && it.listing.id == exchange.listing.id && it.status == ExchangeStatus.PENDING
        }.forEach { it.end(ExchangeStatus.REJECTED, SystemEvent.AUTO_DECLINED, ExchangeRole.OWNER, now) }
    }

    private fun confirmIn(exchange: StoredExchange, role: ExchangeRole, effects: Effects) {
        val now = clock.millis()
        if (role !in exchange.confirmedBy) exchange.confirmedBy.add(role)
        exchange.event(SystemEvent.CLOSE_CONFIRMED, role, now)
        if (exchange.confirmedBy.size < 2) {
            exchange.status = ExchangeStatus.CLOSING
            return
        }
        exchange.status = ExchangeStatus.COMPLETED
        exchange.completedAt = now
        exchange.reactions.remove(Reaction.CONFIRM_CLOSE)
        exchange.event(SystemEvent.COMPLETED, null, now)
        effects.moves += Move(exchange.listingIds, setOf(ListingStatus.RESERVED), ListingStatus.TRADED)
        effects.completed += listOf(exchange.ownerId, exchange.proposerId)
    }

    private fun StoredExchange.acceptMeeting(role: ExchangeRole, now: Long) {
        meeting?.state = MeetingState.ACCEPTED
        status = ExchangeStatus.MEETING_FIXED
        event(SystemEvent.MEETING_ACCEPTED, role, now)
    }

    private fun StoredExchange.end(status: ExchangeStatus, event: SystemEvent, by: ExchangeRole?, now: Long) {
        this.status = status
        reactions.clear()
        event(event, by, now)
    }

    /** Schedules what the simulated counterpart of [viewer] does on the viewer's next request. */
    private fun StoredExchange.schedule(reaction: Reaction, viewer: ExchangeRole) {
        if (simulated(idOf(viewer.other)) && reaction !in reactions) reactions.add(reaction)
    }

    private fun StoredExchange.review(author: String, authorName: String, rating: Rating, now: Long) = StoredReview(
        exchangeId = id,
        authorId = author,
        authorName = authorName,
        subjectId = counterpartOf(author),
        stars = rating.stars,
        comment = rating.comment,
        tags = rating.tags,
        createdAt = now,
        completedAt = completedAt ?: now,
    )

    /**
     * Expires every pending proposal past [PROPOSAL_LIFETIME] (D5), then plays the reactions due on [user]'s
     * exchanges whose counterpart is simulated.
     */
    private suspend fun settle(user: String) {
        val now = clock.millis()
        val due = document.read { db ->
            db.of(user).filter { it.reactions.isNotEmpty() || it.isExpired(now) }.flatMap { it.listingIds }
        }
        if (due.isEmpty()) return
        val statuses = listings.find(due).mapValues { it.value.status }
        val raters = reviews.ratersOf(document.read { db -> db.of(user).map { it.id } })
        val effects = Effects()
        document.update { db ->
            db.exchanges.filter { it.isExpired(now) }.forEach { exchange ->
                exchange.end(ExchangeStatus.EXPIRED, SystemEvent.EXPIRED, null, exchange.createdAt + LIFETIME_MILLIS)
            }
            db.of(user).filter { it.reactions.isNotEmpty() && simulated(it.counterpartOf(user)) }.forEach {
                react(db, it, user, statuses, raters[it.id].orEmpty(), effects)
            }
        }
        apply(effects)
    }

    @Suppress("CyclomaticComplexMethod")
    private fun react(
        db: ExchangesDb,
        exchange: StoredExchange,
        user: String,
        statuses: Map<String, ListingStatus>,
        raters: Set<String>,
        effects: Effects,
    ) {
        val counterpart = exchange.roleOf(user)!!.other
        val now = clock.millis()
        val reactions = exchange.reactions.toList()
        exchange.reactions.clear()
        if (db.blockedBetween(exchange.ownerId, exchange.proposerId)) return
        for (reaction in reactions) when (reaction) {
            Reaction.ACCEPT_PROPOSAL -> if (exchange.status == ExchangeStatus.PENDING &&
                exchange.listingIds.all { statuses[it] == ListingStatus.ACTIVE }
            ) {
                acceptIn(db, exchange, effects)
            }
            Reaction.ACCEPT_MEETING -> if (exchange.meeting?.let {
                    it.state == MeetingState.PROPOSED && it.proposedBy != counterpart
                } == true && exchange.status == ExchangeStatus.COORDINATING
            ) {
                exchange.acceptMeeting(counterpart, now)
            }
            Reaction.CONFIRM_CLOSE -> if ((exchange.status == ExchangeStatus.MEETING_FIXED ||
                    exchange.status == ExchangeStatus.CLOSING) && counterpart !in exchange.confirmedBy
            ) {
                confirmIn(exchange, counterpart, effects)
            }
            Reaction.RATE -> if (exchange.status == ExchangeStatus.COMPLETED &&
                exchange.idOf(counterpart) !in raters
            ) {
                val name = exchange.nameOf(counterpart)
                effects.reviews += exchange.review(exchange.idOf(counterpart), name, SIMULATED_RATING, now)
            }
            Reaction.REPLY -> if (!exchange.status.isFinal) exchange.text(counterpart, SIMULATED_REPLY, now)
        }
    }

    private fun StoredExchange.isExpired(now: Long) =
        status == ExchangeStatus.PENDING && now >= createdAt + LIFETIME_MILLIS

    // endregion

    // region Plumbing

    /**
     * Runs [change] on the viewer's exchange [id] (404 for anybody else); a null reply means success. The
     * side effects on listings and reviews are applied after the store is written, then the exchange is
     * answered as it now stands.
     */
    private suspend fun act(
        user: String,
        id: String,
        change: (ExchangesDb, StoredExchange, ExchangeRole, Effects) -> MockReply?,
    ): MockReply {
        val effects = Effects()
        val result = document.update { db ->
            val exchange = db.find(user, id) ?: return@update Failure(notFound())
            change(db, exchange, exchange.roleOf(user)!!, effects)?.let { Failure(it) } ?: Done(exchange.id)
        }
        if (result is Done) apply(effects)
        return finish(user, result, HttpStatusCode.OK)
    }

    private suspend fun finish(user: String, result: Outcome, status: HttpStatusCode): MockReply = when (result) {
        is Done -> {
            val (exchange, blocks) = document.read { db -> db.find(user, result.id) to db.blocks }
            exchange?.let { MockReply.json(status, it.toDto(user, context(listOf(it), blocks))) } ?: notFound()
        }
        is Failure -> result.reply
        else -> notFound()
    }

    private suspend fun reply(user: String, exchange: StoredExchange, blocks: Map<String, List<String>>) =
        MockReply.json(HttpStatusCode.OK, exchange.toDto(user, context(listOf(exchange), blocks)))

    private suspend fun statusesOf(user: String, id: String): Map<String, ListingStatus> {
        val ids = document.read { db -> db.find(user, id)?.listingIds }.orEmpty()
        return listings.find(ids).mapValues { it.value.status }
    }

    private suspend fun apply(effects: Effects) {
        effects.moves.forEach { listings.move(it.ids, it.from, it.to) }
        effects.reviews.forEach { reviews.add(it) }
        if (effects.completed.isNotEmpty()) reviews.recordCompleted(*effects.completed.toTypedArray())
    }

    private suspend fun context(exchanges: List<StoredExchange>, blocks: Map<String, List<String>>) = Context(
        listings = listings.find(exchanges.flatMap { it.listingIds }),
        reputations = reviews.reputations(),
        raters = reviews.ratersOf(exchanges.map { it.id }),
        blocks = blocks,
    )

    private fun notFound() = error(HttpStatusCode.NotFound, ExchangesErrorCodes.NOT_FOUND)

    private fun invalid() = error(HttpStatusCode.UnprocessableEntity, ExchangesErrorCodes.INVALID)

    private fun invalidState() = error(HttpStatusCode.Conflict, ExchangesErrorCodes.INVALID_STATE)

    private fun wrongCode() = error(HttpStatusCode.UnprocessableEntity, ExchangesErrorCodes.WRONG_CODE)

    private fun blocked() = error(HttpStatusCode.Forbidden, ExchangesErrorCodes.BLOCKED)

    private fun alreadyProposed(id: String) =
        MockReply.json(HttpStatusCode.Conflict, ApiError(ExchangesErrorCodes.ALREADY_PROPOSED, resourceId = id))

    private fun error(status: HttpStatusCode, code: String) = MockReply.error(status, code)

    private sealed interface Outcome

    private data class Done(val id: String) : Outcome

    private data class Failure(val reply: MockReply) : Outcome

    private data class Sent(val message: StoredMessage) : Outcome

    private data class Code(val code: ClosingCodeDto) : Outcome

    private class Move(val ids: List<String>, val from: Set<ListingStatus>, val to: ListingStatus)

    private class Effects {
        val moves = mutableListOf<Move>()
        val reviews = mutableListOf<StoredReview>()
        val completed = mutableListOf<String>()
    }

    // endregion

    companion object {
        private const val STORAGE_KEY = "exchanges"
        private const val ID_RADIX = 36
        const val MAX_MESSAGE_LENGTH = 1_000

        /** Ids of the accounts whose side the server plays: the seeded neighbors. */
        const val SIMULATED_PREFIX = "seed-"

        /** What a simulated counterpart answers to the viewer's message. */
        const val SIMULATED_REPLY = "¡Gracias por escribir! Te respondo en un rato."

        private val SIMULATED_RATING = Rating(stars = 5, comment = "Todo salió muy bien.", tags = listOf("Puntual"))
        private val LIFETIME_MILLIS = PROPOSAL_LIFETIME.toMillis()
    }
}

/** Live listing data, reputations, raters and blocks needed to answer exchanges to one viewer. */
private class Context(
    val listings: Map<String, TradedListing>,
    val reputations: Map<String, ReputationDto>,
    val raters: Map<String, Set<String>>,
    val blocks: Map<String, List<String>>,
)

private fun TradedListing.toRef() = StoredListingRef(id, title, cover)

private fun StoredListingRef.toDto(live: TradedListing?) =
    ExchangeListingDto(
        id,
        live?.title ?: title,
        live?.cover ?: cover,
        live?.status?.name,
        live?.district?.takeIf { it.isNotEmpty() },
    )

internal fun StoredMessage.toDto() = MessageDto(id, sentAt, author?.name, text, event?.name, by?.name)

private fun StoredExchange.toDto(user: String, context: Context): ExchangeDto {
    val role = roleOf(user)!!
    val counterpart = counterpartOf(user)
    val raters = context.raters[id].orEmpty()
    return ExchangeDto(
        id = id,
        requested = listing.toDto(context.listings[listing.id]),
        offered = offered.map { it.toDto(context.listings[it.id]) },
        owner = PartyDto(ownerId, ownerName, context.reputations[ownerId] ?: ReputationDto()),
        proposer = PartyDto(proposerId, proposerName, context.reputations[proposerId] ?: ReputationDto()),
        viewerRole = role.name,
        status = status.name,
        createdAt = createdAt,
        updatedAt = updatedAt,
        meeting = meeting?.let { meeting ->
            val point = SAFE_POINTS.first { it.id == meeting.pointId }
            MeetingDto(meeting.id, point, meeting.at, meeting.proposedBy.name, meeting.state.name)
        },
        confirmedBy = confirmedBy.map { it.name },
        viewerRated = user in raters,
        counterpartRated = counterpart in raters,
        completedAt = completedAt,
        blockedByViewer = counterpart in context.blocks[user].orEmpty(),
        blockedByCounterpart = user in context.blocks[counterpart].orEmpty(),
        lastMessage = messages.lastOrNull()?.toDto(),
        unreadCount = messages.count { it.author == role.other && it.sentAt > (readAt[user] ?: Long.MIN_VALUE) },
    )
}
