package com.trinitybytes.minka.features.exchanges.presentation.thread

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trinitybytes.minka.R
import com.trinitybytes.minka.core.designsystem.component.MinkaBottomSheet
import com.trinitybytes.minka.core.designsystem.component.MinkaButton
import com.trinitybytes.minka.core.designsystem.component.MinkaButtonSize
import com.trinitybytes.minka.core.designsystem.component.MinkaButtonStyle
import com.trinitybytes.minka.core.designsystem.component.MinkaDialog
import com.trinitybytes.minka.core.designsystem.component.MinkaLoadErrorScreen
import com.trinitybytes.minka.core.designsystem.component.MinkaLoadingIndicator
import com.trinitybytes.minka.core.designsystem.component.MinkaMessageEffect
import com.trinitybytes.minka.core.designsystem.component.MinkaOfflineScreen
import com.trinitybytes.minka.core.designsystem.component.MinkaSnackbarHost
import com.trinitybytes.minka.core.designsystem.component.ObserveAsEvents
import com.trinitybytes.minka.core.designsystem.motion.LocalReducedMotion
import com.trinitybytes.minka.core.designsystem.motion.MinkaMotion
import com.trinitybytes.minka.core.designsystem.motion.minkaEffectsSpec
import com.trinitybytes.minka.core.designsystem.motion.minkaSpatialSpec
import com.trinitybytes.minka.core.designsystem.theme.MinkaSpacing
import com.trinitybytes.minka.core.designsystem.theme.MinkaTheme
import com.trinitybytes.minka.features.exchanges.domain.Exchange
import com.trinitybytes.minka.features.exchanges.domain.ExchangeListing
import com.trinitybytes.minka.features.exchanges.domain.ExchangeRole
import com.trinitybytes.minka.features.exchanges.domain.ExchangeStatus
import com.trinitybytes.minka.features.exchanges.domain.ExchangesError
import com.trinitybytes.minka.features.exchanges.domain.MeetingState
import com.trinitybytes.minka.features.exchanges.presentation.ExchangeThreadRoute
import com.trinitybytes.minka.features.exchanges.presentation.closing.ClosingSheet
import com.trinitybytes.minka.features.exchanges.presentation.components.ExchangeThreadHeader
import com.trinitybytes.minka.features.exchanges.presentation.components.firstName
import com.trinitybytes.minka.features.exchanges.presentation.components.inSentence
import com.trinitybytes.minka.features.exchanges.presentation.components.viewerGives
import com.trinitybytes.minka.features.items.domain.ListingStatus
import com.trinitybytes.minka.features.items.presentation.component.ListingPhoto
import com.trinitybytes.minka.navigation.ExchangesRequest
import com.trinitybytes.minka.navigation.LocalExchangesRequest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** What the thread can ask for; the stateless content receives it instead of a ViewModel. */
data class ThreadActions(
    val onBack: (() -> Unit)? = {},
    val onOpenListing: (String) -> Unit = {},
    val onAccept: () -> Unit = {},
    /** "Rechazar": the list sends it after its undo snackbar (6.26). */
    val onReject: (Exchange) -> Unit = {},
    val onRetry: () -> Unit = {},
    /** "Ver perfil de Lucía" (6.39). */
    val onOpenProfile: (String) -> Unit = {},
    /** "Ver objetos similares" after a rejection or expiry (6.30, 6.33). */
    val onFindSimilar: () -> Unit = {},
    /** The three ways in to closing from 6.38, with the exchange id. */
    val onShowCode: (String) -> Unit = {},
    val onScanCode: (String) -> Unit = {},
    val onTypeCode: (String) -> Unit = {},
    /** "Ver el cierre": a close saved on this device (6.15) or not registered (6.48). */
    val onCloseStatus: (String) -> Unit = {},
    /** "Calificar a Lucía" (6.49 → 6.17). */
    val onRate: (String) -> Unit = {},
    val onDraftChange: (String) -> Unit = {},
    val onSend: () -> Unit = {},
    val onRetrySend: (String) -> Unit = {},
    val onDeleteFailed: (String) -> Unit = {},
    val onWithdraw: () -> Unit = {},
    val onUndoWithdraw: () -> Unit = {},
    val onCancel: () -> Unit = {},
    val onBlock: () -> Unit = {},
    val onUnblock: () -> Unit = {},
    val onPlanPlace: () -> Unit = {},
    val onPlanTime: () -> Unit = {},
    val onChangeMeeting: () -> Unit = {},
    val onAcceptMeeting: () -> Unit = {},
    val onWithdrawMeeting: () -> Unit = {},
    val onNearOnly: (Boolean) -> Unit = {},
    val onSelectPoint: (String) -> Unit = {},
    val onConfirmPoint: () -> Unit = {},
    val onSelectDay: (LocalDate) -> Unit = {},
    val onSelectTime: (LocalTime) -> Unit = {},
    val onProposeMeeting: () -> Unit = {},
    val onClosePlanner: () -> Unit = {},
)

