package com.trinitybytes.minka.features.items.presentation.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.trinitybytes.minka.core.domain.Loaded
import com.trinitybytes.minka.core.domain.Outcome
import com.trinitybytes.minka.features.auth.application.ObserveSession
import com.trinitybytes.minka.features.exchanges.application.GetExchanges
import com.trinitybytes.minka.features.exchanges.application.GetMyPendingProposal
import com.trinitybytes.minka.features.exchanges.domain.Exchange
import com.trinitybytes.minka.features.exchanges.domain.ExchangeRole
import com.trinitybytes.minka.features.exchanges.domain.ExchangeStatus
import com.trinitybytes.minka.features.items.application.DeleteListing
import com.trinitybytes.minka.features.items.application.GetListingDetail
import com.trinitybytes.minka.features.items.application.HideListing
import com.trinitybytes.minka.features.items.application.PauseListing
import com.trinitybytes.minka.features.items.application.ResumeListing
import com.trinitybytes.minka.features.items.application.UndoHideListing
import com.trinitybytes.minka.features.items.domain.ItemsError
import com.trinitybytes.minka.features.items.domain.Listing
import com.trinitybytes.minka.features.items.domain.ListingStatus
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What the detail screen is showing: the skeleton of 4.06, the listing, or the 4.05 and error pages. */
sealed interface DetailPhase {
    data object Loading : DetailPhase

    data object Loaded : DetailPhase

    /** Figma 4.05: the listing does not exist any more or is not visible to the viewer. */
    data object Unavailable : DetailPhase

    data class Failed(val offline: Boolean) : DetailPhase
}

data class DetailUiState(
    val phase: DetailPhase = DetailPhase.Loading,
    val listing: Listing? = null,
    /** True when the signed-in user published [listing]: 4.03 and 4.09 instead of 4.01. */
    val isOwner: Boolean = false,
    /** The listing came from the Room cache because the network was unavailable. */
    val offline: Boolean = false,
    /** Figma 4.08 is on screen. */
    val confirmingDelete: Boolean = false,
    /** An owner or hide action is running; the toolbar ignores taps meanwhile. */
    val acting: Boolean = false,
    /** 4.10: the viewer's pending proposal on this listing; the button reads "Ver tu propuesta" (finding 25). */
    val myProposalId: String? = null,
    /** 4.03: proposals the owner has not answered for this listing, newest first (finding 26). */
    val receivedProposals: List<Exchange> = emptyList(),
) {
    /** Pause, resume and delete apply to active or paused listings; a reserved or traded one is an exchange's. */
    val showsOwnerToolbar: Boolean get() = isOwner && phase == DetailPhase.Loaded &&
        (listing?.status == ListingStatus.ACTIVE || listing?.status == ListingStatus.PAUSED)

    /** Something sits over the bottom of the content: the owner toolbar or the visitor's action. */
    val hasBottomBar: Boolean get() = phase == DetailPhase.Loaded && (showsOwnerToolbar || visitorAction != null)

    /** What the visitor's bottom action does (4.01, 4.02, 4.10); none for the owner or a paused listing. */
    val visitorAction: VisitorAction? get() {
        val listing = listing ?: return null
        if (isOwner) return null
        return when (listing.status) {
            ListingStatus.ACTIVE -> myProposalId?.let(VisitorAction::ViewProposal) ?: VisitorAction.Propose
            ListingStatus.RESERVED -> VisitorAction.FindSimilar
            ListingStatus.PAUSED, ListingStatus.TRADED -> null
        }
    }
}

/** The single bottom action a visitor gets on a listing. */
sealed interface VisitorAction {
    /** "Proponer intercambio" (scope finding 1: a plain filled button). */
    data object Propose : VisitorAction

    /** "Ver tu propuesta" opens the thread of [exchangeId]. */
    data class ViewProposal(val exchangeId: String) : VisitorAction

    /** 4.02 "Ver objetos similares" (D7: no "Avisarme" without push). */
    data object FindSimilar : VisitorAction
}

/** One-shot results the screen turns into snackbars or navigation. */
sealed interface DetailEvent {
    /** 4.09: "Publicación pausada" with "Deshacer". */
    data object Paused : DetailEvent

    data object Resumed : DetailEvent

    /** 4.07: "Ocultar" went through; the snackbar offers "Deshacer". */
    data object Hidden : DetailEvent

    /** The listing is gone; leave the screen. */
    data object Deleted : DetailEvent

    data object ActionFailed : DetailEvent
}

