package com.trinitybytes.minka.features.exchanges.presentation.list

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.trinitybytes.minka.core.domain.Outcome
import com.trinitybytes.minka.features.exchanges.application.ObserveExchanges
import com.trinitybytes.minka.features.exchanges.application.RejectProposal
import com.trinitybytes.minka.features.exchanges.domain.Exchange
import com.trinitybytes.minka.features.exchanges.domain.ExchangesError
import com.trinitybytes.minka.navigation.ExchangesRequest
import com.trinitybytes.minka.navigation.ExchangesRequestEvent
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.scan
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** How long "Rechazaste la propuesta de …" offers "Deshacer" before the rejection is sent (6.26). */
val REJECT_UNDO_WINDOW: Duration = 10.seconds

enum class ExchangesTabKind { ACTIVE, HISTORY }

/** A rejection waiting for its undo window: the row is hidden meanwhile. */
data class PendingReject(val exchangeId: String, val counterpartName: String)

/** What the server last said; [exchanges] stays from the last success when a later poll fails. */
data class RemoteExchanges(
    val loading: Boolean = true,
    val exchanges: List<Exchange>? = null,
    val offline: Boolean = false,
    val error: ExchangesError? = null,
)

data class ExchangesUiState(
    val loading: Boolean = true,
    val exchanges: List<Exchange> = emptyList(),
    /** Showing the cached list because the network failed (6.23). */
    val offline: Boolean = false,
    /** Nothing to show: the first load failed with no cache ([offlineFailure] tells which error screen). */
    val failed: Boolean = false,
    val offlineFailure: Boolean = false,
    val tab: ExchangesTabKind = ExchangesTabKind.ACTIVE,
    val filter: ListingFilter? = null,
    val pendingReject: PendingReject? = null,
) {
    /** The exchanges on screen: a pending rejection is already gone from the list (6.26). */
    private val visible: List<Exchange>
        get() = exchanges.filter { it.id != pendingReject?.exchangeId }

    val sections: List<ExchangeSection> get() = activeSections(visible, filter)

    val history: List<Exchange> get() = visible.filter { it.status.isFinal }
}

sealed interface ExchangesEvent {
    /** The rejection could not be sent; the row is back. */
    data object RejectFailed : ExchangesEvent
}

/**
 * Mis intercambios (Figma 6.04–6.06, 6.22–6.27): the viewer's exchanges polled while the screen is visible,
 * grouped by what to do next, with the listing filter of 6.27 and the undoable rejection of 6.26.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ExchangesViewModel @Inject constructor(
    private val observeExchanges: ObserveExchanges,
    private val rejectProposal: RejectProposal,
    private val savedState: SavedStateHandle,
) : ViewModel() {
    private val retries = MutableStateFlow(0)
    private val local = MutableStateFlow(
        Local(
            tab = savedState.get<String>(KEY_TAB)?.let(ExchangesTabKind::valueOf) ?: ExchangesTabKind.ACTIVE,
            filter = savedState.get<String>(KEY_FILTER_ID)?.let {
                ListingFilter(it, savedState[KEY_FILTER_TITLE] ?: "")
            },
        ),
    )
    private var rejectJob: Job? = null

    private val remote: Flow<RemoteExchanges> = retries
        .flatMapLatest { observeExchanges() }
        .scan(RemoteExchanges()) { previous, result ->
            when (result) {
                is Outcome.Success -> RemoteExchanges(false, result.value.value, result.value.fromCache, null)
                is Outcome.Failure -> previous.copy(
                    loading = false,
                    offline = previous.exchanges != null && result.error == ExchangesError.Offline,
                    error = result.error,
                )
            }
        }

    val state: StateFlow<ExchangesUiState> = combine(local, remote) { local, remote ->
        ExchangesUiState(
            loading = remote.loading && remote.exchanges == null,
            exchanges = remote.exchanges.orEmpty().map { fetched ->
                local.sent[fetched.id]?.takeIf { !it.updatedAt.isBefore(fetched.updatedAt) } ?: fetched
            },
            offline = remote.offline,
            failed = !remote.loading && remote.exchanges == null,
            offlineFailure = remote.exchanges == null && remote.error == ExchangesError.Offline,
            tab = local.tab,
            filter = local.filter,
            pendingReject = local.pendingReject,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), ExchangesUiState())

    private val mutableEvents = Channel<ExchangesEvent>(Channel.BUFFERED)
    val events: Flow<ExchangesEvent> = mutableEvents.receiveAsFlow()

    /** Fetches again now ("Reintentar" in 6.23, the error screens). */
    fun retry() = retries.update { it + 1 }

    fun selectTab(tab: ExchangesTabKind) {
        savedState[KEY_TAB] = tab.name
        local.update { it.copy(tab = tab) }
    }

    /** The chip's close in 6.27. */
    fun clearFilter() = setFilter(null)

    /** Handles a request from another screen once, even if the screen asks again after recreation. */
    fun onRequest(event: ExchangesRequestEvent) {
        if (event.id <= (savedState.get<Int>(KEY_HANDLED) ?: 0)) return
        savedState[KEY_HANDLED] = event.id
        when (val request = event.request) {
            is ExchangesRequest.FilterByListing -> {
                setFilter(ListingFilter(request.listingId, request.listingTitle))
                selectTab(ExchangesTabKind.ACTIVE)
            }
            is ExchangesRequest.Reject -> reject(PendingReject(request.exchangeId, request.counterpartName))
            // The thread on top shows it (6.47); the list has nothing to do.
            is ExchangesRequest.Rated -> Unit
        }
    }

    /** 6.26: hides the row now and sends the rejection when the undo window ends. */
    private fun reject(pending: PendingReject) {
        rejectJob?.cancel()
        local.update { it.copy(pendingReject = pending) }
        rejectJob = viewModelScope.launch {
            delay(REJECT_UNDO_WINDOW)
            when (val result = rejectProposal(pending.exchangeId)) {
                is Outcome.Success -> local.update {
                    it.copy(pendingReject = null, sent = it.sent + (result.value.id to result.value))
                }
                is Outcome.Failure -> {
                    local.update { it.copy(pendingReject = null) }
                    mutableEvents.send(ExchangesEvent.RejectFailed)
                }
            }
        }
    }

    /** "Deshacer": nothing was sent, so the proposal is simply back. */
    fun undoReject() {
        rejectJob?.cancel()
        rejectJob = null
        local.update { it.copy(pendingReject = null) }
    }

    private fun setFilter(filter: ListingFilter?) {
        savedState[KEY_FILTER_ID] = filter?.listingId
        savedState[KEY_FILTER_TITLE] = filter?.title
        local.update { it.copy(filter = filter) }
    }

    private data class Local(
        val tab: ExchangesTabKind = ExchangesTabKind.ACTIVE,
        val filter: ListingFilter? = null,
        val pendingReject: PendingReject? = null,
        /** Exchanges this screen changed, shown as the server answered until the next poll has them. */
        val sent: Map<String, Exchange> = emptyMap(),
    )

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
        const val KEY_TAB = "tab"
        const val KEY_FILTER_ID = "filterListingId"
        const val KEY_FILTER_TITLE = "filterListingTitle"
        const val KEY_HANDLED = "handledRequest"
    }
}
