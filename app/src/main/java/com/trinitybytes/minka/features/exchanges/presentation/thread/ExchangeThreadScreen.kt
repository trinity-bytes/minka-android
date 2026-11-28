package com.trinitybytes.minka.features.exchanges.presentation.thread

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trinitybytes.minka.R
import com.trinitybytes.minka.core.designsystem.component.MinkaButton
import com.trinitybytes.minka.core.designsystem.component.MinkaButtonSize
import com.trinitybytes.minka.core.designsystem.component.MinkaButtonStyle
import com.trinitybytes.minka.core.designsystem.component.MinkaLoadErrorScreen
import com.trinitybytes.minka.core.designsystem.component.MinkaLoadingIndicator
import com.trinitybytes.minka.core.designsystem.component.MinkaOfflineScreen
import com.trinitybytes.minka.core.designsystem.component.MinkaSnackbarHost
import com.trinitybytes.minka.core.designsystem.component.ObserveAsEvents
import com.trinitybytes.minka.core.designsystem.theme.MinkaSpacing
import com.trinitybytes.minka.features.exchanges.domain.Exchange
import com.trinitybytes.minka.features.exchanges.domain.ExchangeListing
import com.trinitybytes.minka.features.exchanges.domain.ExchangeRole
import com.trinitybytes.minka.features.exchanges.domain.ExchangesError
import com.trinitybytes.minka.features.exchanges.domain.Message
import com.trinitybytes.minka.features.exchanges.presentation.ExchangeThreadRoute
import com.trinitybytes.minka.features.exchanges.presentation.components.ExchangeThreadHeader
import com.trinitybytes.minka.features.items.presentation.component.ListingPhoto
import kotlinx.coroutines.launch

/** What the thread can ask for; the stateless content receives it instead of a ViewModel. */
data class ThreadActions(
    val onBack: (() -> Unit)? = {},
    val onOpenListing: (String) -> Unit = {},
    val onAccept: () -> Unit = {},
    /** "Rechazar": the list sends it after its undo snackbar (6.26). */
    val onReject: (Exchange) -> Unit = {},
    val onRetry: () -> Unit = {},
)

/**
 * The exchange thread (finding 15). T2 builds 6.07, the received proposal: header and stepper, what the other
 * person offers (each item opens its 4.01 detail), the messages, and "Rechazar" / "Aceptar".
 * TODO(T3): the chat composer, coordination, the overflow menu and the other thread states replace the
 * read-only message list below.
 */
@Composable
fun ExchangeThreadScreen(
    route: ExchangeThreadRoute,
    actions: ThreadActions,
    viewModel: ExchangeThreadViewModel = hiltViewModel<ExchangeThreadViewModel, ExchangeThreadViewModel.Factory>(
        creationCallback = { it.create(route) },
    ),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val failed = stringResource(R.string.exchanges_action_failed)
    ObserveAsEvents(viewModel.events) { event ->
        when (event) {
            ThreadEvent.AcceptFailed -> scope.launch { snackbar.showSnackbar(failed) }
        }
    }
    ExchangeThreadContent(
        state = state,
        actions = actions.copy(onAccept = viewModel::accept, onRetry = viewModel::retry),
        snackbar = snackbar,
    )
}

@Composable
fun ExchangeThreadContent(state: ThreadUiState, actions: ThreadActions, snackbar: SnackbarHostState) {
    val exchange = state.exchange
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        when {
            exchange != null -> Column(Modifier.fillMaxSize()) {
                ExchangeThreadHeader(exchange, actions.onOpenListing, onBack = actions.onBack)
                ThreadBody(state, exchange, actions, Modifier.weight(1f))
                if (state.canAnswer) AnswerBar(state.acting, actions.onAccept) { actions.onReject(exchange) }
            }
            state.loading -> {
                val loading = stringResource(R.string.thread_loading)
                MinkaLoadingIndicator(Modifier.align(Alignment.Center).semantics { contentDescription = loading })
            }
            state.error == ExchangesError.Offline ->
                MinkaOfflineScreen(onBack = actions.onBack, onRetry = actions.onRetry)
            else -> MinkaLoadErrorScreen(onBack = actions.onBack, onRetry = actions.onRetry)
        }
        MinkaSnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
private fun ThreadBody(state: ThreadUiState, exchange: Exchange, actions: ThreadActions, modifier: Modifier) {
    val messages = state.thread?.messages.orEmpty().filterIsInstance<Message.Text>()
    val offeredByCounterpart = exchange.viewerRole == ExchangeRole.OWNER
    LazyColumn(
        modifier.fillMaxWidth(),
        contentPadding = PaddingValues(vertical = MinkaSpacing.s8),
        verticalArrangement = Arrangement.spacedBy(MinkaSpacing.s8),
    ) {
        item(key = "offered-title", contentType = "heading") {
            Text(
                stringResource(if (offeredByCounterpart) R.string.thread_offers_you else R.string.thread_you_offer),
                modifier = Modifier.padding(horizontal = MinkaSpacing.s16).semantics { heading() },
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        items(exchange.offered, key = { "offered-${it.id}" }, contentType = { "offered" }) { listing ->
            OfferedRow(listing) { actions.onOpenListing(listing.id) }
        }
        items(messages, key = { it.id }, contentType = { "message" }) { message ->
            Bubble(message, mine = message.author == exchange.viewerRole)
        }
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

@Composable
private fun Bubble(message: Message.Text, mine: Boolean) {
    val scheme = MaterialTheme.colorScheme
    Box(Modifier.fillMaxWidth().padding(horizontal = MinkaSpacing.s16)) {
        Text(
            message.text,
            modifier = Modifier
                .align(if (mine) Alignment.CenterEnd else Alignment.CenterStart)
                .widthIn(max = BubbleMaxWidth)
                .background(
                    if (mine) scheme.primaryContainer else scheme.surfaceContainerLowest,
                    RoundedCornerShape(20.dp),
                )
                .padding(horizontal = MinkaSpacing.s16, vertical = MinkaSpacing.s12),
            style = MaterialTheme.typography.bodyLarge,
            color = if (mine) scheme.onPrimaryContainer else scheme.onSurface,
        )
    }
}

private val BubbleMaxWidth = 296.dp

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
    val padding = Modifier
        .fillMaxWidth()
        .windowInsetsPadding(WindowInsets.navigationBars)
        .padding(MinkaSpacing.s16)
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
