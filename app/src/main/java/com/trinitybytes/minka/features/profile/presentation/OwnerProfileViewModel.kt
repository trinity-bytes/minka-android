package com.trinitybytes.minka.features.profile.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.trinitybytes.minka.core.designsystem.component.initialsOf
import com.trinitybytes.minka.core.domain.Outcome
import com.trinitybytes.minka.core.presentation.LoadFailure
import com.trinitybytes.minka.core.presentation.LoadState
import com.trinitybytes.minka.features.exchanges.application.BlockPerson
import com.trinitybytes.minka.features.exchanges.application.GetBlockedPeople
import com.trinitybytes.minka.features.exchanges.application.GetReviews
import com.trinitybytes.minka.features.exchanges.application.UnblockPerson
import com.trinitybytes.minka.features.exchanges.domain.ExchangesOutcome
import com.trinitybytes.minka.features.exchanges.domain.Reviews
import com.trinitybytes.minka.features.items.application.GetOwnerProfile
import com.trinitybytes.minka.features.items.domain.OwnerProfile
import com.trinitybytes.minka.features.items.presentation.toLoadFailure
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class OwnerProfileUiState(
    val load: LoadState = LoadState.Loading,
    val profile: OwnerProfile? = null,
    /** Whether the viewer blocked this person (11.14, D8); null until known, which hides the menu item. */
    val blocked: Boolean? = null,
    /** "Bloquear" or "Desbloquear" is being sent. */
    val acting: Boolean = false,
    val tab: OwnerProfileTab = OwnerProfileTab.LISTINGS,
    /** Their revealed reviews, loaded the first time "Reseñas" opens. */
    val reviews: Reviews? = null,
    val reviewsFailed: Boolean = false,
) {
    /** Up to two letters for the avatar of the owner. */
    val initials: String get() = profile?.owner?.name?.let(::initialsOf).orEmpty()

    val loading: Boolean get() = load.isLoading

    val notFound: Boolean get() = load.failedWith == LoadFailure.NotFound

    val offline: Boolean get() = load.failedWith == LoadFailure.Offline

    val error: Boolean get() = load.failedWith == LoadFailure.Unexpected
}

/** The two tabs of 11.02. */
enum class OwnerProfileTab {
    LISTINGS,
    REVIEWS,
}

sealed interface OwnerProfileEvent {
    data object ActionFailed : OwnerProfileEvent
}

/**
 * The public profile of another user (Figma 11.02, 11.14): name, district, reputation, their active listings,
 * their revealed reviews, and "Bloquear" or "Desbloquear" in the overflow (D8).
 */
@Suppress("LongParameterList")
@HiltViewModel(assistedFactory = OwnerProfileViewModel.Factory::class)
class OwnerProfileViewModel @AssistedInject constructor(
    private val getOwnerProfile: GetOwnerProfile,
    private val getBlockedPeople: GetBlockedPeople,
    private val blockPerson: BlockPerson,
    private val unblockPerson: UnblockPerson,
    private val getReviews: GetReviews,
    @Assisted private val ownerId: String,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(ownerId: String): OwnerProfileViewModel
    }

    private val mutableState = MutableStateFlow(OwnerProfileUiState())
    val state = mutableState.asStateFlow()

    private val mutableEvents = Channel<OwnerProfileEvent>(Channel.BUFFERED)
    val events: Flow<OwnerProfileEvent> = mutableEvents.receiveAsFlow()

    init {
        refresh()
    }

    fun selectTab(tab: OwnerProfileTab) {
        mutableState.update { it.copy(tab = tab) }
        if (tab == OwnerProfileTab.REVIEWS && mutableState.value.reviews == null) loadReviews()
    }

    fun loadReviews() {
        if (reviewsJob?.isActive == true) return
        reviewsJob = viewModelScope.launch {
            mutableState.update { it.copy(reviewsFailed = false) }
            when (val result = getReviews(ownerId)) {
                is Outcome.Success -> mutableState.update { it.copy(reviews = result.value) }
                is Outcome.Failure -> mutableState.update { it.copy(reviewsFailed = true) }
            }
        }
    }

    private var reviewsJob: Job? = null

    /** "Bloquear" (D8): their threads become read-only and they cannot propose. */
    fun block() = setBlocked(true) { blockPerson(ownerId) }

    /** "Desbloquear" (11.14). */
    fun unblock() = setBlocked(false) { unblockPerson(ownerId) }

    private fun setBlocked(blocked: Boolean, call: suspend () -> ExchangesOutcome<Unit>) {
        if (mutableState.value.acting) return
        mutableState.update { it.copy(acting = true) }
        viewModelScope.launch {
            when (call()) {
                is Outcome.Success -> mutableState.update { it.copy(acting = false, blocked = blocked) }
                is Outcome.Failure -> {
                    mutableState.update { it.copy(acting = false) }
                    mutableEvents.send(OwnerProfileEvent.ActionFailed)
                }
            }
        }
    }

    private fun loadBlocked() {
        viewModelScope.launch {
            val blocked = (getBlockedPeople() as? Outcome.Success)?.value ?: return@launch
            mutableState.update { it.copy(blocked = ownerId in blocked) }
        }
    }

    fun refresh() {
        viewModelScope.launch {
            mutableState.update {
                it.copy(load = if (it.profile == null) LoadState.Loading else LoadState.Content())
            }
            when (val result = getOwnerProfile(ownerId)) {
                is Outcome.Success -> {
                    mutableState.update { it.copy(load = LoadState.Content(), profile = result.value) }
                    loadBlocked()
                }
                is Outcome.Failure -> mutableState.update {
                    it.copy(load = LoadState.Failed(result.error.toLoadFailure()))
                }
            }
        }
    }
}
