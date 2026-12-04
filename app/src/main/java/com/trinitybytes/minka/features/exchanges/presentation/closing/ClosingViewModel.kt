package com.trinitybytes.minka.features.exchanges.presentation.closing

import androidx.lifecycle.ViewModel
import androidx.navigation3.runtime.NavKey
import androidx.lifecycle.viewModelScope
import com.trinitybytes.minka.core.domain.Outcome
import com.trinitybytes.minka.features.exchanges.application.ConfirmClose
import com.trinitybytes.minka.features.exchanges.application.GetClosingCode
import com.trinitybytes.minka.features.exchanges.application.ObserveExchangeThread
import com.trinitybytes.minka.features.exchanges.application.RetryClose
import com.trinitybytes.minka.features.exchanges.domain.CloseResult
import com.trinitybytes.minka.features.exchanges.domain.ClosingCode
import com.trinitybytes.minka.features.exchanges.domain.ClosingCodes
import com.trinitybytes.minka.features.exchanges.domain.CodeEntry
import com.trinitybytes.minka.features.exchanges.domain.Exchange
import com.trinitybytes.minka.features.exchanges.domain.ExchangeStatus
import com.trinitybytes.minka.features.exchanges.domain.ExchangesError
import com.trinitybytes.minka.features.exchanges.domain.ExchangesOutcome
import com.trinitybytes.minka.features.exchanges.domain.LocalCloseState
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
import kotlinx.serialization.Serializable

/** How the viewer got to closing from 6.38, or [STATUS] for a close saved on this device (6.15, 6.48). */
enum class ClosingMode {
    /** 6.12 "Mostrar mi código". */
    SHOW,

    /** 6.41 "Escanear el de Lucía" with the Google code scanner (D2). */
    SCAN,

    /** 6.14 "Escribir el código". */
    TYPE,

    /** The thread's "Ver el cierre" when a close waits on this device. */
    STATUS,
}

/** What the closing screen shows; derived from the exchange first, then from what the viewer is doing. */
enum class ClosingStage {
    LOADING,

    /** The thread could not be loaded, or the exchange can no longer be closed (cancelled, blocked). */
    UNAVAILABLE,

    /** 6.12: the code and its QR, brightness raised and screen kept on. */
    SHOW_CODE,

    /** 6.41/6.42: the system scanner, and the sheet when it read another exchange's code. */
    SCAN,

    /** 6.14/6.43: the variable part of the code typed by hand. */
    TYPE,

    /** 6.13: the double confirmation, with "Lucía ya confirmó" when the other person was first. */
    CONFIRM,

    /** 6.44: the viewer confirmed, the other person has not yet. */
    WAITING,

    /** 6.45: both confirmed. */
    COMPLETED,

    /** 6.15: confirmed offline with a verified scan; sent when the connection returns (D3). */
    SAVED_OFFLINE,

    /** 6.48: the saved close was refused or ran out of attempts. */
    SYNC_FAILED,
}

data class ClosingUiState(
    val mode: ClosingMode,
    val loading: Boolean = true,
    val exchange: Exchange? = null,
    val error: ExchangesError? = null,
    /** The viewer's own code (6.12), once loaded. */
    val code: ClosingCode? = null,
    /** The four characters typed after "MNK-TR-" (6.14). */
    val typed: String = "",
    /** "Este código no coincide" (6.43), or an incomplete code. */
    val typedError: Boolean = false,
    /** 6.42: the scanner read a code that is not this exchange's. */
    val scanError: Boolean = false,
    /** Each increase asks the screen to open the system scanner once. */
    val scanRequest: Int = 0,
    /** A code read or typed, waiting for "Confirmar intercambio" (double confirmation). */
    val entry: CodeEntry? = null,
    val confirming: Boolean = false,
    val savedOffline: Boolean = false,
    val retrying: Boolean = false,
) {
    /** The other person confirmed first: confirming needs no code (6.13 "Lucía ya confirmó"). */
    val counterpartConfirmed: Boolean
        get() = exchange?.let { it.viewerRole.other in it.confirmedBy } == true

    private val viewerConfirmed: Boolean get() = exchange?.let { it.viewerRole in it.confirmedBy } == true

    val stage: ClosingStage get() {
        val current = exchange ?: return if (loading) ClosingStage.LOADING else ClosingStage.UNAVAILABLE
        return when {
            current.localClose == LocalCloseState.SYNC_FAILED -> ClosingStage.SYNC_FAILED
            current.localClose == LocalCloseState.PENDING_SYNC -> ClosingStage.SAVED_OFFLINE
            current.status == ExchangeStatus.COMPLETED -> ClosingStage.COMPLETED
            current.isBlocked || !current.canClose -> ClosingStage.UNAVAILABLE
            // Saved a moment ago: bridges the poll that still predates the save, never a newer observation.
            savedOffline && !viewerConfirmed -> ClosingStage.SAVED_OFFLINE
            viewerConfirmed -> ClosingStage.WAITING
            entry != null || counterpartConfirmed -> ClosingStage.CONFIRM
            mode == ClosingMode.SCAN -> ClosingStage.SCAN
            mode == ClosingMode.TYPE -> ClosingStage.TYPE
            else -> ClosingStage.SHOW_CODE
        }
    }
}

