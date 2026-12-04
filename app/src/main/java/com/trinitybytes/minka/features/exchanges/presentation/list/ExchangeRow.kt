package com.trinitybytes.minka.features.exchanges.presentation.list

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.trinitybytes.minka.R
import com.trinitybytes.minka.core.designsystem.component.MinkaBadge
import com.trinitybytes.minka.core.designsystem.component.MinkaBadgeTone
import com.trinitybytes.minka.core.designsystem.component.MinkaButton
import com.trinitybytes.minka.core.designsystem.component.MinkaButtonStyle
import com.trinitybytes.minka.core.designsystem.motion.LocalReducedMotion
import com.trinitybytes.minka.core.designsystem.motion.minkaPressScale
import com.trinitybytes.minka.core.designsystem.motion.minkaSpatialSpec
import com.trinitybytes.minka.core.designsystem.motion.tabularNumerals
import com.trinitybytes.minka.core.designsystem.theme.MinkaSpacing
import com.trinitybytes.minka.core.designsystem.theme.MinkaTheme
import com.trinitybytes.minka.features.exchanges.domain.Exchange
import com.trinitybytes.minka.features.exchanges.domain.ExchangeRole
import com.trinitybytes.minka.features.exchanges.domain.ExchangeStatus
import com.trinitybytes.minka.features.exchanges.domain.LocalCloseState
import com.trinitybytes.minka.features.exchanges.presentation.components.RowTime
import com.trinitybytes.minka.features.exchanges.presentation.components.TradePair
import com.trinitybytes.minka.features.exchanges.presentation.components.inSentence
import com.trinitybytes.minka.features.exchanges.presentation.components.labelRes
import com.trinitybytes.minka.features.exchanges.presentation.components.sideTitle
import com.trinitybytes.minka.features.exchanges.presentation.components.text
import com.trinitybytes.minka.features.exchanges.presentation.components.tone
import com.trinitybytes.minka.features.exchanges.presentation.components.tradeTitle
import com.trinitybytes.minka.navigation.LocalDetailInPane

/**
 * One exchange of 6.04–6.06 and 6.27: trade photos, the title, the status badge with the counterpart (or what
 * a received proposal is about), and either "Calificar" (tonal, finding 18) or the time and unread count. The
 * whole row opens the thread; no chevron (finding 41). "Calificar" needs a connection (6.23).
 */