/** Listing detail (Figma flow 04): loads one listing and runs the owner and visitor actions on it. */
@HiltViewModel(assistedFactory = ListingDetailViewModel.Factory::class)
class ListingDetailViewModel @AssistedInject constructor(
    @Assisted private val route: ListingDetailRoute,
    private val getListingDetail: GetListingDetail,
    private val pauseListing: PauseListing,
    private val resumeListing: ResumeListing,
    private val deleteListing: DeleteListing,
    private val hideListing: HideListing,
    private val undoHideListing: UndoHideListing,
    private val observeSession: ObserveSession,
    private val getMyPendingProposal: GetMyPendingProposal,
    private val getExchanges: GetExchanges,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(route: ListingDetailRoute): ListingDetailViewModel
    }

    private val mutableState = MutableStateFlow(DetailUiState())
    val state: StateFlow<DetailUiState> = mutableState.asStateFlow()

    private val mutableEvents = Channel<DetailEvent>(Channel.BUFFERED)
    val events: Flow<DetailEvent> = mutableEvents.receiveAsFlow()

    init {
        load()
    }

    fun retry() {
        mutableState.update { it.copy(phase = DetailPhase.Loading) }
        load()
    }

    private fun load() {
        viewModelScope.launch {
            when (val result = getListingDetail(route.listingId)) {
                is Outcome.Success -> {
                    val listing = result.value.value
                    val viewerId = observeSession().first()?.user?.id
                    val isOwner = viewerId != null && viewerId == listing.owner.id
                    mutableState.update {
                        it.copy(
                            // 4.05 reads TRADED (scope finding 7): someone else's traded listing is gone.
                            phase = if (listing.status == ListingStatus.TRADED && !isOwner) {
                                DetailPhase.Unavailable
                            } else {
                                DetailPhase.Loaded
                            },
                            listing = listing,
                            isOwner = isOwner,
                            offline = result.value.fromCache,
                        )
                    }
                    refreshExchanges()
                }
                is Outcome.Failure -> mutableState.update {
                    it.copy(phase = failedPhase(result.error))
                }
            }
        }
    }

    /**
     * Reads what exchanges say about this listing: the visitor's pending proposal (4.10) or the owner's
     * unanswered proposals (4.03). Runs again whenever the screen comes back, as after 6.03. A failure keeps
     * what was known: the listing itself is still right.
     */
    fun refreshExchanges() {
        val current = mutableState.value
        val listing = current.listing ?: return
        viewModelScope.launch {
            if (current.isOwner) {
                val exchanges = getExchanges() as? Outcome.Success ?: return@launch
                val received = exchanges.value.value.filter {
                    it.requested.id == listing.id && it.viewerRole == ExchangeRole.OWNER &&
                        it.status == ExchangeStatus.PENDING
                }
                mutableState.update { it.copy(receivedProposals = received.sortedByDescending { e -> e.createdAt }) }
            } else {
                val pending = getMyPendingProposal(listing.id) as? Outcome.Success ?: return@launch
                mutableState.update { it.copy(myProposalId = pending.value?.id) }
            }
        }
    }

    private fun failedPhase(error: ItemsError): DetailPhase = when (error) {
        ItemsError.NotFound -> DetailPhase.Unavailable
        ItemsError.Offline -> DetailPhase.Failed(offline = true)
        else -> DetailPhase.Failed(offline = false)
    }

    /** Pauses the owner's listing directly, without confirmation (audit P4); also closes 4.08. */
    fun pause() = changeStatus(DetailEvent.Paused) { pauseListing(it) }

    /** 4.09 "Reanudar", and the snackbar's "Deshacer" after pausing. */
    fun resume() = changeStatus(DetailEvent.Resumed) { resumeListing(it) }

    private fun changeStatus(
        success: DetailEvent,
        action: suspend (String) -> Outcome<Listing, ItemsError>,
    ) {
        val current = mutableState.value
        if (!current.isOwner || current.acting || current.listing == null) return
        mutableState.update { it.copy(acting = true, confirmingDelete = false) }
        viewModelScope.launch {
            when (val result = action(route.listingId)) {
                is Outcome.Success -> {
                    mutableState.update { it.copy(listing = result.value, acting = false) }
                    mutableEvents.send(success)
                }
                is Outcome.Failure -> fail()
            }
        }
    }

    /** Figma 4.08 opens from the toolbar's "Borrar". */
    fun requestDelete() {
        if (mutableState.value.isOwner) mutableState.update { it.copy(confirmingDelete = true) }
    }

    fun dismissDelete() = mutableState.update { it.copy(confirmingDelete = false) }

    fun confirmDelete() {
        val current = mutableState.value
        if (!current.isOwner || !current.confirmingDelete || current.acting) return
        mutableState.update { it.copy(acting = true, confirmingDelete = false) }
        viewModelScope.launch {
            when (deleteListing(route.listingId)) {
                is Outcome.Success -> mutableEvents.send(DetailEvent.Deleted)
                is Outcome.Failure -> fail()
            }
        }
    }

    /** Figma 4.07 "Ocultar": only someone else's listing can be hidden. */
    fun hide() {
        val current = mutableState.value
        if (current.isOwner || current.acting || current.listing == null) return
        mutableState.update { it.copy(acting = true) }
        viewModelScope.launch {
            when (hideListing(route.listingId)) {
                is Outcome.Success -> {
                    mutableState.update { it.copy(acting = false) }
                    mutableEvents.send(DetailEvent.Hidden)
                }
                is Outcome.Failure -> fail()
            }
        }
    }

    /** The "Deshacer" of the hide snackbar. */
    fun undoHide() {
        viewModelScope.launch {
            if (undoHideListing(route.listingId) is Outcome.Failure) mutableEvents.send(DetailEvent.ActionFailed)
        }
    }

    private suspend fun fail() {
        mutableState.update { it.copy(acting = false) }
        mutableEvents.send(DetailEvent.ActionFailed)
    }
}