/** What the 6.14 field keeps of [text]: closing-alphabet characters, in capitals, at most four (finding 16). */
fun cleanTypedCode(text: String): String =
    text.uppercase().filter { it in ClosingCodes.ALPHABET }.take(ClosingCodes.LENGTH)

private val Exchange.canClose: Boolean
    get() = status == ExchangeStatus.MEETING_FIXED || status == ExchangeStatus.CLOSING

sealed interface ClosingEvent {
    /** "Todavía no": back to the thread without confirming (finding 24). */
    data object Back : ClosingEvent

    /** A typed code, or a scan this phone cannot verify, needs one of the two online (D3). */
    data object NeedsConnection : ClosingEvent

    data object ActionFailed : ClosingEvent
}

/** The closing screens of one exchange (6.12–6.15, 6.41–6.48), entered as [mode] from 6.38 or the thread. */
@Serializable
data class ClosingRoute(val exchangeId: String, val mode: ClosingMode) : NavKey

/**
 * Closing an exchange (6.12–6.15, 6.41–6.48). A code read or typed is never sent until the viewer confirms the
 * trade summary (double confirmation); the thread is polled so 6.12 and 6.44 move on when the other person acts.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel(assistedFactory = ClosingViewModel.Factory::class)
class ClosingViewModel @AssistedInject constructor(
    @Assisted private val route: ClosingRoute,
    private val observeThread: ObserveExchangeThread,
    private val getClosingCode: GetClosingCode,
    private val confirmClose: ConfirmClose,
    private val retryClose: RetryClose,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(route: ClosingRoute): ClosingViewModel
    }

    private val id get() = route.exchangeId
    private val retries = MutableStateFlow(0)
    private val local = MutableStateFlow(
        Local(mode = route.mode, scanRequest = if (route.mode == ClosingMode.SCAN) 1 else 0),
    )

    private val remote = retries
        .flatMapLatest { observeThread(id) }
        .scan(Remote()) { previous, result ->
            when (result) {
                is Outcome.Success -> Remote(loading = false, exchange = result.value.value.exchange)
                is Outcome.Failure -> previous.copy(loading = false, error = result.error)
            }
        }

    val state: StateFlow<ClosingUiState> = combine(local, remote) { local, remote ->
        val recorded = local.recorded
        val fetched = remote.exchange
        ClosingUiState(
            mode = local.mode,
            loading = remote.loading,
            exchange = if (recorded != null && (fetched == null || !recorded.updatedAt.isBefore(fetched.updatedAt))) {
                recorded
            } else {
                fetched
            },
            error = remote.error.takeIf { fetched == null },
            code = local.code,
            typed = local.typed,
            typedError = local.typedError,
            scanError = local.scanError,
            scanRequest = local.scanRequest,
            entry = local.entry,
            confirming = local.confirming,
            savedOffline = local.savedOffline,
            retrying = local.retrying,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), ClosingUiState(route.mode))

    private val mutableEvents = Channel<ClosingEvent>(Channel.BUFFERED)
    val events: Flow<ClosingEvent> = mutableEvents.receiveAsFlow()

    init {
        if (route.mode == ClosingMode.SHOW) loadCode()
    }

    fun reload() {
        retries.update { it + 1 }
        if (local.value.mode == ClosingMode.SHOW && local.value.code == null) loadCode()
    }

    /** "Escanear en su lugar" (6.12) and "Volver a escanear" (6.42): opens the system scanner again. */
    fun scanInstead() = local.update {
        it.copy(mode = ClosingMode.SCAN, scanError = false, entry = null, scanRequest = it.scanRequest + 1)
    }

    /** "Escribir el código" (6.42). */
    fun typeInstead() = local.update { it.copy(mode = ClosingMode.TYPE, scanError = false, entry = null) }

    /** What the scanner read: this exchange's code asks to confirm; anything else is 6.42. */
    fun onScanned(payload: String) {
        val scanned = ClosingCode.parse(payload)
        local.update {
            if (scanned == null || scanned.exchangeId != id) {
                it.copy(scanError = true, entry = null)
            } else {
                it.copy(scanError = false, entry = CodeEntry.Scanned(payload))
            }
        }
    }

    /** Keeps only characters of the closing alphabet, in capitals, at most four (finding 16). */
    fun onTypedChange(text: String) {
        val clean = cleanTypedCode(text)
        local.update { it.copy(typed = clean, typedError = false) }
    }

    /** "Continuar" (6.14): a complete code asks to confirm; anything shorter is an error. */
    fun submitTyped() {
        val code = ClosingCodes.normalize(ClosingCodes.PREFIX + local.value.typed)
        local.update {
            if (code == null) it.copy(typedError = true) else it.copy(typedError = false, entry = CodeEntry.Typed(code))
        }
    }

    /** "Confirmar intercambio" (6.13): the only call that sends the code. */
    fun confirm() {
        val current = local.value
        if (current.confirming) return
        local.update { it.copy(confirming = true) }
        viewModelScope.launch {
            handle(confirmClose(id, current.entry), current.entry)
        }
    }

    /** "Todavía no": nothing is confirmed, the viewer goes back to the thread. */
    fun notYet() {
        local.update { it.copy(entry = null) }
        mutableEvents.trySend(ClosingEvent.Back)
    }

    /** "Reintentar" (6.48). */
    fun retry() {
        if (local.value.retrying) return
        local.update { it.copy(retrying = true) }
        viewModelScope.launch {
            val result = retryClose(id)
            local.update { it.copy(retrying = false) }
            handle(result, entry = null)
        }
    }

    private suspend fun handle(result: ExchangesOutcome<CloseResult>, entry: CodeEntry?) {
        when (result) {
            is Outcome.Success -> local.update {
                when (val value = result.value) {
                    is CloseResult.Recorded -> it.copy(confirming = false, entry = null, recorded = value.exchange)
                    CloseResult.PendingSync -> it.copy(confirming = false, entry = null, savedOffline = true)
                }
            }
            is Outcome.Failure -> {
                local.update { it.copy(confirming = false) }
                when (result.error) {
                    ExchangesError.WrongCode -> local.update {
                        it.copy(
                            entry = null,
                            typedError = entry is CodeEntry.Typed,
                            scanError = entry is CodeEntry.Scanned,
                        )
                    }
                    ExchangesError.Offline -> mutableEvents.send(ClosingEvent.NeedsConnection)
                    else -> mutableEvents.send(ClosingEvent.ActionFailed)
                }
            }
        }
    }

    private fun loadCode() {
        viewModelScope.launch {
            when (val result = getClosingCode(id)) {
                is Outcome.Success -> local.update { it.copy(code = result.value) }
                is Outcome.Failure -> Unit
            }
        }
    }

    private data class Local(
        val mode: ClosingMode,
        val code: ClosingCode? = null,
        val typed: String = "",
        val typedError: Boolean = false,
        val scanError: Boolean = false,
        val scanRequest: Int = 0,
        val entry: CodeEntry? = null,
        val confirming: Boolean = false,
        val savedOffline: Boolean = false,
        val retrying: Boolean = false,
        /** The exchange as the confirmation answered, shown until a newer poll arrives. */
        val recorded: Exchange? = null,
    )

    private data class Remote(
        val loading: Boolean = true,
        val exchange: Exchange? = null,
        val error: ExchangesError? = null,
    )

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