@Composable
internal fun ExchangeRow(
    exchange: Exchange,
    time: RowTime,
    filtered: Boolean,
    offline: Boolean,
    onOpen: (Exchange) -> Unit,
    onRate: (Exchange) -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
) {
    val receivedProposal = exchange.status == ExchangeStatus.PENDING && exchange.viewerRole == ExchangeRole.OWNER
    val largeText = LocalDensity.current.fontScale >= 1.5f
    val interaction = remember { MutableInteractionSource() }
    // The list pane of a list-detail never moves on selection; only a row opening a full screen gives press feedback.
    val pressFeedback = if (LocalDetailInPane.current) Modifier else Modifier.minkaPressScale(interaction)
    // The unread badge pops only if it appears while the row is composed, not when the row scrolls in.
    val hadUnread = remember { exchange.unreadCount > 0 }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(pressFeedback)
            .heightIn(min = 72.dp)
            // Expanded list-detail: the row whose thread is open beside the list sits on mint (Figma 6.04).
            .padding(horizontal = MinkaSpacing.s8)
            .clip(MaterialTheme.shapes.large)
            .background(if (selected) MinkaTheme.colors.mint else Color.Transparent)
            .selectable(
                selected = selected,
                interactionSource = interaction,
                indication = LocalIndication.current,
                role = Role.Button,
                onClick = { onOpen(exchange) },
            )
            .padding(horizontal = MinkaSpacing.s8, vertical = MinkaSpacing.s8),
        verticalAlignment = if (largeText) Alignment.Top else Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MinkaSpacing.s12),
    ) {
        TradePair(exchange, ring = if (selected) MinkaTheme.colors.mint else MaterialTheme.colorScheme.background)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(MinkaSpacing.s4)) {
            Text(
                text = if (receivedProposal) {
                    stringResource(R.string.exchanges_row_proposal_from, exchange.counterpart.name)
                } else {
                    tradeTitle(exchange)
                },
                style = MaterialTheme.typography.titleMedium,
                maxLines = if (largeText) Int.MAX_VALUE else 2,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(MinkaSpacing.s8),
                verticalArrangement = Arrangement.spacedBy(MinkaSpacing.s4),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                MinkaBadge(stringResource(exchange.badge.labelRes), tone = exchange.badge.tone)
                // Finding 30: a close confirmed offline waits on this device, or could not be registered.
                when (exchange.localClose) {
                    LocalCloseState.PENDING_SYNC ->
                        MinkaBadge(stringResource(R.string.exchanges_row_pending_send), tone = MinkaBadgeTone.Neutral)
                    LocalCloseState.SYNC_FAILED ->
                        MinkaBadge(stringResource(R.string.exchanges_row_close_failed), tone = MinkaBadgeTone.Error)
                    null -> Unit
                }
                Text(
                    text = when {
                        !receivedProposal -> exchange.counterpart.name
                        filtered -> stringResource(
                            R.string.exchanges_row_offers,
                            inSentence(sideTitle(exchange.offered)),
                        )
                        else -> stringResource(R.string.exchanges_row_for_your, inSentence(exchange.requested.title))
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (largeText) ExchangeRowAction(exchange, time, offline, onRate, stacked = true, popUnread = !hadUnread)
        }
        if (!largeText) ExchangeRowAction(exchange, time, offline, onRate, stacked = false, popUnread = !hadUnread)
    }
}

@Composable
private fun ExchangeRowAction(
    exchange: Exchange,
    time: RowTime,
    offline: Boolean,
    onRate: (Exchange) -> Unit,
    stacked: Boolean,
    popUnread: Boolean,
) {
    if (exchange.canRate) {
        MinkaButton(
            text = stringResource(R.string.exchanges_rate),
            onClick = { onRate(exchange) },
            style = MinkaButtonStyle.Tonal,
            enabled = !offline,
        )
    } else {
        val timestamp: @Composable () -> Unit = {
            Text(
                time.text(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (stacked) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MinkaSpacing.s8),
            ) {
                timestamp()
                if (exchange.unreadCount > 0) UnreadCount(exchange.unreadCount, pop = popUnread)
            }
        } else {
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(MinkaSpacing.s4)) {
                timestamp()
                if (exchange.unreadCount > 0) UnreadCount(exchange.unreadCount, pop = popUnread)
            }
        }
    }
}

/**
 * The unread count: brand disc, read as "2 mensajes sin leer". With [pop] it appears once, scaling from 0.8
 * with a fade (feedback that a message arrived); a change of the number itself does not animate.
 */
@Composable
private fun UnreadCount(count: Int, pop: Boolean) {
    val reducedMotion = LocalReducedMotion.current
    val description = pluralStringResource(R.plurals.exchanges_unread, count, count)
    val enter = remember { Animatable(if (pop && !reducedMotion) 0f else 1f) }
    val spec = minkaSpatialSpec<Float>(fast = true)
    LaunchedEffect(Unit) { if (enter.value < 1f) enter.animateTo(1f, spec) }
    Box(
        Modifier
            .graphicsLayer {
                val p = enter.value
                alpha = p.coerceIn(0f, 1f)
                scaleX = PopStartScale + (1f - PopStartScale) * p
                scaleY = scaleX
            }
            .sizeIn(minWidth = 20.dp, minHeight = 20.dp)
            .background(MinkaTheme.colors.brand, CircleShape)
            .padding(horizontal = 6.dp)
            .clearAndSetSemantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            count.toString(),
            style = MaterialTheme.typography.labelSmall.tabularNumerals(),
            color = MinkaTheme.colors.onBrand,
        )
    }
}

private const val PopStartScale = 0.8f
