package com.trinitybytes.minka.features.exchanges.presentation.thread

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material.icons.rounded.WavingHand
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.trinitybytes.minka.R
import com.trinitybytes.minka.core.designsystem.component.MinkaBadge
import com.trinitybytes.minka.core.designsystem.motion.LocalReducedMotion
import com.trinitybytes.minka.core.designsystem.motion.MinkaMotion
import com.trinitybytes.minka.core.designsystem.motion.minkaEffectsSpec
import com.trinitybytes.minka.core.designsystem.theme.MinkaShapes
import com.trinitybytes.minka.core.designsystem.theme.MinkaSpacing
import com.trinitybytes.minka.core.designsystem.theme.MinkaTheme
import com.trinitybytes.minka.features.exchanges.domain.DeliveryState
import com.trinitybytes.minka.features.exchanges.domain.Exchange
import com.trinitybytes.minka.features.exchanges.domain.ExchangeRole
import com.trinitybytes.minka.features.exchanges.domain.ExchangeStatus
import com.trinitybytes.minka.features.exchanges.domain.Message
import com.trinitybytes.minka.features.exchanges.domain.OutgoingMessage
import com.trinitybytes.minka.features.exchanges.domain.SystemEvent
import com.trinitybytes.minka.features.exchanges.presentation.components.PeruLocale
import com.trinitybytes.minka.features.exchanges.presentation.components.firstName
import com.trinitybytes.minka.features.exchanges.presentation.components.inSentence
import com.trinitybytes.minka.features.exchanges.presentation.components.viewerGives
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val BubbleMaxWidth = 296.dp
private val BubbleShape = RoundedCornerShape(20.dp)
private val ClockFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("H:mm", PeruLocale)
private val DayFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE d MMM", PeruLocale)

fun clockText(at: Instant, zone: ZoneId): String = ClockFormat.format(at.atZone(zone))

/** "Hoy", "Ayer" or "sáb 5 dic" (7.01). */
@Composable
fun dayText(day: LocalDate, today: LocalDate): String = when (day) {
    today -> stringResource(R.string.thread_today)
    today.minusDays(1) -> stringResource(R.string.thread_yesterday)
    else -> DayFormat.format(day).replace(".", "").replaceFirstChar { it.titlecase(PeruLocale) }
}

