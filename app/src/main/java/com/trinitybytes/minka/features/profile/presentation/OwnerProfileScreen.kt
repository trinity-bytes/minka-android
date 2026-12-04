package com.trinitybytes.minka.features.profile.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PersonOff
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trinitybytes.minka.R
import com.trinitybytes.minka.core.designsystem.component.MinkaButton
import com.trinitybytes.minka.core.designsystem.component.MinkaButtonStyle
import com.trinitybytes.minka.core.designsystem.component.MinkaDialog
import com.trinitybytes.minka.core.designsystem.component.MinkaErrorState
import com.trinitybytes.minka.core.designsystem.component.MinkaLoadingIndicator
import com.trinitybytes.minka.core.designsystem.component.MinkaSnackbarHost
import com.trinitybytes.minka.core.designsystem.component.MinkaTopAppBar
import com.trinitybytes.minka.core.designsystem.component.ObserveAsEvents
import com.trinitybytes.minka.core.designsystem.component.isExpandedWindow
import com.trinitybytes.minka.core.designsystem.theme.MinkaSpacing
import com.trinitybytes.minka.core.designsystem.theme.MinkaTheme
import com.trinitybytes.minka.features.exchanges.presentation.components.firstName
import com.trinitybytes.minka.features.exchanges.presentation.reviews.ReviewCard
import com.trinitybytes.minka.features.exchanges.presentation.reviews.ReviewSummary
import com.trinitybytes.minka.features.exchanges.presentation.reviews.ReviewsEmpty
import com.trinitybytes.minka.features.exchanges.presentation.reviews.ReviewsSummaryCard
import com.trinitybytes.minka.features.items.presentation.component.ListingCard
import kotlinx.coroutines.launch
import java.time.Instant

private val CardMinWidth = 164.dp

/** What 11.02 can ask for besides going back, opening a listing and retrying. */
internal data class OwnerProfileActions(
    val onSelectTab: (OwnerProfileTab) -> Unit = {},
    val onRetryReviews: () -> Unit = {},
    val onBlock: () -> Unit = {},
    val onUnblock: () -> Unit = {},
)

/**
 * The public profile of another user (Figma 11.02, 11.14) with loading, not found, offline and error states:
 * reputation, "Publicaciones" and "Reseñas" (11.04, 11.13) tabs, and "Bloquear" / "Desbloquear" in the overflow
 * (D8). "Raíz Verificada", "Compartir perfil" and "Reportar perfil" stay hidden (post-MVP). [onOpenListing]
 * opens a listing of theirs.
 */
@Composable
fun OwnerProfileScreen(
    ownerId: String,
    onBack: () -> Unit,
    onOpenListing: (String) -> Unit,
    viewModel: OwnerProfileViewModel = hiltViewModel<OwnerProfileViewModel, OwnerProfileViewModel.Factory>(
        key = ownerId,
        creationCallback = { it.create(ownerId) },
    ),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val failed = stringResource(R.string.exchanges_action_failed)
    ObserveAsEvents(viewModel.events) { event ->
        when (event) {
            OwnerProfileEvent.ActionFailed -> scope.launch { snackbar.showSnackbar(failed) }
        }
    }
    OwnerProfileContent(
        state = state,
        onBack = onBack,
        onOpenListing = onOpenListing,
        onRetry = viewModel::refresh,
        actions = OwnerProfileActions(
            onSelectTab = viewModel::selectTab,
            onRetryReviews = viewModel::loadReviews,
            onBlock = viewModel::block,
            onUnblock = viewModel::unblock,
        ),
        snackbar = snackbar,
        expanded = isExpandedWindow(),
    )
}

