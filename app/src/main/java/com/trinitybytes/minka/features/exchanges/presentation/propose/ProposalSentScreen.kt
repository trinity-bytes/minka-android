package com.trinitybytes.minka.features.exchanges.presentation.propose

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.trinitybytes.minka.R
import com.trinitybytes.minka.core.designsystem.component.MinkaBadge
import com.trinitybytes.minka.core.designsystem.component.MinkaButton
import com.trinitybytes.minka.core.designsystem.component.MinkaButtonSize
import com.trinitybytes.minka.core.designsystem.component.MinkaButtonStyle
import com.trinitybytes.minka.core.designsystem.component.MinkaExpressiveShapes
import com.trinitybytes.minka.core.designsystem.component.formColumnWidth
import com.trinitybytes.minka.core.designsystem.theme.MinkaSpacing
import com.trinitybytes.minka.core.designsystem.theme.MinkaTheme
import com.trinitybytes.minka.features.exchanges.domain.ExchangeBadge
import com.trinitybytes.minka.features.exchanges.presentation.ProposalSentRoute
import com.trinitybytes.minka.features.exchanges.presentation.components.TradePair
import com.trinitybytes.minka.features.exchanges.presentation.components.labelRes
import com.trinitybytes.minka.features.exchanges.presentation.components.sideTitleOf
import com.trinitybytes.minka.features.exchanges.presentation.components.tone

/**
 * 6.03 Propuesta enviada: the confirmation with the trade and its "Enviada" badge. No push in the MVP, so the copy
 * points to Intercambios (D7). "Ir al intercambio" opens Intercambios with [list, thread].
 */
@Composable
fun ProposalSentScreen(route: ProposalSentRoute, onOpenExchange: () -> Unit, onKeepExploring: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(MinkaSpacing.s16),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).formColumnWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(MinkaSpacing.s16, Alignment.CenterVertically),
        ) {
            Box(
                Modifier.size(HeroSize).background(MinkaTheme.colors.brand, MinkaExpressiveShapes.Cookie12),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.Check,
                    contentDescription = null,
                    modifier = Modifier.size(48.dp),
                    tint = MinkaTheme.colors.onBrand,
                )
            }
            Text(
                stringResource(R.string.propose_sent_title),
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.headlineMedium,
                textAlign = TextAlign.Center,
            )
            Text(
                stringResource(R.string.propose_sent_body, route.ownerName),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            TradeCard(route)
        }
        Spacer(Modifier.size(MinkaSpacing.s16))
        MinkaButton(
            text = stringResource(R.string.propose_sent_open),
            onClick = onOpenExchange,
            modifier = Modifier.formColumnWidth(),
            size = MinkaButtonSize.Large,
        )
        MinkaButton(
            text = stringResource(R.string.propose_sent_keep_exploring),
            onClick = onKeepExploring,
            style = MinkaButtonStyle.Text,
        )
    }
}

private val HeroSize = 160.dp

@Composable
private fun TradeCard(route: ProposalSentRoute) {
    val ring = MaterialTheme.colorScheme.surfaceContainerLow
    Surface(shape = MaterialTheme.shapes.large, color = ring, modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(MinkaSpacing.s12),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MinkaSpacing.s12),
        ) {
            TradePair(route.give.cover, route.get.cover, ring)
            Column(verticalArrangement = Arrangement.spacedBy(MinkaSpacing.s4)) {
                Text(
                    stringResource(
                        R.string.exchanges_trade,
                        sideTitleOf(route.give.titles),
                        sideTitleOf(route.get.titles),
                    ),
                    style = MaterialTheme.typography.titleMedium,
                )
                MinkaBadge(stringResource(ExchangeBadge.SENT.labelRes), tone = ExchangeBadge.SENT.tone)
            }
        }
    }
}
