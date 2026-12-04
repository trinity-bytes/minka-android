package com.trinitybytes.minka.features.exchanges.presentation

import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.navigation3.ListDetailSceneStrategy
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.trinitybytes.minka.core.designsystem.motion.NavMotion
import com.trinitybytes.minka.features.exchanges.presentation.closing.ClosingMode
import com.trinitybytes.minka.features.exchanges.presentation.closing.ClosingRoute
import com.trinitybytes.minka.features.exchanges.presentation.closing.ClosingScreen
import com.trinitybytes.minka.features.exchanges.presentation.list.ExchangesDetailPlaceholder
import com.trinitybytes.minka.features.exchanges.presentation.list.ExchangesScreen
import com.trinitybytes.minka.features.exchanges.presentation.propose.ProposalSentScreen
import com.trinitybytes.minka.features.exchanges.presentation.propose.ProposeScreen
import com.trinitybytes.minka.features.exchanges.presentation.rating.RateRoute
import com.trinitybytes.minka.features.exchanges.presentation.rating.RateScreen
import com.trinitybytes.minka.features.exchanges.presentation.thread.ExchangeThreadScreen
import com.trinitybytes.minka.features.exchanges.presentation.thread.ThreadActions
import com.trinitybytes.minka.features.items.presentation.detail.ListingDetailRoute
import com.trinitybytes.minka.features.profile.presentation.OwnerProfileRoute
import com.trinitybytes.minka.navigation.ExchangesRequest
import com.trinitybytes.minka.navigation.ExchangesTab
import com.trinitybytes.minka.navigation.LocalDetailInPane
import com.trinitybytes.minka.navigation.ShellNavigator
import kotlinx.serialization.Serializable

/** One exchange thread (finding 15): the detail pane of the Intercambios list-detail scene (T5 wires ≥840dp). */
@Serializable
data class ExchangeThreadRoute(val exchangeId: String) : NavKey

/** 6.01: choose what to offer for [listingId]. */
@Serializable
data class ProposeRoute(val listingId: String) : NavKey

/** One side of a trade as 6.03 shows it, so the confirmation needs no request of its own. */
@Serializable
data class TradeSide(val titles: List<String>, val cover: String)

/** 6.03: the proposal was sent; it replaces 6.01 on the back stack (implementation note). */
@Serializable
data class ProposalSentRoute(
    val exchangeId: String,
    val ownerName: String,
    val give: TradeSide,
    val get: TradeSide,
) : NavKey

/** Metadata of the Intercambios list pane, with the placeholder its detail pane shows before a thread opens. */
@OptIn(ExperimentalMaterial3AdaptiveApi::class)
fun exchangesListPane(): Map<String, Any> =
    ListDetailSceneStrategy.listPane(detailPlaceholder = { ExchangesDetailPlaceholder() }) + NavMotion.stillListPane()

/**
 * Exchange destinations contributed to the signed-in shell (Figma flow 06). The list is the list pane and the
 * thread the detail pane, like Buscar and the listing detail, so the expanded list-detail of T5 needs no new
 * keys.
 */
@OptIn(ExperimentalMaterial3AdaptiveApi::class)
fun EntryProviderScope<NavKey>.exchangesEntries(navigator: ShellNavigator) {
    entry<ExchangesTab>(metadata = exchangesListPane()) {
        ExchangesScreen(
            onOpenThread = { id -> navigator.open(ExchangeThreadRoute(id)) },
            onRate = { id -> navigator.open(RateRoute(id)) },
            onExplore = navigator::openSearch,
        )
    }
    entry<ExchangeThreadRoute>(metadata = ListDetailSceneStrategy.detailPane() + NavMotion.crossFadingDetailPane()) { key ->
        ExchangeThreadScreen(
            route = key,
            actions = ThreadActions(
                // Beside the list (expanded) the thread is a pane: no back arrow, system back still pops it.
                onBack = navigator::back.takeUnless { LocalDetailInPane.current },
                onOpenListing = { id -> navigator.open(ListingDetailRoute(id)) },
                onReject = { exchange ->
                    navigator.showExchanges(ExchangesRequest.Reject(exchange.id, exchange.counterpart.name))
                },
                onOpenProfile = { personId -> navigator.open(OwnerProfileRoute(personId)) },
                onFindSimilar = navigator::openSearch,
                onShowCode = { id -> navigator.open(ClosingRoute(id, ClosingMode.SHOW)) },
                onScanCode = { id -> navigator.open(ClosingRoute(id, ClosingMode.SCAN)) },
                onTypeCode = { id -> navigator.open(ClosingRoute(id, ClosingMode.TYPE)) },
                onCloseStatus = { id -> navigator.open(ClosingRoute(id, ClosingMode.STATUS)) },
                onRate = { id -> navigator.open(RateRoute(id)) },
            ),
        )
    }
    entry<ClosingRoute>(metadata = NavMotion.modal()) { key ->
        ClosingScreen(
            route = key,
            onBack = navigator::back,
            onRate = { id -> navigator.replace(RateRoute(id)) },
            onOpenExchanges = { navigator.showExchanges() },
        )
    }
    entry<RateRoute>(metadata = NavMotion.modal()) { key ->
        RateScreen(
            route = key,
            onBack = navigator::back,
            // 6.47: the closed thread over the list, where "Calificación enviada" shows.
            onSent = {
                navigator.showExchanges(ExchangesRequest.Rated(key.exchangeId), above = ExchangeThreadRoute(key.exchangeId))
            },
        )
    }
    entry<ProposeRoute>(metadata = NavMotion.modal()) { key ->
        ProposeScreen(
            route = key,
            onBack = navigator::back,
            onPublish = { navigator.publish() },
            onSent = { sent -> navigator.replace(sent) },
            onAlreadyProposed = { id -> navigator.replace(ExchangeThreadRoute(id)) },
        )
    }
    entry<ProposalSentRoute>(metadata = NavMotion.completion()) { key ->
        ProposalSentScreen(
            route = key,
            onOpenExchange = {
                navigator.back()
                navigator.showExchanges(above = ExchangeThreadRoute(key.exchangeId))
            },
            onKeepExploring = navigator::back,
        )
    }
}
