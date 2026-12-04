package com.trinitybytes.minka.features.exchanges.infrastructure

import com.trinitybytes.minka.features.exchanges.domain.ClosingCode
import com.trinitybytes.minka.features.exchanges.domain.Exchange
import com.trinitybytes.minka.features.exchanges.domain.ExchangeListing
import com.trinitybytes.minka.features.exchanges.domain.ExchangeRole
import com.trinitybytes.minka.features.exchanges.domain.ExchangeStatus
import com.trinitybytes.minka.features.exchanges.domain.ExchangeThread
import com.trinitybytes.minka.features.exchanges.domain.Meeting
import com.trinitybytes.minka.features.exchanges.domain.MeetingState
import com.trinitybytes.minka.features.exchanges.domain.Message
import com.trinitybytes.minka.features.exchanges.domain.Party
import com.trinitybytes.minka.features.exchanges.domain.Review
import com.trinitybytes.minka.features.exchanges.domain.Reviews
import com.trinitybytes.minka.features.exchanges.domain.SafePoint
import com.trinitybytes.minka.features.exchanges.domain.SystemEvent
import com.trinitybytes.minka.features.items.domain.ListingStatus
import com.trinitybytes.minka.features.items.infrastructure.ReputationDto
import java.time.Instant
import kotlinx.serialization.Serializable

/**
 * Wire format of the exchanges endpoints, shared by the Ktor adapter, the mock server and the device cache.
 * Enums travel by name and instants as epoch milliseconds; sides travel as roles, never as user ids.
 */

@Serializable
data class PartyDto(val id: String, val name: String, val reputation: ReputationDto = ReputationDto()) {
    fun toDomain() = Party(id, name, reputation.toDomain())
}

@Serializable
data class ExchangeListingDto(
    val id: String,
    val title: String,
    val cover: String,
    val status: String? = null,
    val district: String? = null,
) {
    fun toDomain() = ExchangeListing(id, title, cover, status?.let(ListingStatus::valueOf), district)
}

@Serializable
data class SafePointDto(
    val id: String,
    val name: String,
    val district: String,
    val address: String,
    val hours: String,
    val note: String? = null,
) {
    fun toDomain() = SafePoint(id, name, district, address, hours, note)
}

@Serializable
data class MeetingDto(
    val id: String,
    val point: SafePointDto,
    val at: Long,
    val proposedBy: String,
    val state: String,
) {
    fun toDomain() = Meeting(
        id = id,
        point = point.toDomain(),
        at = Instant.ofEpochMilli(at),
        proposedBy = ExchangeRole.valueOf(proposedBy),
        state = MeetingState.valueOf(state),
    )
}

/** A text message has [author] and [text]; a system notice has [event] and maybe [by]. */
@Serializable
data class MessageDto(
    val id: String,
    val sentAt: Long,
    val author: String? = null,
    val text: String? = null,
    val event: String? = null,
    val by: String? = null,
) {
    fun toDomain(): Message = if (text != null && author != null) {
        Message.Text(id, Instant.ofEpochMilli(sentAt), ExchangeRole.valueOf(author), text)
    } else {
        Message.System(
            id = id,
            sentAt = Instant.ofEpochMilli(sentAt),
            event = SystemEvent.valueOf(requireNotNull(event) { "message $id has neither text nor event" }),
            by = by?.let(ExchangeRole::valueOf),
        )
    }

    fun toTextMessage(): Message.Text = toDomain() as Message.Text
}

@Serializable
data class ExchangeDto(
    val id: String,
    val requested: ExchangeListingDto,
    val offered: List<ExchangeListingDto>,
    val owner: PartyDto,
    val proposer: PartyDto,
    val viewerRole: String,
    val status: String,
    val createdAt: Long,
    val updatedAt: Long,
    val meeting: MeetingDto? = null,
    val confirmedBy: List<String> = emptyList(),
    val viewerRated: Boolean = false,
    val counterpartRated: Boolean = false,
    val completedAt: Long? = null,
    val blockedByViewer: Boolean = false,
    val blockedByCounterpart: Boolean = false,
    val lastMessage: MessageDto? = null,
    val unreadCount: Int = 0,
) {
    fun toDomain() = Exchange(
        id = id,
        requested = requested.toDomain(),
        offered = offered.map(ExchangeListingDto::toDomain),
        owner = owner.toDomain(),
        proposer = proposer.toDomain(),
        viewerRole = ExchangeRole.valueOf(viewerRole),
        status = ExchangeStatus.valueOf(status),
        createdAt = Instant.ofEpochMilli(createdAt),
        updatedAt = Instant.ofEpochMilli(updatedAt),
        meeting = meeting?.toDomain(),
        confirmedBy = confirmedBy.map(ExchangeRole::valueOf).toSet(),
        viewerRated = viewerRated,
        counterpartRated = counterpartRated,
        completedAt = completedAt?.let(Instant::ofEpochMilli),
        blockedByViewer = blockedByViewer,
        blockedByCounterpart = blockedByCounterpart,
        lastMessage = lastMessage?.toDomain(),
        unreadCount = unreadCount,
    )
}

/**
 * One thread. [closingKey] is the per-exchange signing key (D3), sent only to participants of an accepted
 * exchange so their phones can verify a scanned code offline.
 */
@Serializable
data class ThreadDto(
    val exchange: ExchangeDto,
    val messages: List<MessageDto>,
    val counterpartReadAt: Long? = null,
    val closingKey: String? = null,
) {
    fun toDomain() = ExchangeThread(
        exchange = exchange.toDomain(),
        messages = messages.map(MessageDto::toDomain),
        counterpartReadAt = counterpartReadAt?.let(Instant::ofEpochMilli),
    )
}

@Serializable
data class ClosingCodeDto(val exchangeId: String, val code: String, val token: String) {
    fun toDomain() = ClosingCode(exchangeId, code, token)
}

@Serializable
data class ReviewDto(
    val authorName: String,
    val stars: Int,
    val comment: String? = null,
    val tags: List<String> = emptyList(),
    val createdAt: Long,
) {
    fun toDomain() = Review(authorName, stars, comment, tags, Instant.ofEpochMilli(createdAt))
}

@Serializable
data class ReviewsDto(val reputation: ReputationDto, val reviews: List<ReviewDto>) {
    fun toDomain() = Reviews(reputation.toDomain(), reviews.map(ReviewDto::toDomain))
}

@Serializable
data class ProposeRequest(val listingId: String, val offeredIds: List<String>, val message: String? = null)

@Serializable
data class MessageRequest(val text: String)

@Serializable
data class MeetingRequest(val pointId: String, val at: Long)

/** [code] may be null only when the other side already confirmed with it. */
@Serializable
data class ConfirmCloseRequest(val code: String? = null)

@Serializable
data class RatingRequest(val stars: Int, val comment: String? = null, val tags: List<String> = emptyList())

/** A close confirmed offline, kept on the device until the server has it. */
@Serializable
data class PendingCloseDto(val exchangeId: String, val code: String, val attempts: Int = 0, val failed: Boolean = false)

/** Stable `code` values of [com.trinitybytes.minka.core.network.ApiError] for the exchanges endpoints. */
object ExchangesErrorCodes {
    const val UNAUTHORIZED = "unauthorized"
    const val NOT_FOUND = "not_found"
    const val INVALID = "invalid_request"
    const val ALREADY_PROPOSED = "already_proposed"
    const val LISTING_UNAVAILABLE = "listing_unavailable"
    const val INVALID_STATE = "invalid_state"
    const val WRONG_CODE = "wrong_code"
    const val BLOCKED = "blocked"
    const val ALREADY_RATED = "already_rated"
}
