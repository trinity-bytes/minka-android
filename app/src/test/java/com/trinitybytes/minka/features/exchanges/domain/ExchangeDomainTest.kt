package com.trinitybytes.minka.features.exchanges.domain

import com.trinitybytes.minka.features.items.domain.Reputation
import java.time.Duration
import java.time.Instant
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExchangeDomainTest {
    @Test
    fun `closing codes are MNK-TR- plus four characters without look-alikes (D1)`() {
        val random = Random(7)
        val codes = List(2_000) { ClosingCodes.generate(random) }
        codes.forEach { code ->
            assertTrue(code, Regex("MNK-TR-[A-Z2-9]{4}").matches(code))
            assertTrue(code, code.removePrefix("MNK-TR-").none { it in "0O1IL8B" })
        }
        assertEquals(ClosingCodes.ALPHABET.toSet(), codes.flatMap { it.removePrefix("MNK-TR-").toList() }.toSet())
        assertEquals("MNK-TR-XXXX", ClosingCodes.EXAMPLE)
    }

    @Test
    fun `typed codes are normalized and look-alikes are rejected`() {
        assertEquals("MNK-TR-K2PA", ClosingCodes.normalize("k2pa"))
        assertEquals("MNK-TR-K2PA", ClosingCodes.normalize(" mnk-tr-K2 PA "))
        assertEquals("MNK-TR-K2PA", ClosingCodes.normalize("MNKTRK2PA"))
        assertNull(ClosingCodes.normalize("8K2P"))
        assertNull(ClosingCodes.normalize("K2P"))
        assertNull(ClosingCodes.normalize("MNK-TR-K2PAA"))
    }

    @Test
    fun `a signed code verifies with its key only (D3)`() {
        val key = ClosingTokens.newKey(Random(1))
        val token = ClosingTokens.sign(key, "ex-1", "MNK-TR-K2PA")
        assertTrue(ClosingTokens.verify(key, "ex-1", "MNK-TR-K2PA", token))
        assertFalse(ClosingTokens.verify(key, "ex-2", "MNK-TR-K2PA", token))
        assertFalse(ClosingTokens.verify(key, "ex-1", "MNK-TR-K2PC", token))
        assertFalse(ClosingTokens.verify(ClosingTokens.newKey(Random(2)), "ex-1", "MNK-TR-K2PA", token))
        assertFalse(ClosingTokens.verify("not base64 !", "ex-1", "MNK-TR-K2PA", token))
        val parsed = ClosingCode.parse(ClosingCode("ex-1", "MNK-TR-K2PA", token).payload)
        assertEquals(ClosingCode("ex-1", "MNK-TR-K2PA", token), parsed)
        assertNull(ClosingCode.parse("https://example.com"))
    }

    @Test
    fun `an average needs three revealed reviews (D9)`() {
        assertNull(Reputation.of(listOf(5, 5), exchangeCount = 2).average)
        assertFalse(Reputation.of(listOf(5, 5), exchangeCount = 2).isRated)
        assertEquals(4.0, Reputation.of(listOf(5, 4, 3), exchangeCount = 3).average!!, 0.0)
        assertEquals(3, Reputation.of(listOf(5, 4, 3), exchangeCount = 3).reviewCount)
    }

    @Test
    fun `a review is revealed when both rated or seven days after completion (D9)`() {
        val completed = Instant.parse("2026-11-01T10:00:00Z")
        assertTrue(isReviewRevealed(bothRated = true, completed, completed))
        assertFalse(isReviewRevealed(bothRated = false, completed, completed.plus(Duration.ofDays(7)).minusMillis(1)))
        assertTrue(isReviewRevealed(bothRated = false, completed, completed.plus(Duration.ofDays(7))))
    }

    @Test
    fun `ratings need one to five stars`() {
        assertFalse(Rating(0).isValid)
        assertTrue(Rating(1).isValid)
        assertTrue(Rating(5).isValid)
        assertFalse(Rating(6).isValid)
    }
}
