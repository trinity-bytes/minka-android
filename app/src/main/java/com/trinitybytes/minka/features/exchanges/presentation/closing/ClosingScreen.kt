package com.trinitybytes.minka.features.exchanges.presentation.closing

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SyncProblem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trinitybytes.minka.R
import com.trinitybytes.minka.core.designsystem.component.MinkaButton
import com.trinitybytes.minka.core.designsystem.component.MinkaButtonSize
import com.trinitybytes.minka.core.designsystem.component.MinkaButtonStyle
import com.trinitybytes.minka.core.designsystem.component.MinkaErrorState
import com.trinitybytes.minka.core.designsystem.component.MinkaLoadingIndicator
import com.trinitybytes.minka.core.designsystem.component.MinkaOfflineScreen
import com.trinitybytes.minka.core.designsystem.component.MinkaSnackbarHost
import com.trinitybytes.minka.core.designsystem.component.MinkaTopAppBar
import com.trinitybytes.minka.core.designsystem.component.ObserveAsEvents
import com.trinitybytes.minka.core.designsystem.component.isExpandedWindow
import com.trinitybytes.minka.core.designsystem.theme.MinkaSpacing
import com.trinitybytes.minka.core.designsystem.theme.MinkaTheme
import com.trinitybytes.minka.features.exchanges.domain.Exchange
import com.trinitybytes.minka.features.exchanges.domain.ExchangesError
import com.trinitybytes.minka.features.exchanges.presentation.components.FormPanel
import com.trinitybytes.minka.features.exchanges.presentation.components.firstName
import kotlinx.coroutines.launch
import java.time.ZoneId

/** What the closing screens ask for; the stateless content receives it instead of a ViewModel. */
data class ClosingActions(
    val onBack: () -> Unit = {},
    val onRetryLoad: () -> Unit = {},
    val onScan: () -> Unit = {},
    val onScanInstead: () -> Unit = {},
    val onTypeInstead: () -> Unit = {},
    val onTypedChange: (String) -> Unit = {},
    val onSubmitTyped: () -> Unit = {},
    val onConfirm: () -> Unit = {},
    val onNotYet: () -> Unit = {},
    val onRetryClose: () -> Unit = {},
    /** "Calificar a Lucía" (6.45 → 6.17). */
    val onRate: () -> Unit = {},
    /** "Ir a Intercambios" (6.15, 6.45). */
    val onOpenExchanges: () -> Unit = {},
)

/** 6.12–6.15 and 6.41–6.48. Polls only while resumed, so the system scanner on top pauses it. */
@Composable
fun ClosingScreen(
    route: ClosingRoute,
    onBack: () -> Unit,
    onRate: (String) -> Unit,
    onOpenExchanges: () -> Unit,
    viewModel: ClosingViewModel = hiltViewModel<ClosingViewModel, ClosingViewModel.Factory>(
        creationCallback = { it.create(route) },
    ),
) {
    val state by viewModel.state.collectAsStateWithLifecycle(minActiveState = Lifecycle.State.RESUMED)
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val needsConnection = stringResource(R.string.closing_needs_connection)
    val failed = stringResource(R.string.exchanges_action_failed)
    val unavailable = stringResource(R.string.closing_scanner_unavailable)
    val scan = rememberCodeScanner(
        onScanned = viewModel::onScanned,
        onUnavailable = {
            viewModel.typeInstead()
            scope.launch { snackbar.showSnackbar(unavailable) }
        },
    )
    LaunchedEffect(state.scanRequest) { if (state.scanRequest > 0) scan() }
    ObserveAsEvents(viewModel.events) { event ->
        when (event) {
            ClosingEvent.Back -> onBack()
            ClosingEvent.NeedsConnection -> scope.launch { snackbar.showSnackbar(needsConnection) }
            ClosingEvent.ActionFailed -> scope.launch { snackbar.showSnackbar(failed) }
        }
    }
    ClosingContent(
        state = state,
        snackbar = snackbar,
        expanded = isExpandedWindow(),
        actions = ClosingActions(
            onBack = onBack,
            onRetryLoad = viewModel::reload,
            onScan = scan,
            onScanInstead = viewModel::scanInstead,
            onTypeInstead = viewModel::typeInstead,
            onTypedChange = viewModel::onTypedChange,
            onSubmitTyped = viewModel::submitTyped,
            onConfirm = viewModel::confirm,
            onNotYet = viewModel::notYet,
            onRetryClose = viewModel::retry,
            onRate = { onRate(route.exchangeId) },
            onOpenExchanges = onOpenExchanges,
        ),
    )
}

