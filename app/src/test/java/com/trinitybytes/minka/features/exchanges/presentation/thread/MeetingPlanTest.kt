package com.trinitybytes.minka.features.exchanges.presentation.thread

import com.trinitybytes.minka.features.exchanges.domain.OpeningHours
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Finding 27: the day chips and the hour slots of 6.35. */
class MeetingPlanTest {
    private val zone = ZoneId.of("America/Lima")

    @Test fun `on a weekday the chips are today, tomorrow and the coming weekend`() {
        // Thursday 3 Dec 2026.
        val days = meetingDays(LocalDate.of(2026, 12, 3))
        assertEquals(listOf(3, 4, 5, 6).map { LocalDate.of(2026, 12, it) }, days)
    }

    @Test fun `when tomorrow is Saturday the next weekend days complete the chips`() {
        // Friday 4 Dec: Hoy, Mañana (sáb 5), dom 6, sáb 12.
        assertEquals(listOf(4, 5, 6, 12).map { LocalDate.of(2026, 12, it) }, meetingDays(LocalDate.of(2026, 12, 4)))
        // Saturday 5 Dec: Hoy, Mañana (dom 6), sáb 12, dom 13.
        assertEquals(listOf(5, 6, 12, 13).map { LocalDate.of(2026, 12, it) }, meetingDays(LocalDate.of(2026, 12, 5)))
    }

    @Test fun `a slot outside the point's hours or already past is not available`() {
        val hours = OpeningHours.Daily(LocalTime.of(10, 0), LocalTime.of(20, 0))
        val now = ZonedDateTime.of(2026, 12, 5, 10, 30, 0, 0, zone)
        val today = now.toLocalDate()
        val tomorrow = today.plusDays(1)
        assertFalse(isMeetingTimeAvailable(tomorrow, LocalTime.of(9, 0), hours, now))
        assertTrue(isMeetingTimeAvailable(tomorrow, LocalTime.of(10, 0), hours, now))
        assertFalse(isMeetingTimeAvailable(today, LocalTime.of(10, 0), hours, now))
        assertTrue(isMeetingTimeAvailable(today, LocalTime.of(16, 0), hours, now))
        assertFalse(isMeetingTimeAvailable(tomorrow, LocalTime.of(20, 0), hours, now))
    }

    @Test fun `the slots are the four of the design`() {
        assertEquals(listOf(9, 10, 11, 16).map { LocalTime.of(it, 0) }, MeetingHourSlots)
    }
}
