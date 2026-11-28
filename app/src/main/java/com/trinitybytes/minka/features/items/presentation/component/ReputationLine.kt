package com.trinitybytes.minka.features.items.presentation.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.trinitybytes.minka.R
import com.trinitybytes.minka.features.items.domain.Reputation
import java.text.NumberFormat
import java.util.Locale

/** The first part of the owner line (finding 8, D9). */
sealed interface RatingPart {
    /** "4,8 de 5": three or more revealed reviews. */
    data class Average(val text: String) : RatingPart

    /** "2 reseñas": some reviews, too few for an average. */
    data class Few(val count: Int) : RatingPart

    /** "Sin reseñas aún". */
    data object None : RatingPart
}

/** The rating part of [reputation]: an average only from three reviews (D9). */
fun ratingPart(reputation: Reputation): RatingPart {
    val average = reputation.average
    return when {
        average != null -> RatingPart.Average(formatRating(average))
        reputation.reviewCount > 0 -> RatingPart.Few(reputation.reviewCount)
        else -> RatingPart.None
    }
}

/** 4.83 is "4,8": one decimal with the comma Figma uses (CLDR es-PE would give a point). */
fun formatRating(average: Double): String {
    val format = NumberFormat.getNumberInstance(Locale.forLanguageTag("es"))
    format.minimumFractionDigits = 1
    format.maximumFractionDigits = 1
    return format.format(average)
}

/**
 * "4,8 de 5 · 23 intercambios", "2 reseñas · 5 intercambios" or "Sin reseñas aún" (4.01, 4.02, 11.02); the
 * exchanges count is left out at zero. "intercambio" in functional copy (D11).
 */
@Composable
fun reputationLine(reputation: Reputation): String {
    val rating = when (val part = ratingPart(reputation)) {
        is RatingPart.Average -> stringResource(R.string.reputation_average, part.text)
        is RatingPart.Few -> pluralStringResource(R.plurals.reputation_reviews, part.count, part.count)
        RatingPart.None -> stringResource(R.string.reputation_none)
    }
    val count = reputation.exchangeCount
    if (count <= 0) return rating
    return "$rating · ${pluralStringResource(R.plurals.reputation_exchanges, count, count)}"
}
