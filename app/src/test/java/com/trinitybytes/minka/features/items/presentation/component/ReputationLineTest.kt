package com.trinitybytes.minka.features.items.presentation.component

import com.trinitybytes.minka.features.items.domain.Reputation
import org.junit.Assert.assertEquals
import org.junit.Test

class ReputationLineTest {
    @Test fun `three or more reviews show the average with a Spanish comma`() {
        assertEquals(RatingPart.Average("4,8"), ratingPart(Reputation.of(listOf(5, 5, 5, 4, 5), exchangeCount = 23)))
        assertEquals("4,0", formatRating(4.0))
        assertEquals("4,8", formatRating(4.83))
    }

    @Test fun `fewer than three reviews show the count, none read Sin resenas aun`() {
        assertEquals(RatingPart.Few(2), ratingPart(Reputation.of(listOf(5, 4), exchangeCount = 2)))
        assertEquals(RatingPart.None, ratingPart(Reputation.None))
    }
}
