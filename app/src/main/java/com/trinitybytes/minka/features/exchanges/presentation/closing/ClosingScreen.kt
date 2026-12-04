package com.trinitybytes.minka.features.exchanges.presentation.closing

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.SyncProblem
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trinitybytes.minka.R
import com.trinitybytes.minka.core.designsystem.component.FormMaxWidth
import com.trinitybytes.minka.core.designsystem.component.MinkaBottomSheet
import com.trinitybytes.minka.core.designsystem.component.MinkaButton
import com.trinitybytes.minka.core.designsystem.component.MinkaButtonSize
import com.trinitybytes.minka.core.designsystem.component.MinkaButtonStyle
import com.trinitybytes.minka.core.designsystem.component.MinkaCodeInput
import com.trinitybytes.minka.core.designsystem.component.MinkaErrorState
import com.trinitybytes.minka.core.designsystem.component.MinkaExpressiveShapes
import com.trinitybytes.minka.core.designsystem.component.MinkaLoadingIndicator
import com.trinitybytes.minka.core.designsystem.component.MinkaOfflineScreen
import com.trinitybytes.minka.core.designsystem.component.MinkaSnackbarHost
import com.trinitybytes.minka.core.designsystem.component.MinkaSticker
import com.trinitybytes.minka.core.designsystem.component.MinkaTopAppBar
import com.trinitybytes.minka.core.designsystem.component.ObserveAsEvents
import com.trinitybytes.minka.core.designsystem.component.formColumnWidth
import com.trinitybytes.minka.core.designsystem.component.isExpandedWindow
import com.trinitybytes.minka.core.designsystem.theme.MinkaElevation
import com.trinitybytes.minka.core.designsystem.theme.MinkaSpacing
import com.trinitybytes.minka.core.designsystem.theme.MinkaTheme
import com.trinitybytes.minka.core.designsystem.theme.minkaShadow
import com.trinitybytes.minka.features.exchanges.domain.ClosingCodes
import com.trinitybytes.minka.features.exchanges.domain.Exchange
import com.trinitybytes.minka.features.exchanges.domain.ExchangeListing
import com.trinitybytes.minka.features.exchanges.domain.ExchangesError
import com.trinitybytes.minka.features.exchanges.domain.Meeting
import com.trinitybytes.minka.features.exchanges.presentation.components.FormPanel
import com.trinitybytes.minka.features.exchanges.presentation.components.PeruLocale
import com.trinitybytes.minka.features.exchanges.presentation.components.firstName
import com.trinitybytes.minka.features.exchanges.presentation.components.sideTitle
import com.trinitybytes.minka.features.exchanges.presentation.components.viewerGets
import com.trinitybytes.minka.features.exchanges.presentation.components.viewerGives
import com.trinitybytes.minka.features.items.presentation.component.ListingPhoto
import kotlinx.coroutines.launch
import java.time.ZoneId
import java.time.format.DateTimeFormatter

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

/** A plain page for the stages that have their own title: back arrow, scrolling body, actions at the bottom. */
@Composable
private fun Page(
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    bottom: @Composable ColumnScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
            .imePadding(),
    ) {
        MinkaTopAppBar(title = "", onBack = onBack)
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = MinkaSpacing.s16),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(Modifier.formColumnWidth(), content = content)
        }
        Column(
            Modifier.fillMaxWidth().padding(MinkaSpacing.s16),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(MinkaSpacing.s4),
        ) {
            Column(Modifier.formColumnWidth(), horizontalAlignment = Alignment.CenterHorizontally, content = bottom)
        }
    }
}

@Composable
private fun Title(text: String, modifier: Modifier = Modifier, center: Boolean = false) {
    Text(
        text,
        modifier = modifier.fillMaxWidth().semantics { heading() },
        style = MaterialTheme.typography.headlineMedium,
        textAlign = if (center) TextAlign.Center else TextAlign.Start,
    )
}