@Composable
fun ClosingContent(
    state: ClosingUiState,
    actions: ClosingActions,
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
    zone: ZoneId = ZoneId.systemDefault(),
    expanded: Boolean = false,
) {
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        val exchange = state.exchange
        val stage = state.stage
        FormPanel(expanded) {
            when {
                stage == ClosingStage.LOADING ->
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { MinkaLoadingIndicator() }
                exchange == null && state.error == ExchangesError.Offline ->
                    MinkaOfflineScreen(onBack = actions.onBack, onRetry = actions.onRetryLoad)
                exchange == null || stage == ClosingStage.UNAVAILABLE -> Unavailable(actions.onBack)
                else -> Stage(state, stage, exchange, actions, zone, expanded)
            }
        }
        MinkaSnackbarHost(
            snackbar,
            Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.safeDrawing),
        )
    }
}

@Composable
private fun Stage(
    state: ClosingUiState,
    stage: ClosingStage,
    exchange: Exchange,
    actions: ClosingActions,
    zone: ZoneId,
    expanded: Boolean,
) {
    val name = firstName(exchange.counterpart.name)
    when (stage) {
        ClosingStage.COMPLETED -> Completed(exchange, name, actions, zone)
        ClosingStage.SAVED_OFFLINE -> Outcome(
            icon = Icons.Rounded.CloudOff,
            iconContainer = MinkaTheme.colors.sky,
            iconTint = MinkaTheme.colors.onSky,
            title = stringResource(R.string.closing_saved_title),
            body = stringResource(R.string.closing_saved_body, name),
        ) {
            MinkaButton(
                stringResource(R.string.closing_go_exchanges),
                onClick = actions.onOpenExchanges,
                modifier = Modifier.fillMaxWidth(),
                size = MinkaButtonSize.Large,
            )
        }
        ClosingStage.SYNC_FAILED -> Outcome(
            icon = Icons.Rounded.SyncProblem,
            iconContainer = MinkaTheme.colors.coralContainer,
            iconTint = MaterialTheme.colorScheme.error,
            title = stringResource(R.string.closing_failed_title),
            body = stringResource(R.string.closing_failed_body, name),
            onBack = actions.onBack,
        ) {
            MinkaButton(
                stringResource(R.string.closing_retry),
                onClick = actions.onRetryClose,
                modifier = Modifier.fillMaxWidth(),
                leadingIcon = Icons.Rounded.Refresh,
                size = MinkaButtonSize.Large,
                loading = state.retrying,
            )
            MinkaButton(
                stringResource(R.string.closing_write_to, name),
                onClick = actions.onBack,
                style = MinkaButtonStyle.Text,
            )
        }
        else -> {
            when (state.mode) {
                ClosingMode.SCAN -> ScanBase(name, actions)
                ClosingMode.TYPE -> TypeBase(state, name, actions)
                ClosingMode.SHOW, ClosingMode.STATUS -> ShowCode(state, name, actions)
            }
            when {
                stage == ClosingStage.CONFIRM -> ConfirmSheet(state, exchange, name, actions, expanded)
                stage == ClosingStage.WAITING -> WaitingSheet(exchange, name, actions, expanded)
                stage == ClosingStage.SCAN && state.scanError -> OtherCodeSheet(name, actions, expanded)
            }
        }
    }
}

@Composable
private fun Unavailable(onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        MinkaTopAppBar(title = "", onBack = onBack)
        Box(Modifier.fillMaxSize().padding(MinkaSpacing.s16), contentAlignment = Alignment.Center) {
            MinkaErrorState(
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                title = stringResource(R.string.closing_unavailable_title),
                body = stringResource(R.string.closing_unavailable_body),
                actionText = stringResource(R.string.closing_back_to_thread),
                onAction = onBack,
            )
        }
    }
}
