package com.trinitybytes.minka.features.exchanges.presentation.thread

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TimePicker
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.trinitybytes.minka.R
import com.trinitybytes.minka.core.designsystem.component.MinkaBadge
import com.trinitybytes.minka.core.designsystem.component.MinkaBottomSheet
import com.trinitybytes.minka.core.designsystem.component.MinkaButton
import com.trinitybytes.minka.core.designsystem.component.MinkaButtonSize
import com.trinitybytes.minka.core.designsystem.component.MinkaButtonStyle
import com.trinitybytes.minka.core.designsystem.component.MinkaFilterChip
import com.trinitybytes.minka.core.designsystem.component.MinkaLoadingIndicator
import com.trinitybytes.minka.core.designsystem.component.isExpandedWindow
import com.trinitybytes.minka.core.designsystem.theme.MinkaElevation
import com.trinitybytes.minka.core.designsystem.theme.MinkaSpacing
import com.trinitybytes.minka.core.designsystem.theme.MinkaTheme
import com.trinitybytes.minka.core.designsystem.theme.minkaShadow
import com.trinitybytes.minka.features.exchanges.domain.Meeting
import com.trinitybytes.minka.features.exchanges.domain.OpeningHours
import com.trinitybytes.minka.features.exchanges.domain.SafePoint
import com.trinitybytes.minka.features.exchanges.domain.openingHours
import com.trinitybytes.minka.features.exchanges.presentation.components.PeruLocale
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

private val ShortMeeting: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE H:mm", PeruLocale)
private val LongMeeting: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE d MMM, H:mm", PeruLocale)
private val ChipDay: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE d", PeruLocale)
private val Hour: DateTimeFormatter = DateTimeFormatter.ofPattern("H:mm", PeruLocale)

private fun String.clean() = replace(".", "")

private fun String.capitalized() = replaceFirstChar { it.titlecase(PeruLocale) }

/** "sáb 10:00" (6.10 card). */
fun shortMeeting(at: ZonedDateTime): String = ShortMeeting.format(at).clean()

/** "sáb 5 dic, 10:00" (6.35 button, 6.37 pinned, capitalized there). */
fun longMeeting(at: ZonedDateTime): String = LongMeeting.format(at).clean()

/** "8:00–20:00" back from the parsed hours, or the catalog text. */
private fun SafePoint.hoursRange(): Pair<String, String>? = (openingHours as? OpeningHours.Daily)?.let {
    Hour.format(it.opens) to Hour.format(it.closes)
}

/** "Parque Kennedy abre de 8:00 a 20:00." (6.35, 6.36). */
@Composable
private fun openingText(point: SafePoint): String {
    val range = point.hoursRange()
    return when {
        range != null -> stringResource(R.string.when_opens, point.name, range.first, range.second)
        point.openingHours == OpeningHours.AlwaysOpen -> stringResource(R.string.when_opens_always, point.name)
        else -> point.hours
    }
}

/**
 * 6.10 and 6.34 (finding 23): the card names who proposes; only the recipient sees "Cambiar" / "Aceptar",
 * the sender sees "Esperando respuesta de Lucía" and "Retirar". When [compact] (keyboard open, landscape) it folds
 * into one row (E2) that keeps the answer at hand: "Aceptar" for the recipient ("Cambiar" returns with the room),
 * "Retirar" for the sender.
 */