@Composable
internal fun OwnerProfileContent(
    state: OwnerProfileUiState,
    onBack: () -> Unit,
    onOpenListing: (String) -> Unit,
    onRetry: () -> Unit,
    actions: OwnerProfileActions = OwnerProfileActions(),
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
    now: Instant = Instant.now(),
    expanded: Boolean = false,
) {
    var asking by rememberSaveable { mutableStateOf(false) }
    val name = state.profile?.owner?.name?.let(::firstName).orEmpty()
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            MinkaTopAppBar(title = "", onBack = onBack) {
                if (state.profile != null && state.blocked != null) {
                    ProfileMenu(state.blocked, onBlock = { asking = true }, onUnblock = actions.onUnblock)
                }
            }
            val profile = state.profile
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
                contentAlignment = Alignment.Center,
            ) {
                when {
                    profile != null -> OwnerListings(state, onOpenListing, actions, now, expanded)
                    state.loading -> MinkaLoadingIndicator()
                    state.notFound -> CenteredError(
                        icon = Icons.Rounded.PersonOff,
                        title = stringResource(R.string.owner_profile_not_found_title),
                        body = stringResource(R.string.owner_profile_not_found_body),
                        actionText = stringResource(R.string.owner_profile_back),
                        onAction = onBack,
                    )
                    state.offline -> CenteredError(
                        icon = Icons.Rounded.WifiOff,
                        title = stringResource(R.string.offline_title),
                        body = stringResource(R.string.offline_body),
                        actionText = stringResource(R.string.offline_retry),
                        onAction = onRetry,
                    )
                    else -> CenteredError(
                        icon = Icons.Rounded.ErrorOutline,
                        title = stringResource(R.string.load_error_title),
                        body = stringResource(R.string.load_error_body),
                        actionText = stringResource(R.string.offline_retry),
                        onAction = onRetry,
                    )
                }
            }
        }
        MinkaSnackbarHost(
            snackbar,
            Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.safeDrawing),
        )
    }
    if (asking) {
        MinkaDialog(
            title = stringResource(R.string.block_dialog_title, name),
            text = stringResource(R.string.block_dialog_body),
            confirmText = stringResource(R.string.block_dialog_confirm),
            onConfirm = {
                asking = false
                actions.onBlock()
            },
            onDismiss = { asking = false },
            dismissText = stringResource(R.string.block_dialog_dismiss),
            confirmStyle = MinkaButtonStyle.Destructive,
        )
    }
}

/** 11.14: the overflow holds "Bloquear", or "Desbloquear" once blocked (D8). */
@Composable
private fun ProfileMenu(blocked: Boolean, onBlock: () -> Unit, onUnblock: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(Icons.Rounded.MoreVert, contentDescription = stringResource(R.string.owner_profile_more))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = {
                    Text(stringResource(if (blocked) R.string.owner_profile_unblock else R.string.owner_profile_block))
                },
                leadingIcon = {
                    Icon(if (blocked) Icons.Rounded.LockOpen else Icons.Rounded.Block, contentDescription = null)
                },
                onClick = {
                    expanded = false
                    if (blocked) onUnblock() else onBlock()
                },
            )
        }
    }
}

/** "Publicaciones" and "Reseñas": two lists of their own, so primary tabs (E4). */
@Composable
private fun ProfileTabs(tab: OwnerProfileTab, onSelect: (OwnerProfileTab) -> Unit) {
    PrimaryTabRow(
        selectedTabIndex = tab.ordinal,
        modifier = Modifier.padding(top = MinkaSpacing.s8),
        containerColor = MaterialTheme.colorScheme.background,
    ) {
        OwnerProfileTab.entries.forEach { option ->
            Tab(
                selected = tab == option,
                onClick = { onSelect(option) },
                text = {
                    Text(
                        stringResource(
                            if (option == OwnerProfileTab.LISTINGS) R.string.owner_profile_listings
                            else R.string.owner_profile_tab_reviews,
                        ),
                    )
                },
            )
        }
    }
}

/**
 * 11.04 inside 11.02: the summary and the revealed reviews, or 11.13 when there are none (D9). On an [expanded]
 * window the summary stays beside the reviews (Figma `528:11617`) instead of above them.
 */