/** A centered pill: day separators and system notices. */
@Composable
fun CenterPill(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    container: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    content: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    Box(modifier.fillMaxWidth().padding(horizontal = MinkaSpacing.s16), contentAlignment = Alignment.Center) {
        Row(
            Modifier
                .background(container, MinkaShapes.full)
                .padding(horizontal = MinkaSpacing.s12, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (icon != null) Icon(icon, contentDescription = null, Modifier.size(16.dp), tint = content)
            Text(text, style = MaterialTheme.typography.labelMedium, color = content, textAlign = TextAlign.Center)
        }
    }
}

/** A text message: mine on the brand container at the end, theirs on the raised card at the start (7.01). */
@Composable
fun TextBubble(
    message: Message.Text,
    mine: Boolean,
    counterpart: String,
    zone: ZoneId,
    modifier: Modifier = Modifier,
    enter: Boolean = false,
) {
    val time = clockText(message.sentAt, zone)
    val description = if (mine) {
        stringResource(R.string.thread_message_mine, time, message.text)
    } else {
        stringResource(R.string.thread_message_theirs, counterpart, time, message.text)
    }
    BubbleFrame(mine, modifier, enter) {
        BubbleBody(
            text = message.text,
            time = time,
            mine = mine,
            modifier = Modifier.clearAndSetSemantics { contentDescription = description },
        )
    }
}

/**
 * A message on this device (7.04, finding 19): at full opacity; sending shows a clock, failed an error outline,
 * an error icon and "No enviado…", and tapping it opens "Reintentar" / "Eliminar" (7.06).
 */
@Composable
fun OutgoingBubble(
    message: OutgoingMessage,
    onRetry: (String) -> Unit,
    onDelete: (String) -> Unit,
    modifier: Modifier = Modifier,
    enter: Boolean = false,
) {
    val failed = message.state == DeliveryState.FAILED
    val scheme = MaterialTheme.colorScheme
    var options by remember { mutableStateOf(false) }
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
        BubbleFrame(mine = true, enter = enter) {
            Box {
                Surface(
                    onClick = { options = true },
                    enabled = failed,
                    shape = BubbleShape,
                    color = scheme.primaryContainer,
                    contentColor = scheme.onPrimaryContainer,
                    border = if (failed) BorderStroke(2.dp, scheme.error) else null,
                ) {
                    Text(
                        message.text,
                        modifier = Modifier.padding(horizontal = MinkaSpacing.s16, vertical = MinkaSpacing.s12),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
                DropdownMenu(expanded = options, onDismissRequest = { options = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.thread_failed_retry)) },
                        leadingIcon = { Icon(Icons.Rounded.Refresh, contentDescription = null) },
                        onClick = {
                            options = false
                            onRetry(message.localId)
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.thread_failed_delete)) },
                        leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = null) },
                        onClick = {
                            options = false
                            onDelete(message.localId)
                        },
                    )
                }
            }
        }
        // Sending -> failed swaps the icon and the line: a short cross-fade, never a jump.
        Crossfade(
            targetState = failed,
            animationSpec = minkaEffectsSpec(),
            label = "deliveryStatus",
        ) { isFailed ->
            MetaLine(
                icon = if (isFailed) Icons.Rounded.ErrorOutline else Icons.Rounded.Schedule,
                text = stringResource(if (isFailed) R.string.thread_failed else R.string.thread_sending),
                tint = if (isFailed) scheme.error else scheme.onSurfaceVariant,
            )
        }
    }
}

/** "Leído" under the viewer's last message (finding 5). */
@Composable
fun ReadMarker() {
    Box(Modifier.fillMaxWidth()) {
        MetaLine(
            icon = Icons.Rounded.DoneAll,
            text = stringResource(R.string.thread_read),
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.align(Alignment.CenterEnd),
        )
    }
}

@Composable
private fun MetaLine(icon: ImageVector, text: String, tint: Color, modifier: Modifier = Modifier) {
    Row(
        modifier.padding(horizontal = MinkaSpacing.s16, vertical = MinkaSpacing.s4),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MinkaSpacing.s4),
    ) {
        Icon(icon, contentDescription = null, Modifier.size(16.dp), tint = tint)
        Text(text, style = MaterialTheme.typography.labelSmall, color = tint)
    }
}

@Composable
private fun BubbleFrame(mine: Boolean, modifier: Modifier = Modifier, enter: Boolean = false, content: @Composable () -> Unit) {
    Box(modifier.fillMaxWidth().padding(horizontal = MinkaSpacing.s16)) {
        Box(
            Modifier
                .align(if (mine) Alignment.CenterEnd else Alignment.CenterStart)
                .widthIn(max = BubbleMaxWidth)
                .bubbleEnter(enter, mine),
        ) {
            content()
        }
    }
}

/**
 * The newest message arrives from its sender's side: it fades in, rises 8 dp and scales up from 0.96 around the
 * bottom corner nearest its sender (end for mine, start for theirs). It is draw-only and runs once, when
 * [enabled] on arrival; scrolled-in history and reduced motion draw settled. Text stays still: no overshoot.
 */
