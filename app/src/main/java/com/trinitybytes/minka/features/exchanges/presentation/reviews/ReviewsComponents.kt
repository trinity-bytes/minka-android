package com.trinitybytes.minka.features.exchanges.presentation.reviews

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.RateReview
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.trinitybytes.minka.R
import com.trinitybytes.minka.core.designsystem.component.MinkaAvatar
import com.trinitybytes.minka.core.designsystem.component.MinkaExpressiveShapes
import com.trinitybytes.minka.core.designsystem.component.initialsOf
import com.trinitybytes.minka.core.designsystem.theme.MinkaSpacing
import com.trinitybytes.minka.core.designsystem.theme.MinkaTheme
import com.trinitybytes.minka.features.exchanges.domain.MAX_STARS
import com.trinitybytes.minka.features.exchanges.domain.Review
import java.time.Duration
import java.time.Instant

/**
 * A row of five stars, read as "4 de 5" (finding 35). Filled stars use the dark amber role (`tertiary`,
 * 6:1 on white) so they pass 3:1 (E6); empty ones the outline.
 */
@Composable
fun Stars(stars: Int, modifier: Modifier = Modifier, size: Dp = 16.dp) {
    val description = stringResource(R.string.reviews_out_of_five, stars)
    Row(modifier.clearAndSetSemantics { contentDescription = description }) {
        repeat(MAX_STARS) { index ->
            val filled = index < stars
            Icon(
                if (filled) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                contentDescription = null,
                modifier = Modifier.size(size),
                tint = if (filled) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outline,
            )
        }
    }
}

/** 11.04's summary: the expressive average (only from three reviews, D9), the count and the histogram. */
@Composable
fun ReviewsSummaryCard(summary: ReviewSummary, modifier: Modifier = Modifier) {
    Surface(shape = MaterialTheme.shapes.extraLarge, color = MinkaTheme.colors.raised, modifier = modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(MinkaSpacing.s16),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MinkaSpacing.s16),
        ) {
            val average = summary.average
            if (average != null) {
                val description = stringResource(R.string.reviews_average_description, average)
                Box(
                    Modifier
                        .size(96.dp)
                        .background(MinkaTheme.colors.amber, MinkaExpressiveShapes.Cookie12)
                        .clearAndSetSemantics { contentDescription = description },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(average, style = MaterialTheme.typography.headlineMedium, color = MinkaTheme.colors.onAmber)
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(MinkaSpacing.s4)) {
                summary.averageValue?.let { Stars(kotlin.math.round(it).toInt()) }
                Text(
                    pluralStringResource(R.plurals.reviews_count, summary.count, summary.count),
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (average == null) {
                    Text(
                        stringResource(R.string.reviews_no_average),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                summary.histogram.forEach { (stars, count) -> HistogramBar(stars, count, summary.count) }
            }
        }
    }
}

/** One bar: amber on the highest container track (E6), the count as text beside it. */
@Composable
private fun HistogramBar(stars: Int, count: Int, total: Int) {
    val description = pluralStringResource(R.plurals.reviews_bar_description, stars, stars, count)
    Row(
        Modifier.clearAndSetSemantics { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MinkaSpacing.s8),
    ) {
        Text("$stars", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(12.dp))
        Box(
            Modifier
                .weight(1f)
                .height(6.dp)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest, MaterialTheme.shapes.extraSmall),
        ) {
            if (count > 0 && total > 0) {
                Box(
                    Modifier
                        .fillMaxWidth(count.toFloat() / total)
                        .height(6.dp)
                        .background(MaterialTheme.colorScheme.tertiary, MaterialTheme.shapes.extraSmall),
                )
            }
        }
        Text(
            "$count",
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.widthIn(min = 16.dp),
            textAlign = TextAlign.End,
        )
    }
}

/** One revealed review (11.04): author, when, stars with "5 de 5", comment and chips. */
@Composable
fun ReviewCard(review: Review, now: Instant, modifier: Modifier = Modifier) {
    Surface(shape = MaterialTheme.shapes.large, color = MinkaTheme.colors.raised, modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(MinkaSpacing.s16), verticalArrangement = Arrangement.spacedBy(MinkaSpacing.s8)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MinkaSpacing.s12)) {
                MinkaAvatar(initialsOf(review.authorName))
                Column(Modifier.weight(1f)) {
                    Text(review.authorName, style = MaterialTheme.typography.titleSmall)
                    Text(
                        ago(review.createdAt, now),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Stars(review.stars)
                Text(
                    stringResource(R.string.reviews_out_of_five, review.stars),
                    modifier = Modifier.clearAndSetSemantics {},
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            review.comment?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            if (review.tags.isNotEmpty()) {
                Text(
                    review.tags.joinToString(" · "),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

/** 11.13: no reviews yet, and when they arrive. */
@Composable
fun ReviewsEmpty(name: String, modifier: Modifier = Modifier) {
    Surface(shape = MaterialTheme.shapes.extraLarge, color = MinkaTheme.colors.raised, modifier = modifier.fillMaxWidth()) {
        Column(
            Modifier.padding(horizontal = MinkaSpacing.s24, vertical = MinkaSpacing.s32),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(MinkaSpacing.s12),
        ) {
            Box(
                Modifier.size(80.dp).background(MinkaTheme.colors.brand, MinkaExpressiveShapes.Cookie12),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.RateReview, contentDescription = null, tint = MinkaTheme.colors.onBrand)
            }
            Text(
                stringResource(R.string.reviews_empty_title),
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
            )
            Text(
                stringResource(R.string.reviews_empty_body, name),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

private const val DAYS_PER_WEEK = 7L
private const val DAYS_PER_MONTH = 30L

/** "hoy", "ayer", "hace 2 días", "hace 3 semanas", "hace 2 meses". */
@Composable
private fun ago(at: Instant, now: Instant): String {
    val days = Duration.between(at, now).toDays().coerceAtLeast(0)
    return when {
        days == 0L -> stringResource(R.string.reviews_today)
        days == 1L -> stringResource(R.string.reviews_yesterday)
        days < DAYS_PER_WEEK -> pluralStringResource(R.plurals.reviews_days_ago, days.toInt(), days.toInt())
        days < DAYS_PER_MONTH -> (days / DAYS_PER_WEEK).toInt().let {
            pluralStringResource(R.plurals.reviews_weeks_ago, it, it)
        }
        else -> (days / DAYS_PER_MONTH).toInt().let { pluralStringResource(R.plurals.reviews_months_ago, it, it) }
    }
}
