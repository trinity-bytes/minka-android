package com.trinitybytes.minka.features.items.domain

import java.time.Instant

/** What an item can be filed under: the categories of Figma 3.01 and the "Busca:" chips of 5.03. */
enum class Category {
    HOME,
    CLOTHING,
    BOOKS,
    TECHNOLOGY,
    PLANTS,
    SPORTS,
    TOOLS,
    SERVICES,
    ANY,
}

/** "Estado" of an item (Figma 5.01), from best to worst; the search filter reads it as "at least". */
enum class Condition {
    NEW,
    LIKE_NEW,
    GOOD,
    USED,
}

/**
 * Visibility of a published listing: 4.03 and 11.05 pause and resume it; drafts are [SavedDraft]s. An accepted
 * exchange makes it [RESERVED] ("Reservada", 4.02) and a completed one [TRADED] (4.05); only the exchanges
 * service moves a listing into or out of those two.
 */
enum class ListingStatus {
    ACTIVE,
    PAUSED,
    RESERVED,
    TRADED,
}

/**
 * What other people said about someone (D9): [reviewCount] revealed reviews and [exchangeCount] completed
 * exchanges. [average] (1 to 5) only exists from [MIN_REVIEWS_FOR_AVERAGE] reviews; below that the UI reads
 * "Sin reseñas aún" and filters by rating keep the person.
 */
data class Reputation(
    val reviewCount: Int = 0,
    val average: Double? = null,
    val exchangeCount: Int = 0,
) {
    /** Whether an average can be shown and compared. */
    val isRated: Boolean get() = average != null

    companion object {
        const val MIN_REVIEWS_FOR_AVERAGE = 3

        val None = Reputation()

        /** Builds a reputation from the revealed star ratings, hiding the average under three reviews. */
        fun of(stars: List<Int>, exchangeCount: Int): Reputation = Reputation(
            reviewCount = stars.size,
            average = if (stars.size >= MIN_REVIEWS_FOR_AVERAGE) stars.average() else null,
            exchangeCount = exchangeCount,
        )
    }
}

/** The person who published a listing, as 4.01 and 11.02 show them, with their [reputation] (finding 8). */
data class OwnerSummary(
    val id: String,
    val name: String,
    val district: String,
    /** Null when the account has no known creation date; the profile then omits "Miembro desde". */
    val memberSince: Instant? = null,
    val reputation: Reputation = Reputation.None,
)

/**
 * A published listing (Figma 2.02, 4.01, 11.05). Every field the publish flow requires is non-null, unlike
 * the editable [ListingDraft] it came from.
 */
data class Listing(
    val id: String,
    /** First photo, shown on cards and as the large photo of 4.01. */
    val cover: String,
    /** The remaining photos, in gallery order. */
    val morePhotos: List<String>,
    val title: String,
    val category: Category,
    val condition: Condition,
    /** What the owner wants in exchange ("Busca:"); never empty for a published listing. */
    val wants: List<Category>,
    val district: String,
    val status: ListingStatus,
    val owner: OwnerSummary,
    val createdAt: Instant,
    val updatedAt: Instant,
    val description: String? = null,
    /** Estimated value in centavos. */
    val estimatedValue: Long? = null,
    val meetingPoint: String? = null,
    val hideExactLocation: Boolean = true,
    val homeDelivery: Boolean = false,
    /** Approximate distance from the viewer's district; null when it cannot be computed. */
    val distanceKm: Double? = null,
) {
    /** The cover followed by the other photos. */
    val photos: List<String> get() = listOf(cover) + morePhotos
}

/** The public profile of a listing owner (Figma 11.02): who they are and what they offer now. */
data class OwnerProfile(
    val owner: OwnerSummary,
    val activeListings: List<Listing>,
)
