package com.trinitybytes.minka.features.items.domain

/** Orders of the results (Figma 3.02). */
enum class SearchSort {
    NEAREST,
    NEWEST,

    /** "Mejor calificado": highest owner average first; unrated owners after every rated one (D9). */
    BEST_RATED,
}

/** What the search screen asks for (Figma 3.02–3.05). Blank text and null filters match everything. */
data class SearchQuery(
    val text: String = "",
    val category: Category? = null,
    /** Matches items in this condition or better. */
    val condition: Condition? = null,
    /** Largest distance, in kilometers, from the viewer's district. */
    val distanceKm: Double? = null,
    val sort: SearchSort = SearchSort.NEAREST,
    /**
     * "Reputación mínima" (3.07): owners whose average is below it are left out. Owners without an average
     * (fewer than three reviews) stay in the results (D9).
     */
    val minRating: Double? = null,
)

/** The two shelves of Inicio (Figma 2.01, 2.02). */
data class Feed(
    /** Active listings of other people, nearest first. */
    val nearby: List<Listing>,
    /** Active listings in the categories the viewer chose as interests, newest first. */
    val byInterest: List<Listing>,
)

/** A title that matches the typed text, with what the viewer needs to pick it (Figma 3.02). */
data class SearchSuggestion(
    val title: String,
    val category: Category?,
    /** Active listings near the viewer whose title contains [title]. */
    val nearbyCount: Int,
)
