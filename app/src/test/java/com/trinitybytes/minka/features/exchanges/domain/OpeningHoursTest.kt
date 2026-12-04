package com.trinitybytes.minka.features.exchanges.domain

import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The safe points' hours decide which meeting slots 6.35 offers (finding 27). */
class OpeningHoursTest {
    @Test fun `a range opens at its start and closes at its end`() {
        val hours = OpeningHours.parse("8:00–20:00")
        assertEquals(OpeningHours.Daily(LocalTime.of(8, 0), LocalTime.of(20, 0)), hours)
        assertFalse(hours.isOpenAt(LocalTime.of(7, 59)))
        assertTrue(hours.isOpenAt(LocalTime.of(8, 0)))
        assertTrue(hours.isOpenAt(LocalTime.of(19, 30)))
        assertFalse(hours.isOpenAt(LocalTime.of(20, 0)))
    }

    @Test fun `a hyphen works like the en dash`() {
        assertEquals(OpeningHours.Daily(LocalTime.of(6, 0), LocalTime.of(22, 0)), OpeningHours.parse("6:00 - 22:00"))
    }

    @Test fun `24 hours is always open`() {
        val hours = OpeningHours.parse("Abierta 24 h")
        assertEquals(OpeningHours.AlwaysOpen, hours)
        assertTrue(hours.isOpenAt(LocalTime.of(3, 0)))
    }

    @Test fun `text the app cannot read disables nothing`() {
        val hours = OpeningHours.parse("Consultar")
        assertEquals(OpeningHours.Unknown, hours)
        assertTrue(hours.isOpenAt(LocalTime.MIDNIGHT))
        assertEquals(OpeningHours.Unknown, OpeningHours.parse("25:00–26:00"))
    }

    @Test fun `a safe point exposes its parsed hours`() {
        val point = SafePoint("p", "Parque", "Miraflores", "Av. 1", "10:00–22:00")
        assertEquals(OpeningHours.Daily(LocalTime.of(10, 0), LocalTime.of(22, 0)), point.openingHours)
    }
}