@Composable
fun MeetingCard(
    meeting: Meeting,
    counterpart: String,
    toAnswer: Boolean,
    acting: Boolean,
    zone: ZoneId,
    onChange: () -> Unit,
    onAccept: () -> Unit,
    onWithdraw: () -> Unit,
    compact: Boolean = false,
    tight: Boolean = false,
) {
    if (compact) {
        CompactMeetingCard(meeting, counterpart, toAnswer, acting, zone, onAccept, onWithdraw, tight)
        return
    }
    Surface(
        Modifier.fillMaxWidth().padding(horizontal = MinkaSpacing.s16, vertical = MinkaSpacing.s8),
        shape = MaterialTheme.shapes.large,
        color = MinkaTheme.colors.raised,
    ) {
        Column(Modifier.padding(MinkaSpacing.s16), verticalArrangement = Arrangement.spacedBy(MinkaSpacing.s12)) {
            Text(
                if (toAnswer) {
                    stringResource(R.string.meeting_proposes, counterpart)
                } else {
                    stringResource(R.string.meeting_you_propose)
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                PlaceIcon()
                Column(Modifier.weight(1f)) {
                    Text(
                        stringResource(R.string.meeting_title, meeting.point.name, shortMeeting(meeting.at.atZone(zone))),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        stringResource(R.string.meeting_place_line, meeting.point.district),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (toAnswer) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(MinkaSpacing.s12),
                    verticalArrangement = Arrangement.spacedBy(MinkaSpacing.s8),
                ) {
                    MinkaButton(
                        stringResource(R.string.meeting_change),
                        onClick = onChange,
                        modifier = Modifier.weight(1f),
                        style = MinkaButtonStyle.Outlined,
                        enabled = !acting,
                    )
                    MinkaButton(
                        stringResource(R.string.meeting_accept),
                        onClick = onAccept,
                        modifier = Modifier.weight(1f),
                        loading = acting,
                    )
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Rounded.Schedule,
                        contentDescription = null,
                        Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        stringResource(R.string.meeting_waiting, counterpart),
                        modifier = Modifier.weight(1f).padding(start = MinkaSpacing.s8),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    MinkaButton(
                        stringResource(R.string.meeting_withdraw),
                        onClick = onWithdraw,
                        style = MinkaButtonStyle.Text,
                        enabled = !acting,
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactMeetingCard(
    meeting: Meeting,
    counterpart: String,
    toAnswer: Boolean,
    acting: Boolean,
    zone: ZoneId,
    onAccept: () -> Unit,
    onWithdraw: () -> Unit,
    tight: Boolean,
) {
    Surface(
        Modifier.fillMaxWidth().padding(horizontal = MinkaSpacing.s16, vertical = if (tight) 0.dp else MinkaSpacing.s4),
        shape = MaterialTheme.shapes.large,
        color = MinkaTheme.colors.raised,
    ) {
        val verticalPadding = if (tight) 0.dp else MinkaSpacing.s8
        Row(
            Modifier.padding(start = MinkaSpacing.s12, end = MinkaSpacing.s8, top = verticalPadding, bottom = verticalPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MinkaSpacing.s12),
        ) {
            Icon(Icons.Rounded.Place, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Column(Modifier.weight(1f)) {
                Text(
                    if (toAnswer) {
                        stringResource(R.string.meeting_proposes, counterpart)
                    } else {
                        stringResource(R.string.meeting_you_propose)
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    stringResource(R.string.meeting_title, meeting.point.name, shortMeeting(meeting.at.atZone(zone))),
                    style = MaterialTheme.typography.titleSmall,
                )
            }
            if (toAnswer) {
                MinkaButton(stringResource(R.string.meeting_accept), onClick = onAccept, loading = acting)
            } else {
                MinkaButton(
                    stringResource(R.string.meeting_withdraw),
                    onClick = onWithdraw,
                    style = MinkaButtonStyle.Text,
                    enabled = !acting,
                )
            }
        }
    }
}

/** 6.37: the accepted meeting pinned under the header. */
@Composable
fun PinnedMeeting(meeting: Meeting, zone: ZoneId) {
    val point = meeting.point
    val range = point.hoursRange()
    Row(
        Modifier
            .fillMaxWidth()
            .background(MinkaTheme.colors.mint)
            .padding(horizontal = MinkaSpacing.s16, vertical = MinkaSpacing.s12)
            .semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MinkaSpacing.s12),
    ) {
        Icon(Icons.Rounded.Event, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Column {
            Text(
                stringResource(
                    R.string.meeting_title,
                    longMeeting(meeting.at.atZone(zone)).capitalized(),
                    point.name,
                ),
                style = MaterialTheme.typography.titleSmall,
            )
            Text(
                when {
                    range != null -> stringResource(R.string.meeting_fixed_line, point.district, "${range.first}–${range.second}")
                    else -> stringResource(R.string.meeting_fixed_line_always, point.district)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun PlaceIcon() {
    Box(
        Modifier.size(48.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Rounded.Place, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
    }
}

/**
 * 6.09 (finding 20): safe points as a list, no map. "Sugeridos" shows the catalog, "Cerca de Lucía" the
 * counterpart's district. The whole row selects; "Proponer este punto" goes on to the day and time.
 */
@Composable
fun SafePointsScreen(
    points: List<SafePoint>?,
    planner: MeetingPlanner,
    counterpart: String,
    counterpartDistrict: String?,
    onBack: () -> Unit,
    onNearOnly: (Boolean) -> Unit,
    onSelect: (String) -> Unit,
    onConfirm: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val shown = points.orEmpty().filter { !planner.nearOnly || it.district == counterpartDistrict }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(
            Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                .heightIn(min = 64.dp)
                .padding(horizontal = MinkaSpacing.s4),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.action_back))
            }
        }
        Text(
            stringResource(R.string.points_title),
            modifier = Modifier.padding(horizontal = MinkaSpacing.s16).semantics { heading() },
            style = MaterialTheme.typography.headlineMedium,
        )
        Row(
            Modifier.padding(MinkaSpacing.s16),
            horizontalArrangement = Arrangement.spacedBy(MinkaSpacing.s8),
        ) {
            MinkaFilterChip(stringResource(R.string.points_suggested), selected = !planner.nearOnly, onClick = { onNearOnly(false) })
            if (counterpartDistrict != null) {
                MinkaFilterChip(
                    stringResource(R.string.points_near, counterpart),
                    selected = planner.nearOnly,
                    onClick = { onNearOnly(true) },
                )
            }
        }
        val selected = shown.firstOrNull { it.id == planner.pointId }
        if (isExpandedWindow()) {
            // E1 (Figma 528:10951): the points on the left, why the chosen one is safe and the action on the right.
            Row(
                Modifier.weight(1f).fillMaxWidth().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)),
                horizontalArrangement = Arrangement.spacedBy(MinkaSpacing.s16),
            ) {
                PointList(points, shown, planner, onSelect, Modifier.weight(0.45f).fillMaxHeight())
                PointDetail(
                    selected,
                    onConfirm,
                    Modifier.weight(0.55f).fillMaxHeight().padding(end = MinkaSpacing.s16, bottom = MinkaSpacing.s16),
                )
            }
        } else {
            PointList(points, shown, planner, onSelect, Modifier.weight(1f).fillMaxWidth())
            MinkaButton(
                stringResource(R.string.points_confirm),
                onClick = onConfirm,
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(MinkaSpacing.s16),
                enabled = selected != null,
                size = MinkaButtonSize.Large,
            )
        }
    }
}

/** The selectable points of 6.09, or the loading indicator while the catalog arrives. */
@Composable
private fun PointList(
    points: List<SafePoint>?,
    shown: List<SafePoint>,
    planner: MeetingPlanner,
    onSelect: (String) -> Unit,
    modifier: Modifier,
) {
    if (points == null) {
        val loading = stringResource(R.string.points_loading)
        Box(modifier, contentAlignment = Alignment.Center) {
            MinkaLoadingIndicator(Modifier.semantics { contentDescription = loading })
        }
        return
    }
    LazyColumn(
        modifier.selectableGroup(),
        contentPadding = PaddingValues(horizontal = MinkaSpacing.s16, vertical = MinkaSpacing.s4),
        verticalArrangement = Arrangement.spacedBy(MinkaSpacing.s8),
    ) {
        items(shown, key = { it.id }, contentType = { "point" }) { point ->
            PointRow(point, selected = point.id == planner.pointId) { onSelect(point.id) }
        }
        item(key = "note", contentType = "note") {
            Row(
                Modifier.padding(vertical = MinkaSpacing.s8),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MinkaSpacing.s8),
            ) {
                Icon(Icons.Rounded.Schedule, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    stringResource(R.string.points_hours_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** E1: the detail pane of the chosen point on expanded windows; it carries "Proponer este punto". */
@Composable
private fun PointDetail(point: SafePoint?, onConfirm: () -> Unit, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier
            .background(MinkaTheme.colors.raised, MaterialTheme.shapes.extraLarge)
            .padding(MinkaSpacing.s24),
        verticalArrangement = Arrangement.spacedBy(MinkaSpacing.s16),
    ) {
        Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(MinkaSpacing.s12)) {
            if (point == null) {
                Text(
                    stringResource(R.string.points_detail_empty),
                    style = MaterialTheme.typography.bodyLarge,
                    color = scheme.onSurfaceVariant,
                )
            } else {
                val range = point.hoursRange()
                PlaceIcon()
                Text(point.name, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
                Text(
                    if (range != null) {
                        stringResource(R.string.points_detail_open, point.district, range.first, range.second)
                    } else {
                        stringResource(R.string.points_detail_open_always, point.district)
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    color = scheme.onSurfaceVariant,
                )
                MinkaBadge(stringResource(R.string.points_safe))
                point.note?.let {
                    Text(stringResource(R.string.points_detail_why), style = MaterialTheme.typography.titleSmall)
                    Text(it, style = MaterialTheme.typography.bodyLarge, color = scheme.onSurfaceVariant)
                }
            }
        }
        MinkaButton(
            stringResource(R.string.points_confirm),
            onClick = onConfirm,
            modifier = Modifier.fillMaxWidth(),
            enabled = point != null,
            size = MinkaButtonSize.Large,
        )
    }
}

@Composable
private fun PointRow(point: SafePoint, selected: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.large
    val meta = point.note?.let { stringResource(R.string.points_row_meta, point.district, point.hours, it.lowercase(PeruLocale)) }
        ?: stringResource(R.string.points_row_meta_short, point.district, point.hours)
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (selected) MinkaTheme.colors.mint else MinkaTheme.colors.raised, shape)
            .then(if (selected) Modifier.border(2.dp, scheme.primary, shape) else Modifier)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(MinkaSpacing.s16),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MinkaSpacing.s12),
    ) {
        PlaceIcon()
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(MinkaSpacing.s4)) {
            Text(point.name, style = MaterialTheme.typography.titleMedium)
            Text(meta, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
            MinkaBadge(stringResource(R.string.points_safe))
        }
        RadioButton(selected = selected, onClick = null)
    }
}

/**
 * 6.35 (finding 27): day chips, the hour slots as a connected button group (slots outside the point's hours or
 * already past stay disabled), "Otra hora" for the time picker (6.36), and one primary action.
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WhenSheet(
    point: SafePoint,
    planner: MeetingPlanner,
    now: ZonedDateTime,
    canPropose: Boolean,
    onDismiss: () -> Unit,
    onDay: (LocalDate) -> Unit,
    onTime: (LocalTime) -> Unit,
    onPropose: () -> Unit,
) {
    var picking by rememberSaveable { mutableStateOf(false) }
    val today = now.toLocalDate()
    val hours = point.openingHours
    val day = planner.day ?: today
    MinkaBottomSheet(title = stringResource(R.string.when_title), onDismiss = onDismiss) {
        Column(verticalArrangement = Arrangement.spacedBy(MinkaSpacing.s12)) {
            Text(stringResource(R.string.when_day), style = MaterialTheme.typography.titleSmall)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(MinkaSpacing.s8),
                verticalArrangement = Arrangement.spacedBy(MinkaSpacing.s8),
            ) {
                meetingDays(today).forEach { option ->
                    MinkaFilterChip(dayChip(option, today), selected = option == day, onClick = { onDay(option) })
                }
            }
            Text(stringResource(R.string.when_hour), style = MaterialTheme.typography.titleSmall)
            Text(openingText(point), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
                val slots = (MeetingHourSlots + listOfNotNull(planner.time)).distinct().sorted()
                slots.forEachIndexed { index, slot ->
                    ToggleButton(
                        checked = planner.time == slot,
                        onCheckedChange = { onTime(slot) },
                        enabled = isMeetingTimeAvailable(day, slot, hours, now),
                        shapes = when (index) {
                            0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                            slots.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                            else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                        },
                        modifier = Modifier.weight(1f).semantics { role = Role.RadioButton },
                    ) {
                        Text(Hour.format(slot))
                    }
                }
            }
            MinkaButton(
                stringResource(R.string.when_other_time),
                onClick = { picking = true },
                style = MinkaButtonStyle.Text,
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MinkaSpacing.s8)) {
                Icon(Icons.Rounded.Schedule, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    stringResource(R.string.points_hours_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            val at = planner.at(now.zone)
            MinkaButton(
                if (at != null) stringResource(R.string.when_propose, longMeeting(at)) else stringResource(R.string.points_confirm),
                onClick = onPropose,
                modifier = Modifier.fillMaxWidth(),
                enabled = canPropose,
                loading = planner.sending,
                size = MinkaButtonSize.Large,
            )
        }
    }
    if (picking) {
        OtherTimeDialog(
            point = point,
            initial = planner.time ?: MeetingHourSlots[1],
            isAvailable = { isMeetingTimeAvailable(day, it, hours, now) },
            onDismiss = { picking = false },
            onConfirm = {
                picking = false
                onTime(it)
            },
        )
    }
}

@Composable
private fun dayChip(day: LocalDate, today: LocalDate): String = when (day) {
    today -> stringResource(R.string.when_today)
    today.plusDays(1) -> stringResource(R.string.when_tomorrow)
    else -> ChipDay.format(day).clean().capitalized()
}

/** 6.36: the M3 time picker with its keyboard toggle; times when the point is closed cannot be confirmed. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OtherTimeDialog(
    point: SafePoint,
    initial: LocalTime,
    isAvailable: (LocalTime) -> Boolean,
    onDismiss: () -> Unit,
    onConfirm: (LocalTime) -> Unit,
) {
    val state = rememberTimePickerState(initial.hour, initial.minute, is24Hour = true)
    var typing by rememberSaveable { mutableStateOf(false) }
    val chosen = LocalTime.of(state.hour, state.minute)
    val available = isAvailable(chosen)
    BasicAlertDialog(onDismissRequest = onDismiss) {
        val shape = MaterialTheme.shapes.extraLarge
        Surface(Modifier.minkaShadow(MinkaElevation.modal, shape), shape = shape, color = MinkaTheme.colors.overlay) {
            Column(Modifier.padding(MinkaSpacing.s24), verticalArrangement = Arrangement.spacedBy(MinkaSpacing.s16)) {
                Text(stringResource(R.string.when_pick_time), style = MaterialTheme.typography.labelMedium)
                if (typing) TimeInput(state) else TimePicker(state)
                Text(
                    if (available) openingText(point) else stringResource(R.string.when_closed_at, point.name),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (available) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { typing = !typing }) {
                        Icon(
                            if (typing) Icons.Rounded.Schedule else Icons.Rounded.Keyboard,
                            contentDescription = stringResource(if (typing) R.string.when_pick_dial else R.string.when_pick_keyboard),
                        )
                    }
                    Box(Modifier.weight(1f))
                    MinkaButton(stringResource(R.string.when_pick_cancel), onClick = onDismiss, style = MinkaButtonStyle.Text)
                    MinkaButton(
                        stringResource(R.string.when_pick_ok),
                        onClick = { onConfirm(chosen) },
                        style = MinkaButtonStyle.Text,
                        enabled = available,
                    )
                }
            }
        }
    }
}

/** 6.38: "Cerrar el intercambio" offers the three ways in to closing (T4 builds the screens). */
@Composable
fun ClosingSheet(
    counterpart: String,
    onDismiss: () -> Unit,
    onShowCode: () -> Unit,
    onScan: () -> Unit,
    onType: () -> Unit,
) {
    MinkaBottomSheet(title = stringResource(R.string.close_sheet_title), onDismiss = onDismiss) {
        Text(
            stringResource(R.string.close_sheet_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        SheetRow(Icons.Rounded.QrCode2, stringResource(R.string.close_show_code), stringResource(R.string.close_show_code_body, counterpart), onShowCode)
        SheetRow(Icons.Rounded.QrCodeScanner, stringResource(R.string.close_scan, counterpart), stringResource(R.string.close_scan_body), onScan)
        SheetRow(Icons.Rounded.Keyboard, stringResource(R.string.close_type), stringResource(R.string.close_type_body, counterpart), onType)
    }
}
