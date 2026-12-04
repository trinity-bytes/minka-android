package com.trinitybytes.minka.features.exchanges.presentation.propose

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trinitybytes.minka.R
import com.trinitybytes.minka.core.designsystem.component.MinkaButton
import com.trinitybytes.minka.core.designsystem.component.MinkaButtonSize
import com.trinitybytes.minka.core.designsystem.component.MinkaButtonStyle
import com.trinitybytes.minka.core.designsystem.component.MinkaDialog
import com.trinitybytes.minka.core.designsystem.component.MinkaLoadErrorScreen
import com.trinitybytes.minka.core.designsystem.component.MinkaLoadingIndicator
import com.trinitybytes.minka.core.designsystem.component.MinkaOfflineScreen
import com.trinitybytes.minka.core.designsystem.component.MinkaSnackbarHost
import com.trinitybytes.minka.core.designsystem.component.MinkaSticker
import com.trinitybytes.minka.core.designsystem.component.MinkaTextField
import com.trinitybytes.minka.core.designsystem.component.MinkaTopAppBar
import com.trinitybytes.minka.core.designsystem.component.MinkaTopAppBarSize
import com.trinitybytes.minka.core.designsystem.component.ObserveAsEvents
import com.trinitybytes.minka.core.designsystem.component.formColumnWidth
import com.trinitybytes.minka.core.designsystem.component.isExpandedWindow
import com.trinitybytes.minka.core.designsystem.theme.MinkaShapes
import com.trinitybytes.minka.core.designsystem.theme.MinkaSpacing
import com.trinitybytes.minka.core.designsystem.theme.MinkaTheme
import com.trinitybytes.minka.features.exchanges.domain.isOfferable
import com.trinitybytes.minka.features.exchanges.presentation.ProposalSentRoute
import com.trinitybytes.minka.features.exchanges.presentation.ProposeRoute
import com.trinitybytes.minka.features.exchanges.presentation.components.FormPanel
import com.trinitybytes.minka.features.items.domain.Listing
import com.trinitybytes.minka.features.items.domain.ListingStatus
import com.trinitybytes.minka.features.items.presentation.component.ListingPhoto
import com.trinitybytes.minka.features.items.presentation.component.labelRes
import com.trinitybytes.minka.features.items.presentation.detail.DetailChip
import kotlinx.coroutines.launch

/** What the propose form can ask for; the stateless content receives it instead of a ViewModel. */
data class ProposeActions(
    val onBack: () -> Unit = {},
    val onToggle: (String) -> Unit = {},
    val onMessage: (String) -> Unit = {},
    val onSend: () -> Unit = {},
    val onKeepEditing: () -> Unit = {},
    val onDiscard: () -> Unit = {},
    val onPublish: () -> Unit = {},
    val onRetry: () -> Unit = {},
)

/** Proponer (Figma 6.01, 6.02, 6.20, 6.21), opened from 4.01 "Proponer intercambio". */
@Composable
fun ProposeScreen(
    route: ProposeRoute,
    onBack: () -> Unit,
    onPublish: () -> Unit,
    onSent: (ProposalSentRoute) -> Unit,
    onAlreadyProposed: (String) -> Unit,
    viewModel: ProposeViewModel = hiltViewModel<ProposeViewModel, ProposeViewModel.Factory>(
        creationCallback = { it.create(route) },
    ),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val failed = stringResource(R.string.propose_send_failed)
    val leave by rememberUpdatedState(onBack)
    ObserveAsEvents(viewModel.events) { event ->
        when (event) {
            is ProposeEvent.Sent -> onSent(event.route)
            is ProposeEvent.AlreadyProposed -> onAlreadyProposed(event.exchangeId)
            ProposeEvent.SendFailed -> scope.launch { snackbar.showSnackbar(failed) }
            ProposeEvent.Leave -> leave()
        }
    }
    BackHandler(enabled = state.hasChanges, onBack = viewModel::back)
    ProposeContent(
        state = state,
        snackbar = snackbar,
        expanded = isExpandedWindow(),
        actions = ProposeActions(
            onBack = viewModel::back,
            onToggle = viewModel::toggle,
            onMessage = viewModel::setMessage,
            onSend = viewModel::send,
            onKeepEditing = viewModel::keepEditing,
            onDiscard = viewModel::discard,
            onPublish = onPublish,
            onRetry = viewModel::retry,
        ),
    )
}

@Composable
fun ProposeContent(
    state: ProposeUiState,
    snackbar: SnackbarHostState,
    actions: ProposeActions,
    expanded: Boolean = false,
) {
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        val listing = state.listing
        FormPanel(expanded) {
            when {
                state.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { MinkaLoadingIndicator() }
                state.failed -> if (state.offline) {
                    MinkaOfflineScreen(onBack = actions.onBack, onRetry = actions.onRetry)
                } else {
                    MinkaLoadErrorScreen(onBack = actions.onBack, onRetry = actions.onRetry)
                }
                state.hasNoListings -> NoListings(actions.onBack, actions.onPublish)
                listing != null -> ProposeForm(state, listing, actions)
            }
        }
        MinkaSnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
        if (state.confirmingDiscard) {
            MinkaDialog(
                title = stringResource(R.string.propose_discard_title),
                text = stringResource(R.string.propose_discard_body),
                confirmText = stringResource(R.string.propose_discard_confirm),
                onConfirm = actions.onDiscard,
                onDismiss = actions.onKeepEditing,
                dismissText = stringResource(R.string.propose_discard_keep),
            )
        }
    }
}

