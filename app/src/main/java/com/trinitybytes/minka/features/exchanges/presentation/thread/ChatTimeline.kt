package com.trinitybytes.minka.features.exchanges.presentation.thread

import com.trinitybytes.minka.features.exchanges.domain.ExchangeRole
import com.trinitybytes.minka.features.exchanges.domain.Message
import com.trinitybytes.minka.features.exchanges.domain.OutgoingMessage
import com.trinitybytes.minka.features.exchanges.domain.SystemEvent
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** One row of the chat (7.01), oldest first; the list shows them reversed so the newest sits on the composer. */
sealed interface ChatItem {
    /** Stable lazy-list key. */
    val key: String

    /** "Hoy", "Ayer" or a date, before the first message of each day. */
    data class Day(val day: LocalDate) : ChatItem {
        override val key get() = "day-$day"
    }

    data class Text(val message: Message.Text, val mine: Boolean, val localId: String? = null) : ChatItem {
        override val key get() = localId?.let(::outgoingKey) ?: message.id
    }

    /** A centered notice; the acceptance is drawn as the reserved or accepted banner (6.08, 6.29). */
    data class System(val message: Message.System) : ChatItem {
        override val key get() = message.id
    }

    /** "Leído" under the viewer's last message once the counterpart opened the thread after it (finding 5). */
    data object Read : ChatItem {
        override val key get() = "read"
    }

    /** A message on this device only: "Enviando" or "No enviado" (7.04). */
    data class Outgoing(val message: OutgoingMessage) : ChatItem {
        override val key get() = outgoingKey(message.localId)
    }
}

private fun outgoingKey(localId: String) = "out-$localId"

/** Events the thread already shows elsewhere: the offered items (proposal) and the meeting card. */
private val HiddenEvents = setOf(SystemEvent.PROPOSED, SystemEvent.MEETING_PROPOSED)

/**
 * The chat rows for [messages] (oldest first) seen by [viewer] in [zone], followed by the messages still on
 * the device ([outgoing]). Day separators go before each day's first row; "Leído" follows the viewer's last
 * message when [counterpartReadAt] is at or after it.
 */
fun chatTimeline(
    messages: List<Message>,
    outgoing: List<OutgoingMessage>,
    viewer: ExchangeRole,
    counterpartReadAt: Instant?,
    zone: ZoneId,
    localIdsByMessageId: Map<String, String> = emptyMap(),
): List<ChatItem> {
    val visible = messages.filter { it !is Message.System || it.event !in HiddenEvents }
    val lastMine = visible.lastOrNull { it is Message.Text && it.author == viewer }
    val read = lastMine != null && counterpartReadAt != null && !counterpartReadAt.isBefore(lastMine.sentAt)
    val items = mutableListOf<ChatItem>()
    var day: LocalDate? = null
    for (message in visible) {
        val messageDay = message.sentAt.atZone(zone).toLocalDate()
        if (messageDay != day) {
            items += ChatItem.Day(messageDay)
            day = messageDay
        }
        items += when (message) {
            is Message.Text -> ChatItem.Text(message, mine = message.author == viewer, localId = localIdsByMessageId[message.id])
            is Message.System -> ChatItem.System(message)
        }
        if (read && message === lastMine) items += ChatItem.Read
    }
    outgoing.forEach { items += ChatItem.Outgoing(it) }
    return items
}
