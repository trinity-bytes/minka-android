package com.trinitybytes.minka.features.exchanges.presentation.list

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trinitybytes.minka.R
import com.trinitybytes.minka.core.designsystem.component.MinkaButton
import com.trinitybytes.minka.core.designsystem.component.MinkaButtonSize
import com.trinitybytes.minka.core.designsystem.component.MinkaButtonStyle
import com.trinitybytes.minka.core.designsystem.component.MinkaLoadErrorScreen
import com.trinitybytes.minka.core.designsystem.component.MinkaMessageEffect
import com.trinitybytes.minka.core.designsystem.component.MinkaOfflineScreen
import com.trinitybytes.minka.core.designsystem.component.MinkaSnackbarHost
import com.trinitybytes.minka.core.designsystem.component.MinkaSticker
import com.trinitybytes.minka.core.designsystem.component.MinkaStickerTone
import com.trinitybytes.minka.core.designsystem.component.MinkaTopAppBar
import com.trinitybytes.minka.core.designsystem.component.MinkaTopAppBarSize
import com.trinitybytes.minka.core.designsystem.component.ObserveAsEvents
import com.trinitybytes.minka.core.designsystem.motion.minkaEffectsSpec
import com.trinitybytes.minka.core.designsystem.motion.minkaSpatialSpec
import com.trinitybytes.minka.core.designsystem.theme.MinkaShapes
import com.trinitybytes.minka.core.designsystem.theme.MinkaSpacing
import com.trinitybytes.minka.core.designsystem.theme.MinkaTheme
import com.trinitybytes.minka.features.exchanges.domain.Exchange
import com.trinitybytes.minka.features.exchanges.domain.ExchangeGroup
import com.trinitybytes.minka.features.exchanges.presentation.components.RowTime
import com.trinitybytes.minka.features.exchanges.presentation.components.monthTitle
import com.trinitybytes.minka.features.exchanges.presentation.components.rowTime
import com.trinitybytes.minka.features.exchanges.presentation.components.shortDate
import com.trinitybytes.minka.navigation.LocalExchangesRequest
import com.trinitybytes.minka.navigation.LocalOpenExchangeId
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId

/** What the list can ask for; the stateless content receives it instead of a ViewModel. */
data class ExchangesActions(
    val onOpen: (Exchange) -> Unit = {},
    val onRate: (Exchange) -> Unit = {},
    val onExplore: () -> Unit = {},
    val onSelectTab: (ExchangesTabKind) -> Unit = {},
    val onClearFilter: () -> Unit = {},
    val onRetry: () -> Unit = {},
    val onUndoReject: () -> Unit = {},
)

/**
 * Mis intercambios (Figma 6.04–6.06, 6.22–6.27): the Intercambios tab root. Requests from other screens (the
 * 6.27 filter, the 6.26 rejection) arrive through [LocalExchangesRequest].
 */