@Composable
private fun Body(text: String, modifier: Modifier = Modifier, center: Boolean = false) {
    Text(
        text,
        modifier = modifier.fillMaxWidth(),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = if (center) TextAlign.Center else TextAlign.Start,
    )
}

/** E5: codes in Inter with tabular figures and a slashed zero, so K/R, 8/B and 2/Z never blur. */
private val CodeStyle: TextStyle
    @Composable get() = MaterialTheme.typography.titleMedium.copy(
        fontSize = 24.sp,
        lineHeight = 32.sp,
        letterSpacing = 1.sp,
        fontFeatureSettings = "tnum, zero",
    )

/** 6.12: the code and its QR, centered, never stretched; the window is bright while it shows. */
@Composable
private fun ShowCode(state: ClosingUiState, name: String, actions: ClosingActions) {
    KeepScreenBright()
    Page(
        onBack = actions.onBack,
        bottom = {
            Row(
                Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MinkaSpacing.s12),
            ) {
                MinkaLoadingIndicator(Modifier.size(32.dp))
                Text(
                    stringResource(R.string.closing_waiting_scan, name),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            MinkaButton(
                stringResource(R.string.closing_scan_instead),
                onClick = actions.onScanInstead,
                style = MinkaButtonStyle.Text,
                leadingIcon = Icons.Rounded.QrCodeScanner,
            )
        },
    ) {
        Title(stringResource(R.string.closing_show_title))
        Spacer(Modifier.size(MinkaSpacing.s16))
        Body(stringResource(R.string.closing_show_body, name), center = true)
        Spacer(Modifier.size(MinkaSpacing.s32))
        val code = state.code
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MinkaTheme.colors.raised,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        ) {
            Column(
                Modifier.padding(MinkaSpacing.s24),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(MinkaSpacing.s16),
            ) {
                Box(Modifier.size(QrSize), contentAlignment = Alignment.Center) {
                    if (code == null) {
                        MinkaLoadingIndicator()
                    } else {
                        QrCode(
                            code.payload,
                            stringResource(R.string.closing_qr_description),
                            MaterialTheme.colorScheme.onSurface,
                            Modifier.size(QrSize),
                        )
                    }
                }
                Text(code?.code ?: ClosingCodes.EXAMPLE, style = CodeStyle, color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

private val QrSize = 200.dp

/** The page under the system scanner (6.41): it opens by itself, and comes back here when closed. */
@Composable
private fun ScanBase(name: String, actions: ClosingActions) {
    Page(
        onBack = actions.onBack,
        bottom = {
            MinkaButton(
                stringResource(R.string.closing_scan_open),
                onClick = actions.onScan,
                modifier = Modifier.fillMaxWidth(),
                leadingIcon = Icons.Rounded.QrCodeScanner,
                size = MinkaButtonSize.Large,
            )
            MinkaButton(stringResource(R.string.close_type), onClick = actions.onTypeInstead, style = MinkaButtonStyle.Text)
        },
    ) {
        Title(stringResource(R.string.closing_scan_title, name))
        Spacer(Modifier.size(MinkaSpacing.s16))
        Body(stringResource(R.string.closing_scan_body, name))
        Spacer(Modifier.size(MinkaSpacing.s32))
        Hero(Icons.Rounded.QrCodeScanner, MinkaTheme.colors.mint, MaterialTheme.colorScheme.primary)
    }
}

/** 6.14 and 6.43: the fixed prefix is shown, only the four variable characters are typed (finding 16). */
@Composable
private fun TypeBase(state: ClosingUiState, name: String, actions: ClosingActions) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    Page(
        onBack = actions.onBack,
        bottom = {
            MinkaButton(
                stringResource(R.string.closing_continue),
                onClick = actions.onSubmitTyped,
                modifier = Modifier.fillMaxWidth(),
                size = MinkaButtonSize.Large,
            )
        },
    ) {
        Title(stringResource(R.string.closing_type_title))
        Spacer(Modifier.size(MinkaSpacing.s16))
        Body(stringResource(R.string.closing_type_body, name))
        Spacer(Modifier.size(MinkaSpacing.s24))
        val label = stringResource(R.string.closing_type_label, name)
        Text(label, style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.size(MinkaSpacing.s8))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MinkaSpacing.s8)) {
            Text(ClosingCodes.PREFIX, style = CodeStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
            // The field keeps its own text so fast typing never races the ViewModel's state round trip.
            var typed by rememberSaveable { mutableStateOf(state.typed) }
            MinkaCodeInput(
                value = typed,
                onValueChange = {
                    typed = cleanTypedCode(it)
                    actions.onTypedChange(typed)
                },
                length = ClosingCodes.LENGTH,
                label = label,
                modifier = Modifier.weight(1f).focusRequester(focus),
                isError = state.typedError,
                onDone = actions.onSubmitTyped,
                accept = Char::isLetterOrDigit,
                keyboardType = KeyboardType.Ascii,
                textStyle = CodeStyle,
            )
        }
        Spacer(Modifier.size(MinkaSpacing.s8))
        val error = when {
            !state.typedError -> null
            state.typed.length < ClosingCodes.LENGTH -> stringResource(R.string.closing_type_incomplete)
            else -> stringResource(R.string.closing_type_error, name)
        }
        Text(
            error ?: stringResource(R.string.closing_type_example, ClosingCodes.EXAMPLE),
            modifier = Modifier.semantics { if (error != null) liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.bodySmall,
            color = if (error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** One action of a closing prompt; the first is filled, the second a text button. */
internal class PromptAction(val text: String, val onClick: () -> Unit, val loading: Boolean = false)

/**
 * The closing prompts (6.13, 6.42, 6.44): a bottom sheet on compact windows with the actions stacked, a centered
 * dialog on expanded ones (Figma `528:10585`) with them side by side, the text button first as M3 dialogs ask.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ClosingPrompt(
    title: String,
    onDismiss: () -> Unit,
    dialog: Boolean,
    primary: PromptAction?,
    secondary: PromptAction,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (!dialog) {
        MinkaBottomSheet(title = title, onDismiss = onDismiss) {
            content()
            if (primary != null) {
                MinkaButton(
                    primary.text,
                    onClick = primary.onClick,
                    modifier = Modifier.fillMaxWidth(),
                    size = MinkaButtonSize.Large,
                    loading = primary.loading,
                )
            }
            MinkaButton(
                secondary.text,
                onClick = secondary.onClick,
                modifier = Modifier.align(Alignment.CenterHorizontally),
                style = MinkaButtonStyle.Text,
            )
        }
        return
    }
    BasicAlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        ExpandedClosingPromptBody(title, primary, secondary, content)
    }
}

@Composable
internal fun ExpandedClosingPromptBody(
    title: String,
    primary: PromptAction?,
    secondary: PromptAction,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = MaterialTheme.shapes.extraLarge
    Surface(
        modifier = Modifier
            .padding(horizontal = MinkaSpacing.s16)
            .widthIn(max = FormMaxWidth)
            .fillMaxWidth()
            .minkaShadow(MinkaElevation.modal, shape),
        shape = shape,
        color = MinkaTheme.colors.overlay,
    ) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(MinkaSpacing.s24),
            verticalArrangement = Arrangement.spacedBy(MinkaSpacing.s16),
        ) {
            Text(
                title,
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            content()
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(MinkaSpacing.s8, Alignment.End),
                verticalArrangement = Arrangement.spacedBy(MinkaSpacing.s8),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                MinkaButton(secondary.text, onClick = secondary.onClick, style = MinkaButtonStyle.Text)
                if (primary != null) {
                    MinkaButton(
                        primary.text,
                        onClick = primary.onClick,
                        size = MinkaButtonSize.Large,
                        loading = primary.loading,
                    )
                }
            }
        }
    }
}

/** 6.13: the trade summary and the double confirmation; "Todavía no" goes back to the thread (finding 24). */
@Composable
private fun ConfirmSheet(state: ClosingUiState, exchange: Exchange, name: String, actions: ClosingActions, dialog: Boolean) {
    ClosingPrompt(
        title = stringResource(R.string.closing_confirm_title),
        onDismiss = actions.onNotYet,
        dialog = dialog,
        primary = PromptAction(stringResource(R.string.closing_confirm), actions.onConfirm, loading = state.confirming),
        secondary = PromptAction(stringResource(R.string.closing_not_yet), actions.onNotYet),
    ) {
        TradeSummary(exchange, past = false)
        if (state.counterpartConfirmed) Check(stringResource(R.string.closing_counterpart_confirmed, name))
    }
}

/** 6.44: the viewer confirmed; the prompt moves to 6.45 by itself when the other person confirms. */
@Composable
private fun WaitingSheet(exchange: Exchange, name: String, actions: ClosingActions, dialog: Boolean) {
    ClosingPrompt(
        title = stringResource(R.string.closing_waiting_title, name),
        onDismiss = actions.onBack,
        dialog = dialog,
        primary = null,
        secondary = PromptAction(stringResource(R.string.closing_back_to_thread), actions.onBack),
    ) {
        TradeSummary(exchange, past = false)
        Check(stringResource(R.string.closing_you_confirmed))
        Row(
            Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MinkaSpacing.s8),
        ) {
            MinkaLoadingIndicator(Modifier.size(24.dp))
            Text(
                stringResource(R.string.closing_waiting_other, name),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** 6.42: the scanner read a code of another exchange. */
@Composable
private fun OtherCodeSheet(name: String, actions: ClosingActions, dialog: Boolean) {
    ClosingPrompt(
        title = stringResource(R.string.closing_scan_other_title),
        onDismiss = actions.onTypeInstead,
        dialog = dialog,
        primary = PromptAction(stringResource(R.string.closing_scan_again), actions.onScanInstead),
        secondary = PromptAction(stringResource(R.string.close_type), actions.onTypeInstead),
    ) {
        Body(stringResource(R.string.closing_scan_other_body, name))
    }
}

@Composable
private fun Check(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MinkaSpacing.s8)) {
        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
    }
}

/** "Entregas: Bicicleta / Recibes: 2 libros", or the past tense of 6.45. */
@Composable
private fun TradeSummary(exchange: Exchange, past: Boolean) {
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
private fun Completed(exchange: Exchange, name: String, actions: ClosingActions, zone: ZoneId) {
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
            Box(
                Modifier
                    .padding(MinkaSpacing.s16)
                    .size(56.dp)
                    .background(MinkaTheme.colors.brand, MinkaExpressiveShapes.Cookie12),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Eco, contentDescription = null, tint = MinkaTheme.colors.onBrand)
            }
            exchange.meeting?.let { meeting ->
                MinkaSticker(
                    stickerLine(meeting, zone),
                    modifier = Modifier.align(Alignment.BottomStart).padding(MinkaSpacing.s16),
                    rotation = -4f,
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

/** "SÁB 5 DIC · PARQUE KENNEDY": the meeting on the 6.45 sticker. */
private fun stickerLine(meeting: Meeting, zone: ZoneId): String =
    "${StickerDay.format(meeting.at.atZone(zone)).replace(".", "")} · ${meeting.point.name}".uppercase(PeruLocale)

private val StickerDay: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE d MMM", PeruLocale)

private val StageHeight = 220.dp
private val StagePhoto = 176.dp

/** 6.15 and 6.48: one illustration, a title, a body and the way on. */
@Composable
private fun Outcome(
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

@Composable
private fun ColumnScope.Hero(icon: ImageVector, container: Color, tint: Color) {
    Box(
        Modifier
            .align(Alignment.CenterHorizontally)
            .size(HeroSize)
            .background(container, MinkaExpressiveShapes.Cookie12),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(48.dp), tint = tint)
    }
}

private val HeroSize = 112.dp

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
