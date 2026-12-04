package com.trinitybytes.minka.features.exchanges.presentation.propose

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.trinitybytes.minka.core.domain.Outcome
import com.trinitybytes.minka.features.exchanges.application.ProposeExchange
import com.trinitybytes.minka.features.exchanges.domain.Exchange
import com.trinitybytes.minka.features.exchanges.domain.ExchangesError
import com.trinitybytes.minka.features.exchanges.presentation.ProposalSentRoute
import com.trinitybytes.minka.features.exchanges.presentation.ProposeRoute
import com.trinitybytes.minka.features.exchanges.presentation.TradeSide
import com.trinitybytes.minka.features.items.application.GetListingDetail
import com.trinitybytes.minka.features.items.application.GetMyListings
import com.trinitybytes.minka.features.items.domain.ItemsError
import com.trinitybytes.minka.features.items.domain.Listing
import com.trinitybytes.minka.features.items.domain.ListingStatus
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** "Hasta 10 publicaciones propias" (6.01 caption). */
const val MAX_OFFERED = 10

data class ProposeUiState(
    val loading: Boolean = true,
    /** The listing or the viewer's listings could not load; [offline] tells which error page. */
    val failed: Boolean = false,
    val offline: Boolean = false,
    /** The listing asked for ("Para:" card, the owner's wants). */
    val listing: Listing? = null,
    /** The viewer's published listings: active ones first, then reserved and paused ones, shown disabled. */
    val mine: List<Listing> = emptyList(),
    /** Chosen listing ids, in the order they were chosen. */
    val selected: List<String> = emptyList(),
    val message: String = "",
    /** 6.20: "Enviar propuesta" was tapped with nothing chosen. */
    val showPickError: Boolean = false,
    /** 6.21 is on screen. */
    val confirmingDiscard: Boolean = false,
    val sending: Boolean = false,
) {
    /** 6.02: the viewer has nothing published to offer. */
    val hasNoListings: Boolean get() = !loading && !failed && mine.isEmpty()

    /** Leaving would lose a choice or a message, so 6.21 asks first. */
    val hasChanges: Boolean get() = selected.isNotEmpty() || message.isNotBlank()
}

sealed interface ProposeEvent {
    /** 6.03 replaces 6.01. */
    data class Sent(val route: ProposalSentRoute) : ProposeEvent

    /** A proposal on this listing already waits (finding 25): open its thread instead. */
    data class AlreadyProposed(val exchangeId: String) : ProposeEvent

    /** Snackbar; the form keeps its choices. */
    data object SendFailed : ProposeEvent

    data object Leave : ProposeEvent
}

