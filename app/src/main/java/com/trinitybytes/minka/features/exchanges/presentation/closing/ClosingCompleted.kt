package com.trinitybytes.minka.features.exchanges.presentation.closing

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.trinitybytes.minka.R
import com.trinitybytes.minka.core.designsystem.component.MinkaButton
import com.trinitybytes.minka.core.designsystem.component.MinkaButtonSize
import com.trinitybytes.minka.core.designsystem.component.MinkaButtonStyle
import com.trinitybytes.minka.core.designsystem.component.MinkaExpressiveShapes
import com.trinitybytes.minka.core.designsystem.component.MinkaSticker
import com.trinitybytes.minka.core.designsystem.motion.LocalReducedMotion
import com.trinitybytes.minka.core.designsystem.motion.MinkaMotion
import com.trinitybytes.minka.core.designsystem.motion.minkaSpatialSpec
import com.trinitybytes.minka.core.designsystem.theme.MinkaSpacing
import com.trinitybytes.minka.core.designsystem.theme.MinkaTheme
import com.trinitybytes.minka.features.exchanges.domain.Exchange
import com.trinitybytes.minka.features.exchanges.domain.ExchangeListing
import com.trinitybytes.minka.features.exchanges.domain.Meeting
import com.trinitybytes.minka.features.exchanges.presentation.components.PeruLocale
import com.trinitybytes.minka.features.exchanges.presentation.components.sideTitle
import com.trinitybytes.minka.features.exchanges.presentation.components.viewerGets
import com.trinitybytes.minka.features.exchanges.presentation.components.viewerGives
import com.trinitybytes.minka.features.items.presentation.component.ListingPhoto
import kotlinx.coroutines.delay
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** "Entregas: Bicicleta / Recibes: 2 libros", or the past tense of 6.45. */
@Composable
internal fun TradeSummary(exchange: Exchange, past: Boolean) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(MinkaSpacing.s12), verticalArrangement = Arrangement.spacedBy(MinkaSpacing.s12)) {
            SummaryRow(
                exchange.viewerGives,
                stringResource(
                    if (past) R.string.closing_gave else R.string.closing_gives,
                    sideTitle(exchange.viewerGives),
                ),
            )
            SummaryRow(
                exchange.viewerGets,
                stringResource(
                    if (past) R.string.closing_got else R.string.closing_gets,
                    sideTitle(exchange.viewerGets),
                ),
            )
        }
    }
}

