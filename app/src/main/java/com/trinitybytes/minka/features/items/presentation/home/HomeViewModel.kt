package com.trinitybytes.minka.features.items.presentation.home

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.trinitybytes.minka.core.designsystem.component.initialsOf
import com.trinitybytes.minka.core.domain.Outcome
import com.trinitybytes.minka.core.presentation.LoadState
import com.trinitybytes.minka.core.presentation.getEnum
import com.trinitybytes.minka.features.items.application.GetFeed
import com.trinitybytes.minka.features.items.application.GetViewerIdentity
import com.trinitybytes.minka.features.items.domain.Category
import com.trinitybytes.minka.features.items.domain.Feed
import com.trinitybytes.minka.features.items.presentation.toLoadFailure
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HomeUiState(
    val load: LoadState = LoadState.Loading,
    val refreshing: Boolean = false,
    val feed: Feed? = null,
    val selectedCategory: Category? = null,
    val firstName: String = "",
    /** Up to two letters for the avatar ("AQ" for Ana Quispe). */
    val initials: String = "",
    val district: String? = null,
) {
    val loading: Boolean get() = load.isLoading

    /** The shown feed comes from the cache, or the last refresh failed for lack of network. */
    val offline: Boolean get() = load.isOffline

    /** The last refresh failed; the feed already shown, if any, stays. */
    val error: Boolean get() = load.failedWith != null
}

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val getFeed: GetFeed,
    private val savedState: SavedStateHandle,
    private val getViewerIdentity: GetViewerIdentity,
) : ViewModel() {
    private val mutableState = MutableStateFlow(HomeUiState(selectedCategory = savedCategory()))
    val state = mutableState.asStateFlow()

    init {
        refresh()
        viewModelScope.launch {
            val identity = getViewerIdentity()
            mutableState.update {
                it.copy(
                    firstName = identity.firstName,
                    initials = initialsOf(identity.name),
                    district = identity.district,
                )
            }
        }
    }

    private fun savedCategory(): Category? = savedState.getEnum<Category>(CATEGORY_KEY)

    /** The "Todo" chip: no category filter. */
    fun selectAll() {
        savedState[CATEGORY_KEY] = null
        mutableState.update { it.copy(selectedCategory = null) }
    }

    fun selectCategory(category: Category) {
        val selected = category.takeUnless { it == mutableState.value.selectedCategory }
        savedState[CATEGORY_KEY] = selected?.name
        mutableState.update { it.copy(selectedCategory = selected) }
    }

    /** The feed request in flight; a refresh or retry while it runs is ignored. */
    private var feedJob: Job? = null

    fun refresh() {
        if (feedJob?.isActive == true) return
        feedJob = viewModelScope.launch {
            mutableState.update { it.copy(refreshing = it.feed != null, load = it.load.restarted()) }
            when (val result = getFeed()) {
                is Outcome.Success -> mutableState.update {
                    it.copy(
                        load = LoadState.Content(fromCache = result.value.fromCache),
                        refreshing = false,
                        feed = result.value.value,
                    )
                }
                is Outcome.Failure -> mutableState.update {
                    it.copy(load = LoadState.Failed(result.error.toLoadFailure()), refreshing = false)
                }
            }
        }
    }

    private companion object { const val CATEGORY_KEY = "home_category" }
}