private fun LazyGridScope.reviewsTab(
    state: OwnerProfileUiState,
    ownerName: String,
    now: Instant,
    onRetry: () -> Unit,
    expanded: Boolean,
) {
    val reviews = state.reviews
    item(span = { GridItemSpan(maxLineSpan) }, contentType = "reviews-title") {
        Text(
            stringResource(R.string.reviews_title, firstName(ownerName)),
            modifier = Modifier.padding(top = MinkaSpacing.s8).semantics { heading() },
            style = MaterialTheme.typography.titleLarge,
        )
    }
    when {
        reviews == null && state.reviewsFailed -> item(span = { GridItemSpan(maxLineSpan) }, contentType = "error") {
            Column(verticalArrangement = Arrangement.spacedBy(MinkaSpacing.s8)) {
                Text(stringResource(R.string.owner_profile_reviews_failed), style = MaterialTheme.typography.bodyMedium)
                MinkaButton(stringResource(R.string.offline_retry), onClick = onRetry, style = MinkaButtonStyle.Outlined)
            }
        }
        reviews == null -> item(span = { GridItemSpan(maxLineSpan) }, contentType = "loading") {
            Box(Modifier.fillMaxWidth().padding(MinkaSpacing.s24), contentAlignment = Alignment.Center) {
                MinkaLoadingIndicator()
            }
        }
        reviews.reviews.isEmpty() -> item(span = { GridItemSpan(maxLineSpan) }, contentType = "empty") {
            ReviewsEmpty(firstName(ownerName))
        }
        expanded -> item(span = { GridItemSpan(maxLineSpan) }, contentType = "reviews-panes") {
            // Reviews are few (revealed ones only), so one row holds both panes without a nested lazy list.
            Row(horizontalArrangement = Arrangement.spacedBy(MinkaSpacing.s24), verticalAlignment = Alignment.Top) {
                ReviewsSummaryCard(ReviewSummary.of(reviews), Modifier.width(ReviewsSummaryWidth))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(MinkaSpacing.s12)) {
                    reviews.reviews.forEach { review -> ReviewCard(review, now) }
                }
            }
        }
        else -> {
            item(span = { GridItemSpan(maxLineSpan) }, contentType = "summary") {
                ReviewsSummaryCard(ReviewSummary.of(reviews))
            }
            reviews.reviews.forEachIndexed { index, review ->
                item(key = "review-$index", span = { GridItemSpan(maxLineSpan) }, contentType = "review") {
                    ReviewCard(review, now)
                }
            }
        }
    }
}

/** Width of 11.04's summary pane beside the reviews (Figma expanded 11.04). */
private val ReviewsSummaryWidth = 320.dp

@Composable
private fun OwnerListings(
    state: OwnerProfileUiState,
    onOpenListing: (String) -> Unit,
    actions: OwnerProfileActions,
    now: Instant,
    expanded: Boolean,
) {
    val profile = checkNotNull(state.profile)
    LazyVerticalGrid(
        columns = GridCells.Adaptive(CardMinWidth),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = MinkaSpacing.s16, vertical = MinkaSpacing.s8),
        verticalArrangement = Arrangement.spacedBy(MinkaSpacing.s12),
        horizontalArrangement = Arrangement.spacedBy(MinkaSpacing.s12),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }, contentType = "stage") {
            ProfileStage(
                name = profile.owner.name,
                initials = state.initials,
                district = profile.owner.district,
                memberSince = profile.owner.memberSince,
                container = MinkaTheme.colors.skyContainer,
                reputation = profile.owner.reputation,
            )
        }
        item(span = { GridItemSpan(maxLineSpan) }, contentType = "tabs") {
            ProfileTabs(state.tab, actions.onSelectTab)
        }
        if (state.tab == OwnerProfileTab.REVIEWS) {
            reviewsTab(state, profile.owner.name, now, actions.onRetryReviews, expanded)
        } else if (profile.activeListings.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }, contentType = "empty") {
                Text(
                    text = stringResource(R.string.owner_profile_empty, profile.owner.name),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            items(profile.activeListings, key = { it.id }, contentType = { "listing" }) { listing ->
                ListingCard(listing, onClick = { onOpenListing(listing.id) })
            }
        }
    }
}

@Composable
private fun CenteredError(
    icon: ImageVector,
    title: String,
    body: String,
    actionText: String,
    onAction: () -> Unit,
) {
    Box(Modifier.fillMaxSize().padding(MinkaSpacing.s16), contentAlignment = Alignment.Center) {
        MinkaErrorState(icon = icon, title = title, body = body, actionText = actionText, onAction = onAction)
    }
}
