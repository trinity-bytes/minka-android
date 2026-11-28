package com.trinitybytes.minka.features.exchanges.presentation.reviews

import com.trinitybytes.minka.features.exchanges.domain.Review
import com.trinitybytes.minka.features.exchanges.domain.Reviews
import com.trinitybytes.minka.features.items.domain.Reputation
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 11.04 and 11.13 (finding 35, D9): what the reviews summary shows. */
class ReviewSummaryTest {
    private fun review(stars: Int) = Review("Lucía M.", stars, null, emptyList(), Instant.EPOCH)

    private fun reviews(vararg stars: Int) =
        Reviews(Reputation.of(stars.toList(), exchangeCount = stars.size), stars.map(::review))

    @Test
    fun `the histogram counts each star from 5 down to 1 and the average matches it (finding 35)`() {
        val summary = ReviewSummary.of(reviews(*IntArray(10) { 5 }, 4, 4))
        assertEquals(listOf(5 to 10, 4 to 2, 3 to 0, 2 to 0, 1 to 0), summary.histogram)
        assertEquals("4,8", summary.average)
        assertEquals(12, summary.count)
    }

    @Test
    fun `under three reviews there is no average (D9)`() {
        val summary = ReviewSummary.of(reviews(5, 4))
        assertNull(summary.average)
        assertEquals(2, summary.count)
    }

    @Test
    fun `no reviews is the empty state of 11_13`() {
        assertTrue(ReviewSummary.of(reviews()).isEmpty)
    }
}
