package com.trinitybytes.minka.features.exchanges.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.trinitybytes.minka.core.domain.Outcome
import com.trinitybytes.minka.features.exchanges.application.ObserveNeedsActionCount
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/**
 * The M3 badge on the Intercambios destination (D7, no push in the MVP): how many exchanges need the viewer,
 * polled while the shell is visible. A failed poll keeps the last count.
 */
@HiltViewModel
class ExchangesBadgeViewModel @Inject constructor(observeNeedsActionCount: ObserveNeedsActionCount) : ViewModel() {
    val count: StateFlow<Int> = observeNeedsActionCount()
        .filterIsInstance<Outcome.Success<Int>>()
        .map { it.value }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), 0)

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
