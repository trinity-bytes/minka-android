package com.trinitybytes.minka.features.exchanges.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.trinitybytes.minka.R
import com.trinitybytes.minka.core.designsystem.component.MinkaAvatar
import com.trinitybytes.minka.core.designsystem.component.MinkaBadge
import com.trinitybytes.minka.core.designsystem.component.initialsOf
import com.trinitybytes.minka.core.designsystem.theme.MinkaSpacing
import com.trinitybytes.minka.features.exchanges.domain.Exchange

/**
 * Figma Exchange thread header (`516:333`, findings 15 and E2): a small app bar with back, the counterpart's
 * avatar and name, the trade as subtitle and [actions] (the overflow menu, T3); under it a pinned compact
 * summary with the trade photos, the status badge and the [ExchangeStepper]. Tapping the summary opens the
 * requested listing. Presence and "Raíz Verificada" are post-MVP and not drawn (D10, scope finding 3).
 * Without [onBack] (a detail pane) the arrow is not drawn. When [compact] (keyboard open, landscape) the summary
 * folds into one row with the stepper as "Paso 2 de 4 · Coordinación" (E2).
 */
@Composable
fun ExchangeThreadHeader(
    exchange: Exchange,
    onOpenListing: (String) -> Unit,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    compact: Boolean = false,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val trade = tradeTitle(exchange)
    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                )
                .heightIn(min = 64.dp)
                .padding(horizontal = MinkaSpacing.s4),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MinkaSpacing.s4),
        ) {
            if (onBack != null) {
                IconButton(onClick = onBack) {
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.action_back),
                    )
                }
            } else {
                Spacer(Modifier.width(MinkaSpacing.s12))
            }
            MinkaAvatar(initialsOf(exchange.counterpart.name))
            Column(Modifier.weight(1f).padding(start = MinkaSpacing.s8)) {
                Text(
                    exchange.counterpart.name,
                    modifier = Modifier.semantics { heading() },
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    trade,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            actions()
        }
        Surface(
            onClick = { onOpenListing(exchange.requested.id) },
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = MinkaSpacing.s16, end = MinkaSpacing.s16, bottom = MinkaSpacing.s8),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            if (compact) {
                FlowRow(
                    Modifier.padding(horizontal = MinkaSpacing.s12, vertical = MinkaSpacing.s8),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(MinkaSpacing.s4),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    TradePair(exchange, ring = MaterialTheme.colorScheme.surfaceContainerLow, size = 32.dp)
                    MinkaBadge(stringResource(exchange.badge.labelRes), tone = exchange.badge.tone)
                    ExchangeStepper(exchange.stepperState(), compact = true)
                }
            } else {
                Column(
                    Modifier.padding(horizontal = MinkaSpacing.s12, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(MinkaSpacing.s8),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        TradePair(exchange, ring = MaterialTheme.colorScheme.surfaceContainerLow, size = 32.dp)
                        MinkaBadge(stringResource(exchange.badge.labelRes), tone = exchange.badge.tone)
                    }
                    ExchangeStepper(exchange.stepperState())
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}