@Composable
fun ExchangesScreen(
    onOpenThread: (String) -> Unit,
    onRate: (String) -> Unit,
    onExplore: () -> Unit,
    viewModel: ExchangesViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val request = LocalExchangesRequest.current
    LaunchedEffect(request) { request?.let(viewModel::onRequest) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val failed = stringResource(R.string.exchanges_action_failed)
    ObserveAsEvents(viewModel.events) { event ->
        when (event) {
            ExchangesEvent.RejectFailed -> scope.launch { snackbar.showSnackbar(failed) }
        }
    }
    ExchangesContent(
        state = state,
        now = Instant.now(),
        zone = ZoneId.systemDefault(),
        snackbar = snackbar,
        selectedId = LocalOpenExchangeId.current,
        actions = ExchangesActions(
            onOpen = { onOpenThread(it.id) },
            onRate = { onRate(it.id) },
            onExplore = onExplore,
            onSelectTab = viewModel::selectTab,
            onClearFilter = viewModel::clearFilter,
            onRetry = viewModel::retry,
            onUndoReject = viewModel::undoReject,
        ),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExchangesContent(
    state: ExchangesUiState,
    now: Instant,
    zone: ZoneId,
    snackbar: SnackbarHostState,
    actions: ExchangesActions,
    modifier: Modifier = Modifier,
    selectedId: String? = null,
) {
    MinkaMessageEffect(
        hostState = snackbar,
        message = if (state.offline) state.exchanges else null,
        text = stringResource(R.string.exchanges_offline),
        actionLabel = stringResource(R.string.exchanges_retry),
        onShown = {},
        onAction = actions.onRetry,
    )
    MinkaMessageEffect(
        hostState = snackbar,
        message = state.pendingReject,
        text = state.pendingReject?.let { stringResource(R.string.exchanges_rejected, it.counterpartName) },
        actionLabel = stringResource(R.string.exchanges_undo),
        onShown = {},
        onAction = actions.onUndoReject,
    )
    if (state.failed) {
        if (state.offlineFailure) MinkaOfflineScreen(onBack = null, onRetry = actions.onRetry)
        else MinkaLoadErrorScreen(onBack = null, onRetry = actions.onRetry)
        return
    }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Box(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(Modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection)) {
            // Finding 6: no search icon until a search state exists.
            MinkaTopAppBar(
                title = stringResource(R.string.exchanges_title),
                size = MinkaTopAppBarSize.Large,
                scrollBehavior = scrollBehavior,
            )
            PrimaryTabRow(
                selectedTabIndex = state.tab.ordinal,
                modifier = Modifier.padding(horizontal = MinkaSpacing.s16),
                containerColor = MaterialTheme.colorScheme.background,
            ) {
                ExchangesTabKind.entries.forEach { tab ->
                    Tab(
                        selected = state.tab == tab,
                        onClick = { actions.onSelectTab(tab) },
                        text = {
                            Text(
                                stringResource(
                                    if (tab == ExchangesTabKind.ACTIVE) R.string.exchanges_tab_active
                                    else R.string.exchanges_tab_history,
                                ),
                            )
                        },
                    )
                }
            }
            when {
                state.loading -> ExchangesSkeleton()
                state.tab == ExchangesTabKind.ACTIVE -> ActiveTab(state, now, zone, actions, selectedId)
                else -> HistoryTab(state, zone, actions, selectedId)
            }
        }
        MinkaSnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
private fun ActiveTab(
    state: ExchangesUiState,
    now: Instant,
    zone: ZoneId,
    actions: ExchangesActions,
    selectedId: String?,
) {
    val sections = state.sections
    val filter = state.filter
    if (sections.isEmpty() && filter == null) {
        if (state.history.isEmpty()) NoExchanges(actions.onExplore)
        else NoActiveExchanges(actions.onExplore) { actions.onSelectTab(ExchangesTabKind.HISTORY) }
        return
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = ListBottomPadding)) {
        if (filter != null) {
            item(key = "filter", contentType = "filter") { FilterChip(filter, actions.onClearFilter) }
            if (sections.isEmpty()) {
                item(key = "filter-empty", contentType = "notice") {
                    Text(
                        stringResource(R.string.exchanges_filter_empty),
                        modifier = Modifier.padding(MinkaSpacing.s16),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        sections.forEach { section ->
            item(key = "group-${section.group}", contentType = "heading") {
                GroupHeading(stringResource(section.group.titleRes))
            }
            items(section.exchanges, key = { it.id }, contentType = { "row" }) { exchange ->
                ExchangeRow(
                    modifier = rowMotion(),
                    exchange = exchange,
                    time = rowTime(exchange.updatedAt, now, zone),
                    filtered = filter != null,
                    offline = state.offline,
                    onOpen = actions.onOpen,
                    onRate = actions.onRate,
                    selected = exchange.id == selectedId,
                )
            }
        }
    }
}

@Composable
private fun HistoryTab(state: ExchangesUiState, zone: ZoneId, actions: ExchangesActions, selectedId: String?) {
    val months = historyMonths(state.history, zone)
    if (months.isEmpty()) {
        EmptyState(
            title = stringResource(R.string.exchanges_history_empty_title),
            body = stringResource(R.string.exchanges_history_empty_body),
        )
        return
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = ListBottomPadding)) {
        months.forEach { month ->
            item(key = "month-${month.month}", contentType = "heading") {
                GroupHeading(monthTitle(month.month.atDay(1)))
            }
            historyRows(month.exchanges, zone, state.offline, actions, selectedId)
        }
    }
}

private fun LazyListScope.historyRows(
    exchanges: List<Exchange>,
    zone: ZoneId,
    offline: Boolean,
    actions: ExchangesActions,
    selectedId: String?,
) {
    items(exchanges, key = { "history-${it.id}" }, contentType = { "row" }) { exchange ->
        ExchangeRow(
            modifier = rowMotion(),
            exchange = exchange,
            time = RowTime.Date(shortDate(exchange.updatedAt.atZone(zone).toLocalDate())),
            filtered = false,
            offline = offline,
            onOpen = actions.onOpen,
            onRate = actions.onRate,
            selected = exchange.id == selectedId,
        )
    }
}

/** Rows slide into place when the list changes (a new proposal, a state moving a row to another group). */
@Composable
private fun LazyItemScope.rowMotion(): Modifier = Modifier.animateItem(
    fadeInSpec = minkaEffectsSpec(),
    placementSpec = minkaSpatialSpec(),
    fadeOutSpec = minkaEffectsSpec(),
)

private val ListBottomPadding = 88.dp

private val ExchangeGroup.titleRes: Int get() = when (this) {
    ExchangeGroup.TO_RATE -> R.string.exchanges_group_to_rate
    ExchangeGroup.TO_ANSWER -> R.string.exchanges_group_to_answer
    ExchangeGroup.COORDINATING -> R.string.exchanges_group_coordinating
    ExchangeGroup.WAITING -> R.string.exchanges_group_waiting
    ExchangeGroup.HISTORY -> R.string.exchanges_tab_history
}

@Composable
private fun GroupHeading(text: String) {
    Text(
        text,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = MinkaSpacing.s16, end = MinkaSpacing.s16, top = MinkaSpacing.s16, bottom = MinkaSpacing.s4)
            .semantics { heading() },
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** 6.27: the listing the list is narrowed to; its close clears the filter. */
@Composable
private fun FilterChip(filter: ListingFilter, onClear: () -> Unit) {
    val clear = stringResource(R.string.exchanges_filter_clear, filter.title)
    InputChip(
        selected = true,
        onClick = onClear,
        label = { Text(filter.title) },
        modifier = Modifier
            .padding(start = MinkaSpacing.s16, top = MinkaSpacing.s16)
            .semantics { contentDescription = clear },
        trailingIcon = {
            Icon(Icons.Rounded.Close, contentDescription = null, Modifier.size(InputChipDefaults.IconSize))
        },
        shape = MinkaShapes.full,
        colors = InputChipDefaults.inputChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.inverseSurface,
            selectedLabelColor = MaterialTheme.colorScheme.inverseOnSurface,
            selectedTrailingIconColor = MaterialTheme.colorScheme.inverseOnSurface,
        ),
    )
}

/** 6.22: rows of bones shaped like the trade pair and two text lines. */
@Composable
private fun ExchangesSkeleton() {
    val loading = stringResource(R.string.exchanges_loading)
    Column(
        Modifier.fillMaxWidth().padding(MinkaSpacing.s16).semantics { contentDescription = loading },
        verticalArrangement = Arrangement.spacedBy(MinkaSpacing.s24),
    ) {
        repeat(SKELETON_ROWS) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(MinkaSpacing.s12),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(width = 77.dp, height = 48.dp).background(bone(), RoundedCornerShape(24.dp)))
                Column(verticalArrangement = Arrangement.spacedBy(MinkaSpacing.s8)) {
                    Box(Modifier.width(180.dp).height(16.dp).background(bone(), RoundedCornerShape(8.dp)))
                    Box(Modifier.width(120.dp).height(16.dp).background(bone(), RoundedCornerShape(8.dp)))
                }
            }
        }
    }
}

private const val SKELETON_ROWS = 5

@Composable
private fun bone() = MaterialTheme.colorScheme.surfaceContainerHigh

/** 6.06: nobody has traded yet; the way in is exploring listings nearby. */
@Composable
private fun NoExchanges(onExplore: () -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(MinkaSpacing.s16),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(MinkaSpacing.s16),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(IllustrationHeight)
                .background(MinkaTheme.colors.skyContainer, MinkaShapes.bento),
        ) {
            SwapDisc(Modifier.padding(MinkaSpacing.s16))
            MinkaSticker(
                text = stringResource(R.string.exchanges_empty_sticker),
                modifier = Modifier.align(Alignment.BottomStart).padding(MinkaSpacing.s16),
                tone = MinkaStickerTone.Paper,
                rotation = -4f,
            )
        }
        Text(
            stringResource(R.string.exchanges_empty_title),
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
        )
        Text(
            stringResource(R.string.exchanges_empty_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        MinkaButton(
            text = stringResource(R.string.exchanges_explore),
            onClick = onExplore,
            modifier = Modifier.fillMaxWidth(),
            leadingIcon = Icons.Rounded.Explore,
            size = MinkaButtonSize.Large,
        )
    }
}

private val IllustrationHeight = 160.dp

/** 6.24: nothing active, but closed exchanges exist in Historial. */
@Composable
private fun NoActiveExchanges(onExplore: () -> Unit, onViewHistory: () -> Unit) {
    EmptyState(
        title = stringResource(R.string.exchanges_active_empty_title),
        body = stringResource(R.string.exchanges_active_empty_body),
    ) {
        MinkaButton(
            text = stringResource(R.string.exchanges_explore),
            onClick = onExplore,
            modifier = Modifier.fillMaxWidth(),
            leadingIcon = Icons.Rounded.Explore,
            size = MinkaButtonSize.Large,
        )
        MinkaButton(
            text = stringResource(R.string.exchanges_view_history),
            onClick = onViewHistory,
            style = MinkaButtonStyle.Text,
        )
    }
}

/**
 * 6.04 expanded with nothing chosen (Figma `527:9749`): the detail pane invites to pick an exchange; no thread
 * opens by itself.
 */
@Composable
fun ExchangesDetailPlaceholder(modifier: Modifier = Modifier) {
    Surface(
        modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.End))
            .padding(top = MinkaSpacing.s8, end = MinkaSpacing.s16, bottom = MinkaSpacing.s16),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
    ) {
        EmptyState(
            title = stringResource(R.string.exchanges_pick_title),
            body = stringResource(R.string.exchanges_pick_body),
        )
    }
}

@Composable
private fun EmptyState(title: String, body: String, actions: @Composable () -> Unit = {}) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(MinkaSpacing.s24),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(MinkaSpacing.s16, Alignment.CenterVertically),
    ) {
        SwapDisc()
        Text(title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        Text(
            body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        actions()
    }
}

@Composable
private fun SwapDisc(modifier: Modifier = Modifier) {
    Box(
        modifier.size(56.dp).background(MinkaTheme.colors.sky, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Rounded.SwapHoriz, contentDescription = null, tint = MinkaTheme.colors.onSky)
    }
}