/**
 * The exchange thread (finding 15): one screen per exchange with the header, the stepper, the chat and the
 * coordination. It polls only while resumed (D10).
 */
@Composable
fun ExchangeThreadScreen(
    route: ExchangeThreadRoute,
    actions: ThreadActions,
    viewModel: ExchangeThreadViewModel = hiltViewModel<ExchangeThreadViewModel, ExchangeThreadViewModel.Factory>(
        creationCallback = { it.create(route) },
    ),
) {
    val state by viewModel.state.collectAsStateWithLifecycle(minActiveState = Lifecycle.State.RESUMED)
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val failed = stringResource(R.string.exchanges_action_failed)
    ObserveAsEvents(viewModel.events) { event ->
        when (event) {
            ThreadEvent.ActionFailed -> scope.launch { snackbar.showSnackbar(failed) }
        }
    }
    RatedNotice(route.exchangeId, snackbar)
    ExchangeThreadContent(
        state = state,
        actions = actions.copy(
            onAccept = viewModel::accept,
            onRetry = viewModel::retry,
            onDraftChange = viewModel::onDraftChange,
            onSend = viewModel::send,
            onRetrySend = viewModel::retrySend,
            onDeleteFailed = viewModel::deleteFailed,
            onWithdraw = viewModel::withdraw,
            onUndoWithdraw = viewModel::undoWithdraw,
            onCancel = viewModel::cancel,
            onBlock = viewModel::block,
            onUnblock = viewModel::unblock,
            onPlanPlace = viewModel::planPlace,
            onPlanTime = viewModel::planTime,
            onChangeMeeting = viewModel::changeMeeting,
            onAcceptMeeting = viewModel::acceptMeetingNow,
            onWithdrawMeeting = viewModel::withdrawMeetingNow,
            onNearOnly = viewModel::showNearOnly,
            onSelectPoint = viewModel::selectPoint,
            onConfirmPoint = viewModel::confirmPoint,
            onSelectDay = viewModel::selectDay,
            onSelectTime = viewModel::selectTime,
            onProposeMeeting = viewModel::proposeMeetingNow,
            onClosePlanner = viewModel::closePlanner,
        ),
        snackbar = snackbar,
    )
}

@Composable
fun ExchangeThreadContent(
    state: ThreadUiState,
    actions: ThreadActions,
    snackbar: SnackbarHostState,
    zone: ZoneId = ZoneId.systemDefault(),
) {
    val exchange = state.exchange
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        when {
            exchange != null -> ThreadLayout(state, exchange, actions, zone)
            state.loading -> {
                val loading = stringResource(R.string.thread_loading)
                MinkaLoadingIndicator(Modifier.align(Alignment.Center).semantics { contentDescription = loading })
            }
            state.error == ExchangesError.Offline ->
                MinkaOfflineScreen(onBack = actions.onBack, onRetry = actions.onRetry)
            else -> MinkaLoadErrorScreen(onBack = actions.onBack, onRetry = actions.onRetry)
        }
        MinkaSnackbarHost(
            snackbar,
            Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars).only(WindowInsetsSides.Bottom)),
        )
    }
    MinkaMessageEffect(
        hostState = snackbar,
        message = state.withdrawing.takeIf { it },
        text = stringResource(R.string.thread_withdrawn_snackbar),
        actionLabel = stringResource(R.string.exchanges_undo),
        onShown = {},
        onAction = actions.onUndoWithdraw,
    )
}

