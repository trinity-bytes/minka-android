package com.trinitybytes.minka.features.exchanges.presentation.components

import com.trinitybytes.minka.core.designsystem.component.MinkaBadgeTone
import com.trinitybytes.minka.features.exchanges.domain.ExchangeBadge
import com.trinitybytes.minka.features.exchanges.domain.ExchangeRole
import com.trinitybytes.minka.features.exchanges.domain.ExchangeStatus
import com.trinitybytes.minka.features.exchanges.presentation.exchange
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Test

class ExchangeUiTest {
    @Test fun `badge tones follow finding 21`() {
        assertEquals(MinkaBadgeTone.Amber, ExchangeBadge.NEW.tone)
        assertEquals(MinkaBadgeTone.Neutral, ExchangeBadge.SENT.tone)
        assertEquals(MinkaBadgeTone.Neutral, ExchangeBadge.COORDINATING.tone)
        assertEquals(MinkaBadgeTone.Brand, ExchangeBadge.MEETING_FIXED.tone)
        assertEquals(MinkaBadgeTone.Brand, ExchangeBadge.COMPLETED.tone)
        assertEquals(MinkaBadgeTone.Error, ExchangeBadge.REJECTED.tone)
        assertEquals(MinkaBadgeTone.Error, ExchangeBadge.CANCELLED.tone)
        assertEquals(MinkaBadgeTone.Neutral, ExchangeBadge.EXPIRED.tone)
        assertEquals(MinkaBadgeTone.Neutral, ExchangeBadge.WITHDRAWN.tone)
    }

    @Test fun `the stepper walks the four steps and is all done once rated`() {
        assertEquals(StepperState(ExchangeStep.PROPOSAL), exchange("a").stepperState())
        assertEquals(
            StepperState(ExchangeStep.COORDINATION),
            exchange("a", ExchangeStatus.MEETING_FIXED).stepperState(),
        )
        assertEquals(StepperState(ExchangeStep.CLOSING), exchange("a", ExchangeStatus.CLOSING).stepperState())
        assertEquals(StepperState(ExchangeStep.RATING), exchange("a", ExchangeStatus.COMPLETED).stepperState())
        assertEquals(
            StepperState(ExchangeStep.RATING, allDone = true),
            exchange("a", ExchangeStatus.COMPLETED, viewerRated = true).stepperState(),
        )
        assertEquals(StepperState(ExchangeStep.PROPOSAL), exchange("a", ExchangeStatus.EXPIRED).stepperState())
    }

    @Test fun `the viewer gives their own side first`() {
        val asOwner = exchange("a")
        assertEquals("bike", asOwner.viewerGives.single().id)
        assertEquals("table-a", asOwner.viewerGets.single().id)
        val asProposer = exchange("b", viewerRole = ExchangeRole.PROPOSER)
        assertEquals("table-b", asProposer.viewerGives.single().id)
        assertEquals("bike", asProposer.viewerGets.single().id)
    }

    @Test fun `row times read as today's time, Ayer, a weekday or a date`() {
        val now = Instant.parse("2026-11-26T15:00:00Z") // Thursday
        val zone = ZoneOffset.UTC
        assertEquals(RowTime.Clock("10:24"), rowTime(Instant.parse("2026-11-26T10:24:00Z"), now, zone))
        assertEquals(RowTime.Yesterday, rowTime(Instant.parse("2026-11-25T23:00:00Z"), now, zone))
        assertEquals(RowTime.Weekday("Lun"), rowTime(Instant.parse("2026-11-23T09:00:00Z"), now, zone))
        assertEquals(RowTime.Date("21 set."), rowTime(Instant.parse("2026-09-21T09:00:00Z"), now, zone))
    }

    @Test fun `months use Peruvian Spanish`() {
        assertEquals("Setiembre", monthTitle(LocalDate.of(2026, 9, 1)))
        assertEquals("7 oct.", shortDate(LocalDate.of(2026, 10, 7)))
    }

    @Test fun `titles read in a sentence keep acronyms`() {
        assertEquals("guitarra criolla", inSentence("Guitarra criolla"))
        assertEquals("TV LED 32", inSentence("TV LED 32"))
    }
}
