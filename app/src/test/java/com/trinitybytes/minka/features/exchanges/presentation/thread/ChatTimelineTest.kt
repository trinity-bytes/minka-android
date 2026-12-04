package com.trinitybytes.minka.features.exchanges.presentation.thread

import com.trinitybytes.minka.features.exchanges.domain.DeliveryState
import com.trinitybytes.minka.features.exchanges.domain.ExchangeRole
import com.trinitybytes.minka.features.exchanges.domain.Message
import com.trinitybytes.minka.features.exchanges.domain.OutgoingMessage
import com.trinitybytes.minka.features.exchanges.domain.SystemEvent
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

/** 7.01: day separators, "Leído", hidden notices and the messages still on the device. */
class ChatTimelineTest {
    private val lima = ZoneId.of("America/Lima")
    private val owner = ExchangeRole.OWNER

    private fun text(id: String, at: String, author: ExchangeRole) = Message.Text(id, Instant.parse(at), author, id)

    @Test fun `a day separator goes before each local day's first row`() {
        val messages = listOf(
            text("a", "2026-12-04T15:00:00Z", ExchangeRole.PROPOSER),
            // 23:30 in Lima is still the 4th.
            text("b", "2026-12-05T04:30:00Z", owner),
            text("c", "2026-12-05T14:00:00Z", ExchangeRole.PROPOSER),
        )
        val items = chatTimeline(messages, emptyList(), owner, null, lima)
        assertEquals(
            listOf("day-2026-12-04", "a", "b", "day-2026-12-05", "c"),
            items.map { it.key },
        )
        assertEquals(LocalDate.of(2026, 12, 4), (items.first() as ChatItem.Day).day)
        assertEquals(listOf(false, true, false), items.filterIsInstance<ChatItem.Text>().map { it.mine })
    }

    @Test fun `Leído follows the viewer's last message once the counterpart read it`() {
        val messages = listOf(
            text("mine-1", "2026-12-05T14:00:00Z", owner),
            text("theirs", "2026-12-05T14:01:00Z", ExchangeRole.PROPOSER),
            text("mine-2", "2026-12-05T14:02:00Z", owner),
        )
        val read = chatTimeline(messages, emptyList(), owner, Instant.parse("2026-12-05T14:02:00Z"), lima)
        assertEquals(listOf("day-2026-12-05", "mine-1", "theirs", "mine-2", "read"), read.map { it.key })
        val unread = chatTimeline(messages, emptyList(), owner, Instant.parse("2026-12-05T14:01:30Z"), lima)
        assertEquals(listOf("day-2026-12-05", "mine-1", "theirs", "mine-2"), unread.map { it.key })
    }

    @Test fun `the proposal and meeting proposal notices are not repeated in the chat`() {
        val messages = listOf(
            Message.System("p", Instant.parse("2026-12-05T14:00:00Z"), SystemEvent.PROPOSED, ExchangeRole.PROPOSER),
            Message.System("m", Instant.parse("2026-12-05T14:01:00Z"), SystemEvent.MEETING_PROPOSED, owner),
            Message.System("x", Instant.parse("2026-12-05T14:02:00Z"), SystemEvent.EXPIRED),
        )
        assertEquals(listOf("day-2026-12-05", "x"), chatTimeline(messages, emptyList(), owner, null, lima).map { it.key })
    }

    @Test fun `messages on the device come last, in the order they were written`() {
        val outgoing = listOf(
            OutgoingMessage("l1", "uno", DeliveryState.FAILED),
            OutgoingMessage("l2", "dos", DeliveryState.SENDING),
        )
        val items = chatTimeline(listOf(text("a", "2026-12-05T14:00:00Z", owner)), outgoing, owner, null, lima)
        assertEquals(listOf("day-2026-12-05", "a", "out-l1", "out-l2"), items.map { it.key })
    }
}
