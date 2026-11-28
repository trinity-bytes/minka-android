package com.trinitybytes.minka.features.exchanges.presentation.components

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.trinitybytes.minka.features.exchanges.domain.Exchange
import com.trinitybytes.minka.features.items.presentation.component.ListingPhoto

/**
 * The "Trade pair" of the 6.04 rows and the thread summary: what the viewer gives, overlapped by what they
 * get, as two round photos. Decorative: the row's text names the trade.
 */
@Composable
fun TradePair(exchange: Exchange, ring: Color, modifier: Modifier = Modifier, size: Dp = 48.dp) {
    TradePair(exchange.viewerGives.first().cover, exchange.viewerGets.first().cover, ring, modifier, size)
}

/** [TradePair] from the two covers, for screens that only hold a summary (6.03). */
@Composable
fun TradePair(giveCover: String, getCover: String, ring: Color, modifier: Modifier = Modifier, size: Dp = 48.dp) {
    val overlap = size * OVERLAP_RATIO
    Box(modifier.width(size * 2 - overlap)) {
        ListingPhoto(giveCover, Modifier.size(size).clip(CircleShape))
        ListingPhoto(
            getCover,
            Modifier
                .offset(x = size - overlap)
                .size(size)
                .clip(CircleShape)
                .border(2.dp, ring, CircleShape),
        )
    }
}

/** Figma overlaps the 48 dp photos by 19 dp (77 dp wide pair). */
private const val OVERLAP_RATIO = 0.4f
