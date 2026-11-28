package com.trinitybytes.minka.features.exchanges.presentation.thread

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.trinitybytes.minka.core.domain.Outcome
import com.trinitybytes.minka.features.exchanges.application.AcceptProposal
import com.trinitybytes.minka.features.exchanges.application.ObserveExchangeThread
import com.trinitybytes.minka.features.exchanges.domain.Exchange
import com.trinitybytes.minka.features.exchanges.domain.ExchangeRole
import com.trinitybytes.minka.features.exchanges.domain.ExchangeStatus
import com.trinitybytes.minka.features.exchanges.domain.ExchangeThread
import com.trinitybytes.minka.features.exchanges.domain.ExchangesError
import com.trinitybytes.minka.features.exchanges.presentation.ExchangeThreadRoute
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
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

data class ThreadUiState(
    val loading: Boolean = true,
    val thread: ExchangeThread? = null,
    val offline: Boolean = false,
    /** The first load failed: [error] tells the offline, not found or generic error page. */
    val error: ExchangesError? = null,
    /** "Aceptar" is running. */
    val acting: Boolean = false,
) {
    val exchange: Exchange? get() = thread?.exchange

    /** 6.07: the owner answers a pending proposal with "Rechazar" or "Aceptar". */
    val canAnswer: Boolean get() = exchange?.let {
        it.viewerRole == ExchangeRole.OWNER && it.status == ExchangeStatus.PENDING && !it.isBlocked
    } == true
}

sealed interface ThreadEvent {
    data object AcceptFailed : ThreadEvent
}

/**
 * One exchange thread (finding 15). In this task it covers 6.07, the received proposal; the chat, coordination
 * and closing states arrive with T3 and T4. The thread is polled while visible (D10).
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel(assistedFactory = ExchangeThreadViewModel.Factory::class)
class ExchangeThreadViewModel @AssistedInject constructor(
    @Assisted private val route: ExchangeThreadRoute,
    private val observeThread: ObserveExchangeThread,
    private val acceptProposal: AcceptProposal,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(route: ExchangeThreadRoute): ExchangeThreadViewModel
    }

    private val retries = MutableStateFlow(0)
    private val local = MutableStateFlow(Local())

    private val remote = retries
        .flatMapLatest { observeThread(route.exchangeId) }
        .scan(ThreadUiState()) { previous, result ->
            when (result) {
                is Outcome.Success -> ThreadUiState(
                    loading = false,
                    thread = result.value.value,
                    offline = result.value.fromCache,
                )
                is Outcome.Failure -> previous.copy(
                    loading = false,
                    offline = previous.thread != null && result.error == ExchangesError.Offline,
                    error = result.error.takeIf { previous.thread == null },
                )
            }
        }

    val state: StateFlow<ThreadUiState> = combine(remote, local) { remote, local ->
        val accepted = local.accepted?.takeIf { remote.exchange?.status == ExchangeStatus.PENDING }
        remote.copy(
            thread = remote.thread?.let { thread -> accepted?.let { thread.copy(exchange = it) } ?: thread },
            acting = local.acting,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), ThreadUiState())

    private val mutableEvents = Channel<ThreadEvent>(Channel.BUFFERED)
    val events: Flow<ThreadEvent> = mutableEvents.receiveAsFlow()

    fun retry() = retries.update { it + 1 }

    /** 6.07 "Aceptar": the other proposals for the listing are declined and both sides reserved (D4). */
    fun accept() {
        if (local.value.acting || !state.value.canAnswer) return
        local.update { it.copy(acting = true) }
        viewModelScope.launch {
            when (val result = acceptProposal(route.exchangeId)) {
                is Outcome.Success -> local.update { Local(accepted = result.value) }
                is Outcome.Failure -> {
                    local.update { it.copy(acting = false) }
                    mutableEvents.send(ThreadEvent.AcceptFailed)
                }
            }
            retry()
        }
    }

    private data class Local(val acting: Boolean = false, val accepted: Exchange? = null)

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
