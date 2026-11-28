package com.trinitybytes.minka.features.exchanges.presentation.thread

import com.trinitybytes.minka.features.exchanges.domain.ExchangeRole
import com.trinitybytes.minka.features.exchanges.domain.ExchangeStatus
import com.trinitybytes.minka.features.exchanges.domain.Meeting
import com.trinitybytes.minka.features.exchanges.domain.MeetingState
import com.trinitybytes.minka.features.exchanges.domain.SafePoint
import com.trinitybytes.minka.features.exchanges.presentation.exchange
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Finding 32: "+" is the way in to the templates; at most two step chips, hidden while typing. */
class ChatTemplatesTest {
    private val zone = ZoneId.of("America/Lima")
    private val today = LocalDate.of(2026, 12, 5)
    private val point = SafePoint("kennedy", "Parque Kennedy", "Miraflores", "Av. Larco 1", "8:00–20:00")

    private fun fixed(on: String) = exchange("ex", ExchangeStatus.MEETING_FIXED).copy(
        meeting = Meeting("m", point, Instant.parse(on), ExchangeRole.OWNER, MeetingState.ACCEPTED),
    )

    @Test fun `while coordinating the chips propose a place and a time`() {
        val coordinating = exchange("ex", ExchangeStatus.COORDINATING)
        val chips = chatSuggestions(coordinating, today, zone, draft = "")
        assertEquals(listOf(ChatTemplate.PROPOSE_PLACE, ChatTemplate.PROPOSE_TIME), chips)
        assertEquals(chips, chatTemplates(coordinating, today, zone))
    }

    @Test fun `the chips hide while the person types`() {
        val coordinating = exchange("ex", ExchangeStatus.COORDINATING)
        assertEquals(emptyList<ChatTemplate>(), chatSuggestions(coordinating, today, zone, draft = "Hola"))
        assertEquals(2, chatSuggestions(coordinating, today, zone, draft = "   ").size)
    }

    @Test fun `Llego en 10 min shows only on the meeting day`() {
        // 10:00 in Lima on the 5th.
        val meetingDay = fixed("2026-12-05T15:00:00Z")
        assertEquals(listOf(ChatTemplate.ON_MY_WAY), chatSuggestions(meetingDay, today, zone, ""))
        assertTrue(ChatTemplate.ON_MY_WAY in chatTemplates(meetingDay, today, zone))
        val later = fixed("2026-12-06T15:00:00Z")
        assertEquals(emptyList<ChatTemplate>(), chatSuggestions(later, today, zone, ""))
        assertEquals(
            listOf(
                ChatTemplate.PROPOSE_PLACE,
                ChatTemplate.PROPOSE_TIME,
                ChatTemplate.CONFIRM_MEETING,
                ChatTemplate.CANCEL_MEETING,
            ),
            chatTemplates(later, today, zone),
        )
    }

    @Test fun `a pending, ended or blocked exchange offers no templates nor chips`() {
        val cases = listOf(
            exchange("ex"),
            exchange("ex", ExchangeStatus.CANCELLED),
            exchange("ex", ExchangeStatus.COORDINATING).copy(blockedByViewer = true),
        )
        cases.forEach {
            assertEquals(emptyList<ChatTemplate>(), chatTemplates(it, today, zone))
            assertEquals(emptyList<ChatTemplate>(), chatSuggestions(it, today, zone, ""))
        }
    }

    @Test fun `there are never more than two chips`() {
        val all = ExchangeStatus.entries.map { exchange("ex", it) } + fixed("2026-12-05T15:00:00Z")
        assertTrue(all.all { chatSuggestions(it, today, zone, "").size <= MAX_SUGGESTIONS })
    }
}