/** Below this height (keyboard open, phone in landscape) the thread folds its summary and meeting (E2). */
private val CompactThreadHeight = 600.dp
private val KeyboardSizedThreadHeight = 220.dp

@Composable
private fun ThreadLayout(state: ThreadUiState, exchange: Exchange, actions: ThreadActions, zone: ZoneId) {
    val name = firstName(exchange.counterpart.name)
    var asking by rememberSaveable { mutableStateOf<ThreadDialog?>(null) }
    var templatesOpen by rememberSaveable { mutableStateOf(false) }
    var closingOpen by rememberSaveable { mutableStateOf(false) }
    val planner = state.planner
    if (planner?.step == PlannerStep.POINT) {
        SafePointsScreen(
            points = state.safePoints,
            planner = planner,
            counterpart = name,
            counterpartDistrict = exchange.counterpartDistrict,
            onBack = actions.onClosePlanner,
            onNearOnly = actions.onNearOnly,
            onSelect = actions.onSelectPoint,
            onConfirm = actions.onConfirmPoint,
        )
        return
    }
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars).only(WindowInsetsSides.Bottom)),
    ) {
        // E2: with the keyboard open or a phone in landscape the chat would get a sliver, so the summary and the
        // meeting fold into compact rows.
        val compact = maxHeight < CompactThreadHeight
        // A landscape keyboard can leave under 120 dp. Keep the focused field and meeting action usable first.
        val keyboardSized = maxHeight < KeyboardSizedThreadHeight && !exchange.status.isFinal &&
            !exchange.blockedByViewer && !exchange.blockedByCounterpart && !state.withdrawing
        Column(Modifier.fillMaxSize()) {
            if (!keyboardSized) {
                ExchangeThreadHeader(exchange, actions.onOpenListing, onBack = actions.onBack, compact = compact) {
                    ThreadMenu(state, exchange, name, actions, onAsk = { asking = it })
                }
            }
            val meeting = exchange.meeting
            val meetingSlot = when {
                meeting == null -> MeetingSlot.NONE
                !keyboardSized && state.meetingFixed -> MeetingSlot.PINNED
                state.meetingToAnswer || state.meetingWaiting -> MeetingSlot.CARD
                else -> MeetingSlot.NONE
            }
            // A proposal becoming the fixed meeting (or being withdrawn) is one rare change on one card: the
            // content cross-fades and the slot resizes, instead of the thread jumping.
            val fade = minkaEffectsSpec<Float>()
            val resize = minkaSpatialSpec<IntSize>()
            AnimatedContent(
                targetState = meetingSlot,
                transitionSpec = { fadeIn(fade) togetherWith fadeOut(fade) using SizeTransform(clip = false) { _, _ -> resize } },
                label = "meeting",
            ) { slot ->
                if (meeting != null) {
                    when (slot) {
                        MeetingSlot.PINNED -> PinnedMeeting(meeting, zone)
                        MeetingSlot.CARD -> MeetingCard(
                            meeting = meeting,
                            counterpart = name,
                            toAnswer = state.meetingToAnswer,
                            acting = state.acting,
                            zone = zone,
                            onChange = actions.onChangeMeeting,
                            onAccept = actions.onAcceptMeeting,
                            onWithdraw = actions.onWithdrawMeeting,
                            compact = compact,
                            tight = keyboardSized,
                        )
                        MeetingSlot.NONE -> Unit
                    }
                }
            }
            ChatList(state, exchange, actions, zone, Modifier.weight(1f))
            BottomArea(
                state, exchange, name, actions,
                onTemplates = { templatesOpen = true }, onClose = { closingOpen = true }, keyboardSized = keyboardSized,
            )
        }
    }
    if (planner?.step == PlannerStep.TIME) {
        val point = state.plannerPoint
        val now = state.now
        if (point != null && now != null) {
            WhenSheet(
                point = point,
                planner = planner,
                now = now,
                canPropose = state.canProposeMeeting,
                onDismiss = actions.onClosePlanner,
                onDay = actions.onSelectDay,
                onTime = actions.onSelectTime,
                onPropose = actions.onProposeMeeting,
            )
        }
    }
    if (templatesOpen) {
        TemplatesSheet(state.templates, name, onDismiss = { templatesOpen = false }) { template, text ->
            templatesOpen = false
            useTemplate(template, text, state.draft, actions)
        }
    }
    if (closingOpen) {
        ClosingSheet(
            counterpart = name,
            onDismiss = { closingOpen = false },
            onShowCode = { closingOpen = false; actions.onShowCode(exchange.id) },
            onScan = { closingOpen = false; actions.onScanCode(exchange.id) },
            onType = { closingOpen = false; actions.onTypeCode(exchange.id) },
        )
    }
    when (asking) {
        ThreadDialog.CANCEL -> CancelDialog(exchange, name, onDismiss = { asking = null }) {
            asking = null
            actions.onCancel()
        }
        ThreadDialog.BLOCK -> BlockDialog(exchange, name, onDismiss = { asking = null }) {
            asking = null
            actions.onBlock()
        }
        null -> Unit
    }
}

