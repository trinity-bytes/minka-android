package com.trinitybytes.minka.features.exchanges.presentation.list

import com.trinitybytes.minka.features.exchanges.domain.ExchangeGroup
import com.trinitybytes.minka.features.exchanges.domain.ExchangeRole
import com.trinitybytes.minka.features.exchanges.domain.ExchangeStatus
import com.trinitybytes.minka.features.exchanges.presentation.exchange
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExchangesSectionsTest {
    private val toRate = exchange("rate", ExchangeStatus.COMPLETED, ExchangeRole.PROPOSER)
    private val toAnswer = exchange("answer")
    private val coordinating = exchange("coord", ExchangeStatus.COORDINATING)
    private val waiting = exchange("wait", viewerRole = ExchangeRole.PROPOSER, requestedId = "coat")
    private val rejected =
        exchange("rejected", ExchangeStatus.REJECTED, updatedAt = Instant.parse("2026-09-21T10:00:00Z"))
    private val rated = exchange("rated", ExchangeStatus.COMPLETED, viewerRated = true)

    @Test fun `Activos groups by what to do next, in the 6_04 order, without ended ones`() {
        val sections = activeSections(listOf(waiting, rejected, coordinating, toAnswer, toRate, rated))
        assertEquals(
            listOf(ExchangeGroup.TO_RATE, ExchangeGroup.TO_ANSWER, ExchangeGroup.COORDINATING, ExchangeGroup.WAITING),
            sections.map { it.group },
        )
        assertEquals(listOf("rate", "answer", "coord", "wait"), sections.map { it.exchanges.single().id })
    }

    @Test fun `the 6_27 filter keeps only the proposals received for that listing`() {
        val other = exchange("other", requestedId = "lamp")
        val sections = activeSections(listOf(toAnswer, other, waiting), ListingFilter("bike", "Bicicleta"))
        assertEquals(listOf(ExchangeGroup.TO_ANSWER), sections.map { it.group })
        assertEquals(listOf("answer"), sections.single().exchanges.map { it.id })
    }

    @Test fun `Historial lists every ended exchange by month, an unrated one with Calificar`() {
        val months = historyMonths(listOf(toAnswer, rejected, toRate, rated), ZoneOffset.UTC)
        assertEquals(listOf(YearMonth.of(2026, 11), YearMonth.of(2026, 9)), months.map { it.month })
        assertEquals(setOf("rate", "rated"), months.first().exchanges.map { it.id }.toSet())
        assertTrue(toRate.canRate)
        assertFalse(rated.canRate)
        assertFalse(rejected.canRate)
    }
}
