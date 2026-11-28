package com.trinitybytes.minka.features.exchanges.domain

import com.trinitybytes.minka.features.items.domain.Reputation
import java.time.Duration
import java.time.Instant

/** How long a review stays hidden when only one of the two rated (D9). */
val REVIEW_REVEAL_DELAY: Duration = Duration.ofDays(7)

const val MIN_STARS = 1
const val MAX_STARS = 5

/** What the viewer sends from 6.17. */
data class Rating(
    val stars: Int,
    val comment: String? = null,
    /** Attribute chips such as "Puntual". */
    val tags: List<String> = emptyList(),
) {
    /** "Elige de 1 a 5 estrellas" (finding 37). */
    val isValid: Boolean get() = stars in MIN_STARS..MAX_STARS
}

/** A revealed review someone received (11.04). */
data class Review(
    val authorName: String,
    val stars: Int,
    val comment: String?,
    val tags: List<String>,
    val createdAt: Instant,
)

/** 11.04: someone's reputation and the reviews already revealed, newest first. */
data class Reviews(
    val reputation: Reputation,
    val reviews: List<Review>,
)

/**
 * D9: a review becomes public when both people rated the exchange, or [REVIEW_REVEAL_DELAY] after it was
 * completed, whichever comes first.
 */
fun isReviewRevealed(bothRated: Boolean, completedAt: Instant, now: Instant): Boolean =
    bothRated || !now.isBefore(completedAt.plus(REVIEW_REVEAL_DELAY))