private fun useTemplate(template: ChatTemplate, text: String?, draft: String, actions: ThreadActions) {
    when (template) {
        ChatTemplate.PROPOSE_PLACE -> actions.onPlanPlace()
        ChatTemplate.PROPOSE_TIME -> actions.onPlanTime()
        else -> if (text != null) actions.onDraftChange(if (draft.isBlank()) text else "$draft $text")
    }
}

/** The two confirmations the thread asks for. */
enum class ThreadDialog {
    CANCEL,
    BLOCK,
}

/** 6.31 and 6.39 (findings 9, 13, D8): the overflow of the thread header. */
@Composable
private fun ThreadMenu(
    state: ThreadUiState,
    exchange: Exchange,
    name: String,
    actions: ThreadActions,
    onAsk: (ThreadDialog) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(Icons.Rounded.MoreVert, contentDescription = stringResource(R.string.thread_more))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.thread_menu_profile, name)) },
                leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                onClick = {
                    expanded = false
                    actions.onOpenProfile(exchange.counterpart.id)
                },
            )
            if (state.canWithdraw) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.thread_menu_withdraw)) },
                    leadingIcon = { Icon(Icons.Rounded.Undo, contentDescription = null) },
                    onClick = {
                        expanded = false
                        actions.onWithdraw()
                    },
                )
            }
            if (state.canCancel) {
                val error = MaterialTheme.colorScheme.error
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.thread_menu_cancel), color = error) },
                    leadingIcon = { Icon(Icons.Rounded.EventBusy, contentDescription = null, tint = error) },
                    onClick = {
                        expanded = false
                        onAsk(ThreadDialog.CANCEL)
                    },
                )
            }
            DropdownMenuItem(
                text = {
                    Text(
                        stringResource(
                            if (exchange.blockedByViewer) R.string.thread_menu_unblock else R.string.thread_menu_block,
                        ),
                    )
                },
                leadingIcon = { Icon(Icons.Rounded.Block, contentDescription = null) },
                onClick = {
                    expanded = false
                    if (exchange.blockedByViewer) actions.onUnblock() else onAsk(ThreadDialog.BLOCK)
                },
            )
        }
    }
}