private fun Modifier.bubbleEnter(enabled: Boolean, mine: Boolean): Modifier = composed {
    val play = enabled && !LocalReducedMotion.current
    val progress = remember { Animatable(if (play) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (progress.value < 1f) progress.animateTo(1f, tween(BubbleEnterMs, easing = MinkaMotion.EaseOut))
    }
    graphicsLayer {
        val p = progress.value
        alpha = p
        translationY = (1f - p) * BubbleRise.toPx()
        scaleX = BubbleStartScale + (1f - BubbleStartScale) * p
        scaleY = scaleX
        transformOrigin = TransformOrigin(if (mine) 1f else 0f, 1f)
    }
}

/** A thread is read all day: the enter stays well under the 220 ms of a screen. */
private const val BubbleEnterMs = 150
private const val BubbleStartScale = 0.96f
private val BubbleRise = 8.dp

@Composable
private fun BubbleBody(text: String, time: String, mine: Boolean, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier
            .background(if (mine) scheme.primaryContainer else MinkaTheme.colors.raised, BubbleShape)
            .padding(start = MinkaSpacing.s16, end = MinkaSpacing.s16, top = MinkaSpacing.s12, bottom = MinkaSpacing.s8),
    ) {
        Text(
            text,
            style = MaterialTheme.typography.bodyLarge,
            color = if (mine) scheme.onPrimaryContainer else scheme.onSurface,
        )
        Text(
            time,
            modifier = Modifier.align(if (mine) Alignment.End else Alignment.Start),
            style = MaterialTheme.typography.labelSmall,
            color = if (mine) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
        )
    }
}

/**
 * A system notice. The acceptance is a banner: the owner's "Tu bicicleta quedó Reservada" (6.08) or the
 * proposer's "Lucía aceptó tu propuesta" (6.29); endings use the error tone (finding 21).
 */
@Composable
fun SystemNotice(message: Message.System, exchange: Exchange) {
    val name = firstName(exchange.counterpart.name)
    val mine = message.by == exchange.viewerRole
    val scheme = MaterialTheme.colorScheme
    if (message.event == SystemEvent.ACCEPTED) {
        if (exchange.viewerRole == ExchangeRole.OWNER) {
            Banner(
                icon = Icons.Rounded.Bookmark,
                title = stringResource(R.string.thread_reserved_title, inSentence(exchange.requested.title)),
                body = stringResource(R.string.thread_reserved_body),
                container = scheme.tertiaryContainer,
                content = scheme.onTertiaryContainer,
            )
        } else {
            Banner(
                icon = Icons.Rounded.Handshake,
                title = stringResource(R.string.event_accepted_theirs, name),
                body = stringResource(R.string.thread_accepted_body),
                container = MinkaTheme.colors.mint,
                content = scheme.onSurface,
            )
        }
        return
    }
    val notice = systemText(message.event, mine, name, exchange.viewerRole) ?: return
    if (notice.error) {
        CenterPill(notice.text, icon = Icons.Rounded.Cancel, container = scheme.errorContainer, content = scheme.onErrorContainer)
    } else {
        CenterPill(notice.text, icon = notice.icon)
    }
}

private data class Notice(val text: String, val error: Boolean = false, val icon: ImageVector? = null)

@Composable
private fun systemText(event: SystemEvent, mine: Boolean, name: String, viewer: ExchangeRole): Notice? = when (event) {
    SystemEvent.PROPOSED, SystemEvent.MEETING_PROPOSED, SystemEvent.ACCEPTED -> null
    SystemEvent.AUTO_DECLINED -> Notice(stringResource(R.string.event_auto_declined, name), error = true)
    SystemEvent.REJECTED -> Notice(
        if (mine) stringResource(R.string.event_rejected_mine) else stringResource(R.string.event_rejected_theirs, name),
        error = true,
    )
    SystemEvent.WITHDRAWN -> Notice(
        if (mine) stringResource(R.string.event_withdrawn_mine) else stringResource(R.string.event_withdrawn_theirs, name),
        icon = Icons.Rounded.Undo,
    )
    SystemEvent.EXPIRED -> Notice(
        if (viewer == ExchangeRole.PROPOSER) {
            stringResource(R.string.event_expired_proposer, name)
        } else {
            stringResource(R.string.event_expired_owner)
        },
        icon = Icons.Rounded.Schedule,
    )
    SystemEvent.CANCELLED -> Notice(
        if (mine) stringResource(R.string.event_cancelled_mine) else stringResource(R.string.event_cancelled_theirs, name),
        error = true,
    )
    SystemEvent.MEETING_ACCEPTED -> Notice(
        if (mine) {
            stringResource(R.string.event_meeting_accepted_mine)
        } else {
            stringResource(R.string.event_meeting_accepted_theirs, name)
        },
        icon = Icons.Rounded.EventAvailable,
    )
    SystemEvent.MEETING_WITHDRAWN -> Notice(
        if (mine) {
            stringResource(R.string.event_meeting_withdrawn_mine)
        } else {
            stringResource(R.string.event_meeting_withdrawn_theirs, name)
        },
    )
    SystemEvent.CLOSE_CONFIRMED -> Notice(
        if (mine) {
            stringResource(R.string.event_close_confirmed_mine)
        } else {
            stringResource(R.string.event_close_confirmed_theirs, name)
        },
    )
    SystemEvent.COMPLETED -> Notice(stringResource(R.string.event_completed))
}