@Composable
private fun SummaryRow(side: List<ExchangeListing>, title: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MinkaSpacing.s12)) {
        ListingPhoto(side.first().cover, Modifier.size(48.dp))
        Column {
            Text(title, style = MaterialTheme.typography.titleMedium)
            if (side.size > 1) {
                Text(
                    side.joinToString(" · ") { it.title },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * 6.45, the hero moment (finding 12): what the viewer got on a mint stage with the meeting as a sticker,
 * "¡Trueque completado!" (D11 allows "trueque" in celebration) and "Calificar a Lucía" as the next step.
 */
@Composable
internal fun Completed(exchange: Exchange, name: String, actions: ClosingActions, zone: ZoneId) {
    Page(
        onBack = null,
        bottom = {
            if (!exchange.viewerRated) {
                MinkaButton(
                    stringResource(R.string.closing_rate, name),
                    onClick = actions.onRate,
                    modifier = Modifier.fillMaxWidth(),
                    leadingIcon = Icons.Rounded.Star,
                    size = MinkaButtonSize.Large,
                )
            }
            MinkaButton(
                stringResource(R.string.closing_go_exchanges),
                onClick = actions.onOpenExchanges,
                style = if (exchange.viewerRated) MinkaButtonStyle.Filled else MinkaButtonStyle.Text,
                modifier = if (exchange.viewerRated) Modifier.fillMaxWidth() else Modifier,
                size = if (exchange.viewerRated) MinkaButtonSize.Large else MinkaButtonSize.Medium,
            )
        },
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(StageHeight)
                .background(MinkaTheme.colors.mint, MaterialTheme.shapes.extraLarge),
        ) {
            ListingPhoto(
                exchange.viewerGets.first().cover,
                Modifier
                    .align(Alignment.CenterEnd)
                    .padding(MinkaSpacing.s16)
                    .size(StagePhoto)
                    .clip(MinkaExpressiveShapes.Cookie12),
            )
            // The delight budget of the flow: the check pops once, then the sticker settles into its tilt.
            val settle = rememberSuccessSettle()
            Box(
                Modifier
                    .padding(MinkaSpacing.s16)
                    .size(56.dp)
                    .graphicsLayer {
                        val p = settle.check.value
                        alpha = p.coerceIn(0f, 1f)
                        scaleX = CheckStartScale + (1f - CheckStartScale) * p
                        scaleY = scaleX
                    }
                    .background(MinkaTheme.colors.brand, MinkaExpressiveShapes.Cookie12)
                    .testTag(SuccessCheckTag),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Check, contentDescription = null, tint = MinkaTheme.colors.onBrand)
            }
            exchange.meeting?.let { meeting ->
                MinkaSticker(
                    stickerLine(meeting, zone),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(MinkaSpacing.s16)
                        .graphicsLayer {
                            val p = settle.sticker.value
                            alpha = p.coerceIn(0f, 1f)
                            rotationZ = StickerTilt * p
                        },
                )
            }
        }
        Spacer(Modifier.size(MinkaSpacing.s24))
        Title(stringResource(R.string.closing_completed_title), center = true)
        Spacer(Modifier.size(MinkaSpacing.s8))
        Body(stringResource(R.string.closing_completed_body, name), center = true)
        Spacer(Modifier.size(MinkaSpacing.s24))
        TradeSummary(exchange, past = true)
    }
}

/** Test tag of the success mark of 6.45. */
internal const val SuccessCheckTag = "closing-success-check"

private const val CheckStartScale = 0.8f
private const val StickerTilt = -4f

/** Progress of the two success moments: 0 -> 1 once on arrival; already 1 when motion is reduced. */
private class SuccessSettle(val check: Animatable<Float, AnimationVector1D>, val sticker: Animatable<Float, AnimationVector1D>)

@Composable
private fun rememberSuccessSettle(): SuccessSettle {
    val reduced = LocalReducedMotion.current
    val settle = remember {
        SuccessSettle(Animatable(if (reduced) 1f else 0f), Animatable(if (reduced) 1f else 0f))
    }
    val spec = minkaSpatialSpec<Float>(fast = true)
    LaunchedEffect(Unit) {
        // The page fades in first (fade-through); the pop starts as it becomes visible.
        if (settle.check.value < 1f) {
            delay(PopDelayMs)
            settle.check.animateTo(1f, spec)
        }
    }
    LaunchedEffect(Unit) {
        if (settle.sticker.value < 1f) {
            delay(PopDelayMs + MinkaMotion.StaggerMs * 2)
            settle.sticker.animateTo(1f, spec)
        }
    }
    return settle
}

private const val PopDelayMs = 120L

/** "SÁB 5 DIC · PARQUE KENNEDY": the meeting on the 6.45 sticker. */
private fun stickerLine(meeting: Meeting, zone: ZoneId): String =
    "${StickerDay.format(meeting.at.atZone(zone)).replace(".", "")} · ${meeting.point.name}".uppercase(PeruLocale)

private val StickerDay: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE d MMM", PeruLocale)

private val StageHeight = 220.dp
private val StagePhoto = 176.dp

/** 6.15 and 6.48: one illustration, a title, a body and the way on. */
@Composable
internal fun Outcome(
    icon: ImageVector,
    iconContainer: Color,
    iconTint: Color,
    title: String,
    body: String,
    onBack: (() -> Unit)? = null,
    bottom: @Composable ColumnScope.() -> Unit,
) {
    Page(onBack = onBack, bottom = bottom) {
        Spacer(Modifier.size(MinkaSpacing.s48))
        Hero(icon, iconContainer, iconTint)
        Spacer(Modifier.size(MinkaSpacing.s24))
        Title(title, center = true)
        Spacer(Modifier.size(MinkaSpacing.s12))
        Body(body, center = true)
    }
}
