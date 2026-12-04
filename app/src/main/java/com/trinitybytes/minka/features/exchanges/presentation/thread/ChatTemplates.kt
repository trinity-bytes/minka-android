package com.trinitybytes.minka.features.exchanges.presentation.thread

import com.trinitybytes.minka.features.exchanges.domain.Exchange
import com.trinitybytes.minka.features.exchanges.domain.ExchangeStatus
import com.trinitybytes.minka.features.exchanges.domain.MeetingState
import java.time.LocalDate
import java.time.ZoneId

/**
 * The quick templates of 7.02 (finding 32): two open the meeting planner, the rest put a ready text in the
 * draft so it can be edited before sending.
 */
enum class ChatTemplate(val fillsDraft: Boolean) {
    PROPOSE_PLACE(fillsDraft = false),
    PROPOSE_TIME(fillsDraft = false),
    CONFIRM_MEETING(fillsDraft = true),
    CANCEL_MEETING(fillsDraft = true),

    /** "Llego en 10 min": only on the meeting day. */
    ON_MY_WAY(fillsDraft = true),
}

/** At most this many suggestion chips above the composer (finding 32). */
const val MAX_SUGGESTIONS = 2

private fun Exchange.isMeetingDay(today: LocalDate, zone: ZoneId): Boolean =
    meeting?.state == MeetingState.ACCEPTED && meeting.at.atZone(zone).toLocalDate() == today

private val Exchange.meetingFixed: Boolean
    get() = status == ExchangeStatus.MEETING_FIXED || status == ExchangeStatus.CLOSING

/** Everything "+" offers (7.02) for where the exchange stands; empty while pending or read-only. */
fun chatTemplates(exchange: Exchange, today: LocalDate, zone: ZoneId): List<ChatTemplate> = when {
    exchange.isReadOnly -> emptyList()
    exchange.status == ExchangeStatus.COORDINATING -> listOf(ChatTemplate.PROPOSE_PLACE, ChatTemplate.PROPOSE_TIME)
    exchange.meetingFixed -> buildList {
        add(ChatTemplate.PROPOSE_PLACE)
        add(ChatTemplate.PROPOSE_TIME)
        add(ChatTemplate.CONFIRM_MEETING)
        add(ChatTemplate.CANCEL_MEETING)
        if (exchange.isMeetingDay(today, zone)) add(ChatTemplate.ON_MY_WAY)
    }
    else -> emptyList()
}

/**
 * The chips over the composer: the suggestions for the current step only (coordinating: place and time; on the
 * meeting day: "Llego en 10 min"), at most [MAX_SUGGESTIONS], and none while the person types (finding 32).
 */
fun chatSuggestions(exchange: Exchange, today: LocalDate, zone: ZoneId, draft: String): List<ChatTemplate> {
    if (draft.isNotBlank() || exchange.isReadOnly) return emptyList()
    val step = when {
        exchange.status == ExchangeStatus.COORDINATING ->
            listOf(ChatTemplate.PROPOSE_PLACE, ChatTemplate.PROPOSE_TIME)
        exchange.meetingFixed && exchange.isMeetingDay(today, zone) -> listOf(ChatTemplate.ON_MY_WAY)
        else -> emptyList()
    }
    return step.take(MAX_SUGGESTIONS)
}