/** 6.40 (finding 13): cancelling notifies the other person and frees the listings, so it asks first. */
@Composable
private fun CancelDialog(exchange: Exchange, name: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    val gives = exchange.viewerGives
    MinkaDialog(
        title = stringResource(R.string.cancel_dialog_title),
        text = if (gives.size == 1) {
            stringResource(R.string.cancel_dialog_body_one, name, inSentence(gives.single().title))
        } else {
            stringResource(R.string.cancel_dialog_body_many, name)
        },
        confirmText = stringResource(R.string.cancel_dialog_confirm),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        dismissText = stringResource(R.string.cancel_dialog_back),
        confirmStyle = MinkaButtonStyle.Destructive,
    )
}

/** 7.05 (finding 33): two actions, "Bloquear" destructive; reports are post-MVP. */
@Composable
private fun BlockDialog(exchange: Exchange, name: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    MinkaDialog(
        title = stringResource(R.string.block_dialog_title, name),
        text = stringResource(
            if (exchange.status.isFinal) R.string.block_dialog_body else R.string.block_dialog_body_ending,
        ),
        confirmText = stringResource(R.string.block_dialog_confirm),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        dismissText = stringResource(R.string.block_dialog_dismiss),
        confirmStyle = MinkaButtonStyle.Destructive,
    )
}

private enum class MeetingSlot { NONE, PINNED, CARD }

/** 7.02: "+" is the only way in to the templates; whole rows, no chevrons (finding 32). */
@Composable
private fun TemplatesSheet(
    templates: List<ChatTemplate>,
    name: String,
    onDismiss: () -> Unit,
    onPick: (ChatTemplate, String?) -> Unit,
) {
    MinkaBottomSheet(
        title = stringResource(R.string.thread_templates),
        onDismiss = onDismiss,
    ) {
        templates.forEach { template ->
            val text = template.draftText()
            SheetRow(template.icon, template.title(), template.body(name)) { onPick(template, text) }
        }
    }
}

private val ChatTemplate.icon
    get() = when (this) {
        ChatTemplate.PROPOSE_PLACE -> Icons.Rounded.Place
        ChatTemplate.PROPOSE_TIME -> Icons.Rounded.Schedule
        ChatTemplate.CONFIRM_MEETING -> Icons.Rounded.EventAvailable
        ChatTemplate.CANCEL_MEETING -> Icons.Rounded.EventBusy
        ChatTemplate.ON_MY_WAY -> Icons.AutoMirrored.Rounded.DirectionsWalk
    }

/**
 * The messages, newest at the bottom: a reversed list with stable keys (implementation note). It follows new
 * messages while the person is at the bottom and announces the counterpart's new ones politely to TalkBack.
 */
