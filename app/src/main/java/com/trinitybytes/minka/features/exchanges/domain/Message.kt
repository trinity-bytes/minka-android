package com.trinitybytes.minka.features.exchanges.domain

import java.time.Instant

/** Something that happened to an exchange, shown in the thread as a centered system notice. */
enum class SystemEvent {
    PROPOSED,
    ACCEPTED,

    /** The owner accepted another proposal for the same listing (D4). */
    AUTO_DECLINED,
    REJECTED,
    WITHDRAWN,
    EXPIRED,
    CANCELLED,
    MEETING_PROPOSED,
    MEETING_ACCEPTED,
    MEETING_WITHDRAWN,
    CLOSE_CONFIRMED,
    COMPLETED,
}

/** One entry of a thread. Who wrote it is a side, never an id, so the UI only knows "mine" or "theirs". */
sealed interface Message {
    val id: String
    val sentAt: Instant

    data class Text(
        override val id: String,
        override val sentAt: Instant,
        val author: ExchangeRole,
        val text: String,
    ) : Message

    data class System(
        override val id: String,
        override val sentAt: Instant,
        val event: SystemEvent,
        /** Who caused it, when someone did (null for expiry). */
        val by: ExchangeRole? = null,
    ) : Message
}

/** Delivery of a message the viewer wrote (7.04, finding 19): lives on the device until the server has it. */
enum class DeliveryState {
    SENDING,
    FAILED,
}

/** A message not yet accepted by the server; the chat keeps it client-side and retries it on request. */
data class OutgoingMessage(
    val localId: String,
    val text: String,
    val state: DeliveryState,
)
