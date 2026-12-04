package com.trinitybytes.minka.features.exchanges.domain

import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExchangeActionsTest {
    private val at = Instant.parse("2026-12-05T15:00:00Z")
    private val point = SafePoint("kennedy", "Parque Kennedy", "Miraflores", "Av. Larco 1", "8:00–20:00")

    private fun exchange(
        status: ExchangeStatus,
        role: ExchangeRole = ExchangeRole.OWNER,
        blockedByViewer: Boolean = false,
        blockedByCounterpart: Boolean = false,
        meeting: Meeting? = null,
    ) = Exchange(
        id = "ex",
        requested = ExchangeListing("bike", "Bicicleta", "cover", null),
        offered = emptyList(),
        owner = Party("ana", "Ana Q."),
        proposer = Party("lucia", "Lucía M."),
        viewerRole = role,
        status = status,
        createdAt = at,
        updatedAt = at,
        meeting = meeting,
        blockedByViewer = blockedByViewer,
        blockedByCounterpart = blockedByCounterpart,
    )

    private fun meeting(by: ExchangeRole, state: MeetingState = MeetingState.PROPOSED) =
        Meeting("meet", point, at, by, state)

    @Test fun `only the owner answers a pending proposal that nobody blocked (6_07)`() {
        assertTrue(exchange(ExchangeStatus.PENDING).canAnswer)
        assertFalse(exchange(ExchangeStatus.PENDING, ExchangeRole.PROPOSER).canAnswer)
        assertFalse(exchange(ExchangeStatus.COORDINATING).canAnswer)
        assertFalse(exchange(ExchangeStatus.PENDING, blockedByViewer = true).canAnswer)
        assertFalse(exchange(ExchangeStatus.PENDING, blockedByCounterpart = true).canAnswer)
    }

    @Test fun `only the proposer withdraws a pending proposal that nobody blocked (6_31)`() {
        assertTrue(exchange(ExchangeStatus.PENDING, ExchangeRole.PROPOSER).canWithdraw)
        assertFalse(exchange(ExchangeStatus.PENDING).canWithdraw)
        assertFalse(exchange(ExchangeStatus.COORDINATING, ExchangeRole.PROPOSER).canWithdraw)
        assertFalse(exchange(ExchangeStatus.PENDING, ExchangeRole.PROPOSER, blockedByViewer = true).canWithdraw)
        assertFalse(exchange(ExchangeStatus.PENDING, ExchangeRole.PROPOSER, blockedByCounterpart = true).canWithdraw)
    }

    @Test fun `cancelling is offered from accepted until completed (6_39)`() {
        val offered = ExchangeStatus.entries.filter { exchange(it).canCancel }
        assertEquals(
            listOf(ExchangeStatus.COORDINATING, ExchangeStatus.MEETING_FIXED, ExchangeStatus.CLOSING),
            offered,
        )
    }

    @Test fun `the counterpart's proposed meeting is answered by the viewer, even when it blocked nobody (6_10)`() {
        val theirs = meeting(ExchangeRole.PROPOSER)
        assertTrue(exchange(ExchangeStatus.COORDINATING, meeting = theirs).canAnswerMeeting)
        assertFalse(exchange(ExchangeStatus.COORDINATING, ExchangeRole.PROPOSER, meeting = theirs).canAnswerMeeting)
        assertFalse(exchange(ExchangeStatus.COORDINATING, meeting = theirs.copy(state = MeetingState.ACCEPTED)).canAnswerMeeting)
        assertFalse(exchange(ExchangeStatus.COORDINATING, blockedByViewer = true, meeting = theirs).canAnswerMeeting)
        assertFalse(exchange(ExchangeStatus.MEETING_FIXED, meeting = theirs).canAnswerMeeting)
        assertFalse(exchange(ExchangeStatus.COORDINATING).canAnswerMeeting)
    }

    @Test fun `the viewer's own proposed meeting waits for the counterpart (6_34)`() {
        val mine = meeting(ExchangeRole.OWNER)
        assertTrue(exchange(ExchangeStatus.COORDINATING, meeting = mine).isMeetingWaiting)
        assertFalse(exchange(ExchangeStatus.COORDINATING, ExchangeRole.PROPOSER, meeting = mine).isMeetingWaiting)
        assertFalse(exchange(ExchangeStatus.COORDINATING, meeting = mine.copy(state = MeetingState.WITHDRAWN)).isMeetingWaiting)
        assertFalse(exchange(ExchangeStatus.COORDINATING, blockedByCounterpart = true, meeting = mine).isMeetingWaiting)
        assertFalse(exchange(ExchangeStatus.COORDINATING).isMeetingWaiting)
    }

    @Test fun `the meeting is fixed while meeting-fixed or closing, unless blocked (6_37)`() {
        assertTrue(exchange(ExchangeStatus.MEETING_FIXED).isMeetingFixed)
        assertTrue(exchange(ExchangeStatus.CLOSING).isMeetingFixed)
        assertFalse(exchange(ExchangeStatus.COORDINATING).isMeetingFixed)
        assertFalse(exchange(ExchangeStatus.COMPLETED).isMeetingFixed)
        assertFalse(exchange(ExchangeStatus.MEETING_FIXED, blockedByViewer = true).isMeetingFixed)
    }

    @Test fun `closing is possible only from meeting-fixed or closing, also when blocked`() {
        assertTrue(exchange(ExchangeStatus.MEETING_FIXED).canClose)
        assertTrue(exchange(ExchangeStatus.CLOSING).canClose)
        assertTrue(exchange(ExchangeStatus.MEETING_FIXED, blockedByViewer = true).canClose)
        assertFalse(exchange(ExchangeStatus.COORDINATING).canClose)
        assertFalse(exchange(ExchangeStatus.COMPLETED).canClose)
    }
}