@Composable
private fun ChatList(state: ThreadUiState, exchange: Exchange, actions: ThreadActions, zone: ZoneId, modifier: Modifier) {
    val listState = rememberLazyListState()
    val today = state.now?.toLocalDate() ?: LocalDate.now(zone)
    val name = firstName(exchange.counterpart.name)
    val items = state.timeline.asReversed()
    val newestKey = items.firstOrNull()?.key
    val reduced = LocalReducedMotion.current
    val newestBubbleKey = items.firstOrNull { it.isBubble }?.key
    val seen = remember { mutableSetOf<String>() }
    val enter = remember(newestBubbleKey, reduced) {
        // Decide outside the lazy row: prefetch, disposal and confirmation must not consume or restart it.
        if (!reduced && newestBubbleKey != null && newestBubbleKey !in seen &&
            listState.firstVisibleItemIndex <= 1 && listState.layoutInfo.visibleItemsInfo.isNotEmpty()
        ) Animatable(0f) else null
    }
    SideEffect { items.filter { it.isBubble }.mapTo(seen) { it.key } }
    LaunchedEffect(enter) {
        if (enter != null) {
            // Keep the reversed list pinned for the insertion. Otherwise the retained-key anchor starts
            // the new row below the viewport and its short enter runs during the scroll back to it.
            listState.requestScrollToItem(0)
            snapshotFlow { listState.layoutInfo.visibleItemsInfo.any { it.key == newestBubbleKey } }.first { it }
            enter.animateTo(1f, tween(150, easing = MinkaMotion.EaseOut))
        }
    }
    LaunchedEffect(newestKey) {
        if (enter == null && listState.firstVisibleItemIndex <= 1) {
            if (reduced) listState.scrollToItem(0) else listState.animateScrollToItem(0)
        }
    }
    val placement = minkaSpatialSpec<IntOffset>(fast = true)
    val dayFade = minkaEffectsSpec<Float>()
    val showsEmpty = state.canCompose && items.none { it is ChatItem.Text || it is ChatItem.Outgoing }
    val pending = exchange.status == ExchangeStatus.PENDING && !state.withdrawing
    Box(modifier.fillMaxWidth()) {
        LazyColumn(
            Modifier.fillMaxSize(),
            state = listState,
            reverseLayout = true,
            contentPadding = PaddingValues(vertical = MinkaSpacing.s8),
            verticalArrangement = Arrangement.spacedBy(MinkaSpacing.s8),
        ) {
            if (exchange.blockedByViewer) {
                item(key = "blocked", contentType = "pill") { BlockedPill(name) }
            }
            if (endedWithListingsNote(exchange)) {
                item(key = "listings-note", contentType = "note") { ListingsNote(exchange) }
            }
            items(items, key = { it.key }, contentType = { if (it.isBubble) "bubble" else it::class.simpleName }) { item ->
                val progress = if (item.key == newestBubbleKey) enter?.asState() else null
                // A bubble's own layer handles the fade and rise together; lazy placement moves the other rows.
                val motion = when (item) {
                    is ChatItem.Day, is ChatItem.Text, is ChatItem.Outgoing -> Modifier.animateItem(
                        fadeInSpec = if (item is ChatItem.Day) dayFade else null,
                        placementSpec = placement,
                        fadeOutSpec = null,
                    )
                    else -> Modifier
                }
                when (item) {
                    is ChatItem.Day -> CenterPill(dayText(item.day, today), motion)
                    is ChatItem.Text -> TextBubble(item.message, item.mine, name, zone, motion, progress)
                    is ChatItem.System -> SystemNotice(item.message, exchange)
                    ChatItem.Read -> ReadMarker()
                    is ChatItem.Outgoing ->
                        OutgoingBubble(item.message, actions.onRetrySend, actions.onDeleteFailed, motion, progress)
                }
            }
            if (showsEmpty && !pending) {
                // A proposed or fixed meeting already answers "propón un punto de encuentro".
                val meetingOnTheTable = exchange.meeting?.let { it.state != MeetingState.WITHDRAWN } == true
                item(key = "empty", contentType = "empty") { EmptyChat(name, meetingOnTheTable) }
            }
            if (pending) {
                items(exchange.offered.asReversed(), key = { "offered-${it.id}" }, contentType = { "offered" }) {
                    OfferedRow(it) { actions.onOpenListing(it.id) }
                }
                item(key = "offered-title", contentType = "heading") {
                    val owner = exchange.viewerRole == ExchangeRole.OWNER
                    Text(
                        stringResource(if (owner) R.string.thread_offers_you else R.string.thread_you_offer),
                        modifier = Modifier.padding(horizontal = MinkaSpacing.s16).semantics { heading() },
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        IncomingAnnouncement(items, name)
    }
}

private val ChatItem.isBubble: Boolean get() = this is ChatItem.Text || this is ChatItem.Outgoing

/** A polite live region with the counterpart's newest message, so TalkBack reads what arrives (7.01). */
@Composable
private fun IncomingAnnouncement(items: List<ChatItem>, name: String) {
    val newest = items.firstOrNull { it is ChatItem.Text && !it.mine } as? ChatItem.Text
    var announced by remember { mutableStateOf<String?>(null) }
    var seen by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(newest?.message?.id) {
        val id = newest?.message?.id ?: return@LaunchedEffect
        if (seen != null && seen != id) announced = newest.message.text
        seen = id
    }
    val text = announced?.let { stringResource(R.string.thread_new_message, name, it) }.orEmpty()
    Box(
        Modifier.size(1.dp).semantics {
            liveRegion = LiveRegionMode.Polite
            contentDescription = text
        },
    )
}

private fun endedWithListingsNote(exchange: Exchange): Boolean = when (exchange.status) {
    ExchangeStatus.REJECTED, ExchangeStatus.EXPIRED -> exchange.viewerRole == ExchangeRole.PROPOSER
    ExchangeStatus.CANCELLED -> exchange.viewerGives.all { it.status == ListingStatus.ACTIVE }
    else -> false
}

/** The bottom of the thread: the answers to a proposal, the composer stack, or what an ending offers. */
@Composable
private fun BottomArea(
    state: ThreadUiState,
    exchange: Exchange,
    name: String,
    actions: ThreadActions,
    onTemplates: () -> Unit,
    onClose: () -> Unit,
    keyboardSized: Boolean,
) {
    when {
        exchange.blockedByViewer -> BlockedNotice(stringResource(R.string.thread_blocked_notice, name)) {
            MinkaButton(
                stringResource(R.string.thread_unblock),
                onClick = actions.onUnblock,
                modifier = Modifier.fillMaxWidth(),
                style = MinkaButtonStyle.Outlined,
                loading = state.acting,
            )
        }
        exchange.blockedByCounterpart -> BlockedNotice(stringResource(R.string.thread_blocked_by_other)) {}
        state.withdrawing -> Unit
        exchange.status.isFinal -> FinalAction(exchange, actions)
        else -> Column {
            if (state.canAnswer) AnswerBar(state.acting, actions.onAccept) { actions.onReject(exchange) }
            if (state.meetingFixed && exchange.localClose != null) {
                MinkaButton(
                    stringResource(R.string.thread_close_status),
                    onClick = { actions.onCloseStatus(exchange.id) },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = MinkaSpacing.s16, vertical = MinkaSpacing.s8),
                    style = MinkaButtonStyle.Tonal,
                    size = MinkaButtonSize.Large,
                )
            } else if (state.meetingFixed) {
                MinkaButton(
                    stringResource(R.string.meeting_close),
                    onClick = onClose,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = MinkaSpacing.s16, vertical = MinkaSpacing.s8),
                    leadingIcon = Icons.Rounded.QrCode2,
                    size = MinkaButtonSize.Large,
                )
            }
            if (!keyboardSized && state.suggestions.isNotEmpty()) {
                val texts = state.suggestions.associateWith { it.draftText() }
                SuggestionRow(state.suggestions) { template ->
                    useTemplate(template, texts[template], state.draft, actions)
                }
            }
            state.contactWarning?.let { ContactWarning(it) }
            ChatComposer(
                draft = state.draft,
                canSend = state.canSend,
                showTemplates = state.templates.isNotEmpty(),
                onDraftChange = actions.onDraftChange,
                onSend = actions.onSend,
                onTemplates = onTemplates,
            )
        }
    }
}

@Composable
private fun FinalAction(exchange: Exchange, actions: ThreadActions) {
    val similar = (exchange.status == ExchangeStatus.REJECTED || exchange.status == ExchangeStatus.EXPIRED) &&
        exchange.viewerRole == ExchangeRole.PROPOSER
    val mine = exchange.viewerGives.firstOrNull()
    val (label, action) = when {
        similar -> stringResource(R.string.thread_find_similar) to actions.onFindSimilar
        exchange.status == ExchangeStatus.CANCELLED && mine != null ->
            stringResource(R.string.thread_view_my_listing) to { actions.onOpenListing(mine.id) }
        // 6.49 (finding 18): "Más tarde" leaves the way back to rating in the closed thread.
        exchange.status == ExchangeStatus.COMPLETED && !exchange.viewerRated ->
            stringResource(R.string.closing_rate, firstName(exchange.counterpart.name)) to
                { actions.onRate(exchange.id) }
        else -> return
    }
    MinkaButton(
        label,
        onClick = action,
        modifier = Modifier.fillMaxWidth().padding(MinkaSpacing.s16),
        leadingIcon = Icons.Rounded.Star.takeIf { exchange.status == ExchangeStatus.COMPLETED },
        size = MinkaButtonSize.Large,
    )
}

/** 6.47: after rating, the closed thread says "Calificación enviada" once, also after recreation. */
@Composable
private fun RatedNotice(exchangeId: String, snackbar: SnackbarHostState) {
    val request = LocalExchangesRequest.current
    var handled by rememberSaveable { mutableStateOf(0) }
    val sent = stringResource(R.string.rate_sent)
    LaunchedEffect(request) {
        val rated = request?.request as? ExchangesRequest.Rated ?: return@LaunchedEffect
        if (rated.exchangeId != exchangeId || request.id <= handled) return@LaunchedEffect
        handled = request.id
        snackbar.showSnackbar(sent)
    }
}

@Composable
private fun BlockedNotice(text: String, action: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(MinkaSpacing.s16)
            .background(MinkaTheme.colors.raised, MaterialTheme.shapes.large)
            .padding(MinkaSpacing.s16),
        verticalArrangement = Arrangement.spacedBy(MinkaSpacing.s12),
    ) {
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        action()
    }
}

/** An offered item: the whole row opens its detail (implementation note), no chevron (finding 41). */
@Composable
private fun OfferedRow(listing: ExchangeListing, onOpen: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .clickable(role = Role.Button, onClick = onOpen)
            .padding(horizontal = MinkaSpacing.s16, vertical = MinkaSpacing.s4),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MinkaSpacing.s12),
    ) {
        ListingPhoto(listing.cover, Modifier.size(56.dp))
        Text(listing.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
    }
}