@Composable
private fun ProposeForm(state: ProposeUiState, listing: Listing, actions: ProposeActions) {
    Column(Modifier.fillMaxSize()) {
        MinkaTopAppBar(
            title = stringResource(R.string.propose_title),
            size = MinkaTopAppBarSize.Large,
            onBack = actions.onBack,
        )
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(MinkaSpacing.s16),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(Modifier.formColumnWidth(), verticalArrangement = Arrangement.spacedBy(MinkaSpacing.s16)) {
                ForCard(listing)
                Wants(listing)
                MineHeader(state)
                state.mine.forEach { mine ->
                    MineRow(mine, checked = mine.id in state.selected, onToggle = { actions.onToggle(mine.id) })
                }
                MinkaTextField(
                    value = state.message,
                    onValueChange = actions.onMessage,
                    label = stringResource(R.string.propose_message_label),
                    placeholder = stringResource(R.string.propose_message_placeholder),
                    singleLine = false,
                    modifier = Modifier.fillMaxWidth(),
                )
                MinkaButton(
                    text = stringResource(R.string.propose_send),
                    onClick = actions.onSend,
                    modifier = Modifier.fillMaxWidth(),
                    size = MinkaButtonSize.Large,
                    loading = state.sending,
                )
            }
        }
    }
}

/** "Para:": the listing asked for and its owner. */
@Composable
private fun ForCard(listing: Listing) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier.padding(MinkaSpacing.s12),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MinkaSpacing.s12),
        ) {
            ListingPhoto(listing.cover, Modifier.size(56.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.propose_for, listing.title), style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(R.string.propose_owner_line, listing.owner.name, listing.district),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Finding 28: the owner's wants under the "Para:" card. */
@Composable
private fun Wants(listing: Listing) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(MinkaSpacing.s8),
        verticalArrangement = Arrangement.spacedBy(MinkaSpacing.s8),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(R.string.propose_wants),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        listing.wants.forEach { DetailChip(stringResource(it.labelRes)) }
    }
}

@Composable
private fun MineHeader(state: ProposeUiState) {
    Column(verticalArrangement = Arrangement.spacedBy(MinkaSpacing.s4)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.propose_mine),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleSmall,
            )
            Text(
                stringResource(R.string.propose_count, state.selected.size, MAX_OFFERED),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (state.showPickError) {
            Text(
                stringResource(R.string.propose_pick_one),
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

/** One of the viewer's listings; reserved and paused ones show disabled with their status (finding 28). */
@Composable
private fun MineRow(listing: Listing, checked: Boolean, onToggle: () -> Unit) {
    val enabled = listing.isOfferable
    val scheme = MaterialTheme.colorScheme
    val meta = if (enabled) stringResource(listing.condition.labelRes) else stringResource(listing.status.labelRes)
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .toggleable(value = checked, enabled = enabled, role = Role.Checkbox, onValueChange = { onToggle() }),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MinkaSpacing.s12),
    ) {
        ListingPhoto(listing.cover, Modifier.size(56.dp))
        Column(Modifier.weight(1f)) {
            Text(
                listing.title,
                style = MaterialTheme.typography.titleMedium,
                color = if (enabled) scheme.onSurface else scheme.onSurfaceVariant,
            )
            Text(
                stringResource(R.string.propose_row_meta, stringResource(listing.category.labelRes), meta),
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
        }
        Checkbox(checked = checked, onCheckedChange = null, enabled = enabled)
    }
}

private val ListingStatus.labelRes: Int get() = when (this) {
    ListingStatus.RESERVED -> R.string.listing_status_reserved
    ListingStatus.PAUSED -> R.string.listing_status_paused
    ListingStatus.TRADED -> R.string.listing_status_traded
    ListingStatus.ACTIVE -> R.string.my_listings_badge_active
}

/** 6.02: nothing to offer yet; one action, "Publicar un objeto" (scope finding 1). */
@Composable
private fun NoListings(onBack: () -> Unit, onPublish: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        MinkaTopAppBar(title = "", onBack = onBack)
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(MinkaSpacing.s16),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(MinkaSpacing.s16),
        ) {
            Box(
                Modifier
                    .formColumnWidth()
                    .heightIn(min = 160.dp)
                    .background(MaterialTheme.colorScheme.tertiaryContainer, MinkaShapes.bento),
            ) {
                Box(
                    Modifier
                        .padding(MinkaSpacing.s16)
                        .size(56.dp)
                        .background(MinkaTheme.colors.amber, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, tint = MinkaTheme.colors.onAmber)
                }
                MinkaSticker(
                    text = stringResource(R.string.propose_empty_sticker),
                    modifier = Modifier.align(Alignment.BottomStart).padding(MinkaSpacing.s16),
                    rotation = -4f,
                )
            }
            Text(stringResource(R.string.propose_empty_title), style = MaterialTheme.typography.headlineSmall)
            Text(
                stringResource(R.string.propose_empty_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            MinkaButton(
                text = stringResource(R.string.propose_empty_action),
                onClick = onPublish,
                modifier = Modifier.formColumnWidth(),
                size = MinkaButtonSize.Large,
                style = MinkaButtonStyle.Filled,
            )
        }
    }
}
