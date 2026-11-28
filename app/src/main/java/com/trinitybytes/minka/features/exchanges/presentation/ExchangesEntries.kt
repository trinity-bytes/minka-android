package com.trinitybytes.minka.features.exchanges.presentation

import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.navigation3.ListDetailSceneStrategy
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.trinitybytes.minka.features.exchanges.presentation.list.ExchangesScreen
import com.trinitybytes.minka.features.exchanges.presentation.propose.ProposalSentScreen
import com.trinitybytes.minka.features.exchanges.presentation.propose.ProposeScreen
import com.trinitybytes.minka.features.exchanges.presentation.thread.ClosingPlaceholder
import com.trinitybytes.minka.features.exchanges.presentation.thread.ExchangeThreadScreen
import com.trinitybytes.minka.features.exchanges.presentation.thread.ThreadActions
import com.trinitybytes.minka.features.items.presentation.detail.ListingDetailRoute
import com.trinitybytes.minka.features.profile.presentation.OwnerProfileRoute
import com.trinitybytes.minka.navigation.ExchangesRequest
import com.trinitybytes.minka.navigation.ExchangesTab
import com.trinitybytes.minka.navigation.ShellNavigator
import kotlinx.serialization.Serializable

/** One exchange thread (finding 15): the detail pane of the Intercambios list-detail scene (T5 wires ≥840dp). */
@Serializable
data class ExchangeThreadRoute(val exchangeId: String) : NavKey

/** 6.12 "Mostrar mi código" (T4). */
@Serializable
data class ClosingCodeRoute(val exchangeId: String) : NavKey

/** 6.13 "Escanear el de Lucía" with the Google code scanner (T4, D2). */
@Serializable
data class ScanCodeRoute(val exchangeId: String) : NavKey

/** 6.14 "Escribir el código" (T4). */
@Serializable
data class TypeCodeRoute(val exchangeId: String) : NavKey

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

/**
 * Exchange destinations contributed to the signed-in shell (Figma flow 06). The list is the list pane and the
 * thread the detail pane, like Buscar and the listing detail, so the expanded list-detail of T5 needs no new
 * keys.
 */
@OptIn(ExperimentalMaterial3AdaptiveApi::class)
fun EntryProviderScope<NavKey>.exchangesEntries(navigator: ShellNavigator) {
    entry<ExchangesTab>(metadata = ListDetailSceneStrategy.listPane()) {
        ExchangesScreen(
            onOpenThread = { id -> navigator.open(ExchangeThreadRoute(id)) },
            // TODO(T4): "Calificar" opens 6.17; until then it opens the closed thread.
            onRate = { id -> navigator.open(ExchangeThreadRoute(id)) },
            onExplore = navigator::openSearch,
        )
    }
    entry<ExchangeThreadRoute>(metadata = ListDetailSceneStrategy.detailPane()) { key ->
        ExchangeThreadScreen(
            route = key,
            actions = ThreadActions(
                onBack = navigator::back,
                onOpenListing = { id -> navigator.open(ListingDetailRoute(id)) },
                onReject = { exchange ->
                    navigator.showExchanges(ExchangesRequest.Reject(exchange.id, exchange.counterpart.name))
                },
                onOpenProfile = { personId -> navigator.open(OwnerProfileRoute(personId)) },
                onFindSimilar = navigator::openSearch,
                onShowCode = { id -> navigator.open(ClosingCodeRoute(id)) },
                onScanCode = { id -> navigator.open(ScanCodeRoute(id)) },
                onTypeCode = { id -> navigator.open(TypeCodeRoute(id)) },
            ),
        )
    }
    // TODO(T4): 6.12, 6.13 and 6.14 replace these placeholders, which only lead back to the thread.
    entry<ClosingCodeRoute> { ClosingPlaceholder(onBack = navigator::back) }
    entry<ScanCodeRoute> { ClosingPlaceholder(onBack = navigator::back) }
    entry<TypeCodeRoute> { ClosingPlaceholder(onBack = navigator::back) }
    entry<ProposeRoute> { key ->
        ProposeScreen(
            route = key,
            onBack = navigator::back,
            onPublish = { navigator.publish() },
            onSent = { sent -> navigator.replace(sent) },
            onAlreadyProposed = { id -> navigator.replace(ExchangeThreadRoute(id)) },
        )
    }
    entry<ProposalSentRoute> { key ->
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