/**
 * 6.07: "Rechazar" (outlined) beside "Aceptar" (filled, finding 14). At large font scale they stack so neither
 * label wraps or clips (audit 200 % risk list).
 */
@Composable
private fun AnswerBar(acting: Boolean, onAccept: () -> Unit, onReject: () -> Unit) {
    val stacked = LocalDensity.current.fontScale >= StackedFontScale
    val reject: @Composable (Modifier) -> Unit = { modifier ->
        MinkaButton(
            text = stringResource(R.string.thread_reject),
            onClick = onReject,
            modifier = modifier,
            style = MinkaButtonStyle.Outlined,
            enabled = !acting,
            size = MinkaButtonSize.Large,
        )
    }
    val accept: @Composable (Modifier) -> Unit = { modifier ->
        MinkaButton(
            text = stringResource(R.string.thread_accept),
            onClick = onAccept,
            modifier = modifier,
            size = MinkaButtonSize.Large,
            loading = acting,
        )
    }
    val padding = Modifier.fillMaxWidth().padding(horizontal = MinkaSpacing.s16, vertical = MinkaSpacing.s8)
    if (stacked) {
        Column(padding, verticalArrangement = Arrangement.spacedBy(MinkaSpacing.s8)) {
            accept(Modifier.fillMaxWidth())
            reject(Modifier.fillMaxWidth())
        }
    } else {
        Row(padding, horizontalArrangement = Arrangement.spacedBy(MinkaSpacing.s12)) {
            reject(Modifier.weight(1f))
            accept(Modifier.weight(1f))
        }
    }
}

private const val StackedFontScale = 1.5f

private val ChatItem.mine: Boolean get() = (this as? ChatItem.Text)?.mine == true