/** Proponer (Figma 6.01, 6.02, 6.20, 6.21): choose listings for someone else's listing and send the proposal. */
@HiltViewModel(assistedFactory = ProposeViewModel.Factory::class)
class ProposeViewModel @AssistedInject constructor(
    @Assisted private val route: ProposeRoute,
    private val getListingDetail: GetListingDetail,
    private val getMyListings: GetMyListings,
    private val proposeExchange: ProposeExchange,
    private val savedState: SavedStateHandle,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(route: ProposeRoute): ProposeViewModel
    }

    private val mutableState = MutableStateFlow(
        ProposeUiState(
            selected = savedState.get<ArrayList<String>>(KEY_SELECTED).orEmpty(),
            message = savedState.get<String>(KEY_MESSAGE).orEmpty(),
        ),
    )
    val state: StateFlow<ProposeUiState> = mutableState.asStateFlow()

    private val mutableEvents = Channel<ProposeEvent>(Channel.BUFFERED)
    val events: Flow<ProposeEvent> = mutableEvents.receiveAsFlow()

    init {
        load()
    }

    fun retry() {
        mutableState.update { it.copy(loading = true, failed = false) }
        load()
    }

    private fun load() {
        viewModelScope.launch {
            val listing = async { getListingDetail(route.listingId) }
            val lists = OFFERABLE_ORDER.map { status -> async { getMyListings(status) } }
            val detail = listing.await()
            val mine = lists.map { it.await() }
            val failure = (listOf(detail) + mine).filterIsInstance<Outcome.Failure<ItemsError>>().firstOrNull()
            if (failure != null || detail !is Outcome.Success) {
                mutableState.update {
                    it.copy(loading = false, failed = true, offline = failure?.error == ItemsError.Offline)
                }
                return@launch
            }
            val listings = mine.flatMap { (it as Outcome.Success).value.value }
            mutableState.update { current ->
                current.copy(
                    loading = false,
                    listing = detail.value.value,
                    mine = listings,
                    selected = current.selected.filter { id -> listings.any { it.id == id && it.isOfferable } },
                )
            }
        }
    }

    /** Toggles a listing; unavailable ones and an 11th choice are ignored. */
    fun toggle(id: String) {
        val current = mutableState.value
        val listing = current.mine.firstOrNull { it.id == id } ?: return
        if (!listing.isOfferable) return
        val selected = when {
            id in current.selected -> current.selected - id
            current.selected.size >= MAX_OFFERED -> return
            else -> current.selected + id
        }
        savedState[KEY_SELECTED] = ArrayList(selected)
        mutableState.update { it.copy(selected = selected, showPickError = it.showPickError && selected.isEmpty()) }
    }

    fun setMessage(text: String) {
        savedState[KEY_MESSAGE] = text
        mutableState.update { it.copy(message = text) }
    }

    /** "Enviar propuesta" is always enabled and validates on tap (finding 28). */
    fun send() {
        val current = mutableState.value
        val listing = current.listing ?: return
        if (current.sending) return
        if (current.selected.isEmpty()) {
            mutableState.update { it.copy(showPickError = true) }
            return
        }
        mutableState.update { it.copy(sending = true) }
        viewModelScope.launch {
            val result = proposeExchange(listing.id, current.selected, current.message.trim().ifEmpty { null })
            mutableState.update { it.copy(sending = false) }
            when (result) {
                is Outcome.Success -> mutableEvents.send(ProposeEvent.Sent(sentRoute(result.value)))
                is Outcome.Failure -> {
                    val already = result.error as? ExchangesError.AlreadyProposed
                    val event = already?.let { ProposeEvent.AlreadyProposed(it.exchangeId) } ?: ProposeEvent.SendFailed
                    mutableEvents.send(event)
                }
            }
        }
    }

    /** Back or the arrow: with changes 6.21 asks first. */
    fun back() {
        if (mutableState.value.hasChanges) {
            mutableState.update { it.copy(confirmingDiscard = true) }
        } else {
            mutableEvents.trySend(ProposeEvent.Leave)
        }
    }

    fun keepEditing() = mutableState.update { it.copy(confirmingDiscard = false) }

    fun discard() {
        savedState.remove<ArrayList<String>>(KEY_SELECTED)
        savedState.remove<String>(KEY_MESSAGE)
        mutableState.update { it.copy(confirmingDiscard = false, selected = emptyList(), message = "") }
        mutableEvents.trySend(ProposeEvent.Leave)
    }

    private fun sentRoute(exchange: Exchange) = ProposalSentRoute(
        exchangeId = exchange.id,
        ownerName = exchange.owner.name,
        give = TradeSide(exchange.offered.map { it.title }, exchange.offered.first().cover),
        get = TradeSide(listOf(exchange.requested.title), exchange.requested.cover),
    )

    private companion object {
        val OFFERABLE_ORDER = listOf(ListingStatus.ACTIVE, ListingStatus.RESERVED, ListingStatus.PAUSED)
        const val KEY_SELECTED = "selected"
        const val KEY_MESSAGE = "message"
    }
}

/** Only an active listing can be offered; reserved and paused ones show disabled with their status (28). */
val Listing.isOfferable: Boolean get() = status == ListingStatus.ACTIVE
