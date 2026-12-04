package com.trinitybytes.minka.features.exchanges.infrastructure

import com.trinitybytes.minka.features.exchanges.domain.ExchangeRole
import com.trinitybytes.minka.features.exchanges.domain.ExchangeStatus
import com.trinitybytes.minka.features.exchanges.domain.MeetingState
import com.trinitybytes.minka.features.exchanges.domain.SystemEvent
import kotlinx.serialization.Serializable

/** The listing data an exchange keeps from when it was proposed, in case the listing is deleted later. */
@Serializable
internal data class StoredListingRef(val id: String, val title: String, val cover: String)

@Serializable
internal data class StoredMeeting(
    val id: String,
    val pointId: String,
    val at: Long,
    val proposedBy: ExchangeRole,
    var state: MeetingState,
)

@Serializable
internal data class StoredMessage(
    val id: String,
    val sentAt: Long,
    val author: ExchangeRole? = null,
    val text: String? = null,
    val event: SystemEvent? = null,
    val by: ExchangeRole? = null,
)

/** What a simulated counterpart does on the viewer's next request (see [MockExchangesServer]). */
@Serializable
internal enum class Reaction { ACCEPT_PROPOSAL, ACCEPT_MEETING, CONFIRM_CLOSE, RATE, REPLY }

/** An exchange as the mock server keeps it. The [code] and [key] never leave the server except to participants. */
@Serializable
internal data class StoredExchange(
    val id: String,
    val listing: StoredListingRef,
    val offered: List<StoredListingRef>,
    val ownerId: String,
    val ownerName: String,
    val proposerId: String,
    val proposerName: String,
    var status: ExchangeStatus,
    val createdAt: Long,
    var updatedAt: Long,
    val code: String,
    val key: String,
    var completedAt: Long? = null,
    var meeting: StoredMeeting? = null,
    val confirmedBy: MutableList<ExchangeRole> = mutableListOf(),
    val messages: MutableList<StoredMessage> = mutableListOf(),
    val reactions: MutableList<Reaction> = mutableListOf(),
    /** When each participant last opened the thread. */
    val readAt: MutableMap<String, Long> = mutableMapOf(),
) {
    val listingIds: List<String> get() = listOf(listing.id) + offered.map { it.id }

    fun roleOf(user: String): ExchangeRole? = when (user) {
        ownerId -> ExchangeRole.OWNER
        proposerId -> ExchangeRole.PROPOSER
        else -> null
    }

    fun idOf(role: ExchangeRole): String = if (role == ExchangeRole.OWNER) ownerId else proposerId

    fun nameOf(role: ExchangeRole): String = if (role == ExchangeRole.OWNER) ownerName else proposerName

    fun counterpartOf(user: String): String = if (user == ownerId) proposerId else ownerId

    fun event(event: SystemEvent, by: ExchangeRole?, at: Long) {
        messages.add(StoredMessage(id = "$id-m${messages.size + 1}", sentAt = at, event = event, by = by))
        updatedAt = at
    }

    fun text(author: ExchangeRole, text: String, at: Long): StoredMessage {
        val message = StoredMessage(id = "$id-m${messages.size + 1}", sentAt = at, author = author, text = text)
        messages.add(message)
        updatedAt = at
        return message
    }
}

@Serializable
internal data class ExchangesDb(
    val exchanges: MutableList<StoredExchange> = mutableListOf(),
    /** Who each user blocked. */
    val blocks: MutableMap<String, MutableList<String>> = mutableMapOf(),
) {
    fun of(user: String): List<StoredExchange> = exchanges.filter { it.roleOf(user) != null }

    fun find(user: String, id: String): StoredExchange? = exchanges.find { it.id == id && it.roleOf(user) != null }

    fun blockedBetween(a: String, b: String): Boolean =
        b in blocks[a].orEmpty() || a in blocks[b].orEmpty()
}
