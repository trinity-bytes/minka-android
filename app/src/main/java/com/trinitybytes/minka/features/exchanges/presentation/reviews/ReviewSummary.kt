package com.trinitybytes.minka.features.exchanges.presentation.reviews

import com.trinitybytes.minka.features.exchanges.domain.MAX_STARS
import com.trinitybytes.minka.features.exchanges.domain.MIN_STARS
import com.trinitybytes.minka.features.exchanges.domain.Reviews
import com.trinitybytes.minka.features.items.presentation.component.formatRating

/**
 * The summary card of 11.04: the average only from three revealed reviews (D9), and how many reviews gave
 * each number of stars, from 5 down to 1, so the average matches the bars (finding 35).
 */
data class ReviewSummary(
    val average: String?,
    val averageValue: Double?,
    val count: Int,
    val histogram: List<Pair<Int, Int>>,
) {
    /** 11.13 "Aún no hay reseñas". */
    val isEmpty: Boolean get() = count == 0

    companion object {
        fun of(reviews: Reviews): ReviewSummary {
            val byStars = reviews.reviews.groupingBy { it.stars }.eachCount()
            val average = reviews.reputation.average
            return ReviewSummary(
                average = average?.let(::formatRating),
                averageValue = average,
                count = reviews.reviews.size,
                histogram = (MAX_STARS downTo MIN_STARS).map { it to (byStars[it] ?: 0) },
            )
        }
    }
}
