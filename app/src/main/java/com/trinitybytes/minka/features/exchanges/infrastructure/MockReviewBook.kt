package com.trinitybytes.minka.features.exchanges.infrastructure

import com.trinitybytes.minka.core.network.MockDocument
import com.trinitybytes.minka.core.network.MockStorage
import com.trinitybytes.minka.features.exchanges.domain.isReviewRevealed
import com.trinitybytes.minka.features.items.domain.Reputation
import com.trinitybytes.minka.features.items.infrastructure.ReputationDto
import com.trinitybytes.minka.features.items.infrastructure.toDto
import java.time.Clock
import java.time.Instant
import kotlinx.serialization.Serializable

/**
 * The reviews and completed-exchange counts of the mock API, kept apart from the exchanges so the items server
 * can read reputations without depending on the exchanges server. A review counts only once revealed (D9).
 */
class MockReviewBook(storage: MockStorage, private val clock: Clock) {
    private val document = MockDocument(storage, STORAGE_KEY, ReviewsDb.serializer()) {
        ReviewsDb(seedReviews(clock.millis()).toMutableList(), seedExchangeCounts().toMutableMap())
    }

    /** Every reputation, by user id (the [com.trinitybytes.minka.features.items.infrastructure.OwnerReputations]). */
    suspend fun reputations(): Map<String, ReputationDto> = document.read { db ->
        val now = Instant.ofEpochMilli(clock.millis())
        val people = db.reviews.map { it.subjectId }.toSet() + db.exchangeCounts.keys
        people.associateWith { db.reputationOf(it, now).toDto() }
    }

    suspend fun reviewsOf(personId: String): ReviewsDto = document.read { db ->
        val now = Instant.ofEpochMilli(clock.millis())
        val revealed = db.reviews.filter { it.subjectId == personId && db.isRevealed(it, now) }
            .sortedByDescending { it.createdAt }
            .map { ReviewDto(it.authorName, it.stars, it.comment, it.tags, it.createdAt) }
        ReviewsDto(db.reputationOf(personId, now).toDto(), revealed)
    }

    /** Who already rated [exchangeId], by user id. */
    suspend fun ratersOf(exchangeIds: Collection<String>): Map<String, Set<String>> = document.read { db ->
        db.reviews.filter { it.exchangeId in exchangeIds }.groupBy { it.exchangeId }
            .mapValues { (_, reviews) -> reviews.map { it.authorId }.toSet() }
    }

    /** Stores a review; false when [StoredReview.authorId] already rated this exchange. */
    suspend fun add(review: StoredReview): Boolean = document.update { db ->
        if (db.reviews.any { it.exchangeId == review.exchangeId && it.authorId == review.authorId }) {
            false
        } else {
            db.reviews.add(review)
            true
        }
    }

    suspend fun recordCompleted(vararg people: String) = document.update { db ->
        people.forEach { db.exchangeCounts[it] = (db.exchangeCounts[it] ?: 0) + 1 }
    }

    private companion object {
        const val STORAGE_KEY = "reviews"
    }
}

@Serializable
data class StoredReview(
    val exchangeId: String,
    val authorId: String,
    val authorName: String,
    val subjectId: String,
    val stars: Int,
    val comment: String? = null,
    val tags: List<String> = emptyList(),
    val createdAt: Long,
    /** When the exchange was completed: the review shows by itself seven days later (D9). */
    val completedAt: Long,
)

@Serializable
internal data class ReviewsDb(
    val reviews: MutableList<StoredReview> = mutableListOf(),
    val exchangeCounts: MutableMap<String, Int> = mutableMapOf(),
) {
    fun isRevealed(review: StoredReview, now: Instant): Boolean {
        val bothRated = reviews.count { it.exchangeId == review.exchangeId } >= 2
        return isReviewRevealed(bothRated, Instant.ofEpochMilli(review.completedAt), now)
    }

    fun reputationOf(personId: String, now: Instant): Reputation = Reputation.of(
        stars = reviews.filter { it.subjectId == personId && isRevealed(it, now) }.map { it.stars },
        exchangeCount = exchangeCounts[personId] ?: 0,
    )
}