@Composable
private fun Banner(icon: ImageVector, title: String, body: String, container: Color, content: Color) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = MinkaSpacing.s16)
            .background(container, MaterialTheme.shapes.large)
            .padding(MinkaSpacing.s16)
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(MinkaSpacing.s12),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = content)
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = content)
            Text(body, style = MaterialTheme.typography.bodySmall, color = content)
        }
    }
}

/**
 * After an ending, what happened to the viewer's listings: 6.30/6.33 "Tus publicaciones ofrecidas siguen
 * Activas.", 6.16 "Tu bicicleta volvió a estar Activa." with the "Activa" badge.
 */
@Composable
fun ListingsNote(exchange: Exchange) {
    val gives = exchange.viewerGives
    val text = when {
        exchange.viewerRole == ExchangeRole.PROPOSER &&
            exchange.status != ExchangeStatus.CANCELLED ->
            stringResource(R.string.thread_offered_still_active)
        gives.size == 1 -> stringResource(R.string.thread_listing_active_again, inSentence(gives.single().title))
        else -> stringResource(R.string.thread_listings_active_again)
    }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = MinkaSpacing.s16, vertical = MinkaSpacing.s4),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MinkaSpacing.s8),
    ) {
        Icon(Icons.Rounded.Info, contentDescription = null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            text,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (exchange.status == ExchangeStatus.CANCELLED) {
            MinkaBadge(stringResource(R.string.thread_badge_active))
        }
    }
}

/** 7.03: no messages yet: a greeting suggestion and the safety promise. */
@Composable
fun EmptyChat(counterpart: String, meetingOnTheTable: Boolean = false, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().padding(MinkaSpacing.s24),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(MinkaSpacing.s12),
    ) {
        Box(
            Modifier.size(72.dp).background(MaterialTheme.colorScheme.tertiaryContainer, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Rounded.WavingHand,
                contentDescription = null,
                Modifier.size(36.dp),
                tint = MaterialTheme.colorScheme.onTertiaryContainer,
            )
        }
        Text(
            stringResource(
                if (meetingOnTheTable) R.string.thread_empty_title_meeting else R.string.thread_empty_title,
                counterpart,
            ),
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
        Text(
            stringResource(R.string.thread_empty_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        CenterPill(stringResource(R.string.thread_empty_pill), icon = Icons.Rounded.Lock)
    }
}

/** 7.08 "Bloqueaste a Lucía" at the end of the read-only thread. */
@Composable
fun BlockedPill(counterpart: String) {
    CenterPill(stringResource(R.string.thread_blocked_pill, counterpart), icon = Icons.Rounded.Block)
}

/** A whole-row target for sheets (7.02, 6.38): icon, title and supporting line, no chevron (finding 41). */
@Composable
fun SheetRow(icon: ImageVector, title: String, body: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = MinkaSpacing.s8, vertical = MinkaSpacing.s8),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MinkaSpacing.s16),
    ) {
        Box(
            Modifier.size(40.dp).background(MaterialTheme.colorScheme.surfaceContainerHigh, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface)
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
