package com.trinitybytes.minka.features.items.presentation.detail

import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.navigation3.ListDetailSceneStrategy
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.trinitybytes.minka.core.designsystem.motion.NavMotion
import com.trinitybytes.minka.features.exchanges.presentation.ExchangeThreadRoute
import com.trinitybytes.minka.features.exchanges.presentation.ProposeRoute
import com.trinitybytes.minka.features.profile.presentation.OwnerProfileRoute
import com.trinitybytes.minka.navigation.ExchangesRequest
import com.trinitybytes.minka.navigation.ShellNavigator
import kotlinx.serialization.Serializable

/**
 * Listing detail (Figma 4.01–4.09) of [listingId]; the detail pane of Búsqueda's list-detail scene. [coverPhoto] is
 * the cover the card already showed: the detail draws it at once, as the target of the shared photo, while the rest
 * loads. Null when the caller has no card (the detail then shows a plain skeleton).
 */
@Serializable
data class ListingDetailRoute(val listingId: String, val coverPhoto: String? = null) : NavKey

/** Detail destinations contributed to the signed-in shell (Figma flow 04). */
@OptIn(ExperimentalMaterial3AdaptiveApi::class)
fun EntryProviderScope<NavKey>.detailEntries(navigator: ShellNavigator) {
    entry<ListingDetailRoute>(metadata = ListDetailSceneStrategy.detailPane() + NavMotion.crossFadingDetailPane()) { key ->
        ListingDetailScreen(
            route = key,
            onBack = navigator::back,
            onOpenOwner = { ownerId -> navigator.open(OwnerProfileRoute(ownerId)) },
            onFindSimilar = navigator::openSearch,
            onPropose = { navigator.open(ProposeRoute(key.listingId)) },
            onViewProposal = { id -> navigator.open(ExchangeThreadRoute(id)) },
            onViewProposals = { listing ->
                navigator.showExchanges(ExchangesRequest.FilterByListing(listing.id, listing.title))
            },
        )
    }
}
