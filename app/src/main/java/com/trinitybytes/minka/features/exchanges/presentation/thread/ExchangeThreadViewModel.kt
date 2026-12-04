package com.trinitybytes.minka.features.exchanges.presentation.thread

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.trinitybytes.minka.core.domain.Outcome
import com.trinitybytes.minka.features.exchanges.application.AcceptMeeting
import com.trinitybytes.minka.features.exchanges.application.AcceptProposal
import com.trinitybytes.minka.features.exchanges.application.BlockInExchange
import com.trinitybytes.minka.features.exchanges.application.CancelExchange
import com.trinitybytes.minka.features.exchanges.application.ChatDrafts
import com.trinitybytes.minka.features.exchanges.application.GetSafePoints
import com.trinitybytes.minka.features.exchanges.application.ObserveExchangeThread
import com.trinitybytes.minka.features.exchanges.application.ProposeMeeting
import com.trinitybytes.minka.features.exchanges.application.SendExchangeMessage
import com.trinitybytes.minka.features.exchanges.application.UnblockPerson
import com.trinitybytes.minka.features.exchanges.application.WithdrawMeeting
import com.trinitybytes.minka.features.exchanges.application.WithdrawProposal
import com.trinitybytes.minka.features.exchanges.domain.ContactData
import com.trinitybytes.minka.features.exchanges.domain.ContactKind
import com.trinitybytes.minka.features.exchanges.domain.DeliveryState
import com.trinitybytes.minka.features.exchanges.domain.Exchange
import com.trinitybytes.minka.features.exchanges.domain.ExchangeRole
import com.trinitybytes.minka.features.exchanges.domain.ExchangeStatus
import com.trinitybytes.minka.features.exchanges.domain.ExchangeThread
import com.trinitybytes.minka.features.exchanges.domain.ExchangesError
import com.trinitybytes.minka.features.exchanges.domain.ExchangesOutcome
import com.trinitybytes.minka.features.exchanges.domain.MeetingState
import com.trinitybytes.minka.features.exchanges.domain.Message
import com.trinitybytes.minka.features.exchanges.domain.OutgoingMessage
import com.trinitybytes.minka.features.exchanges.domain.SafePoint
import com.trinitybytes.minka.features.exchanges.domain.SystemEvent
import com.trinitybytes.minka.features.exchanges.domain.openingHours
import com.trinitybytes.minka.features.exchanges.presentation.ExchangeThreadRoute
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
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

/** How long "Retiraste tu propuesta" offers "Deshacer" before the withdrawal is sent (6.32). */
val WITHDRAW_UNDO_WINDOW: Duration = 10.seconds

data class ThreadUiState(
    val loading: Boolean = true,
    val thread: ExchangeThread? = null,
    val offline: Boolean = false,
    /** The first load failed: [error] tells the offline, not found or generic error page. */
    val error: ExchangesError? = null,
    /** An action on the exchange is running ("Aceptar", "Cancelar intercambio", "Bloquear"…). */
    val acting: Boolean = false,
    /** The composer's text, kept per exchange. */
    val draft: String = "",
    /** The chat rows, oldest first (7.01). */
    val timeline: List<ChatItem> = emptyList(),
    /** At most two chips over the composer, none while typing (finding 32). */
    val suggestions: List<ChatTemplate> = emptyList(),
    /** What "+" offers (7.02). */
    val templates: List<ChatTemplate> = emptyList(),
    /** The draft looks like a phone or an email: a gentle warning, sending stays enabled (D12). */
    val contactWarning: ContactKind? = null,
    /** "Retirar propuesta" waits for its undo window (6.32): the thread already reads "Retirada". */
    val withdrawing: Boolean = false,
    /** The meeting planner (6.09 → 6.35), null when closed. */
    val planner: MeetingPlanner? = null,
    /** The safe points catalog, once the planner asked for it. */
    val safePoints: List<SafePoint>? = null,
    val now: ZonedDateTime? = null,
) {
    val exchange: Exchange? get() = thread?.exchange

    /** 6.07: the owner answers a pending proposal with "Rechazar" or "Aceptar". */
    val canAnswer: Boolean get() = exchange?.let {
        it.viewerRole == ExchangeRole.OWNER && it.status == ExchangeStatus.PENDING && !it.isBlocked
    } == true

    /** The composer shows from the proposal on (D6) until the exchange ends or someone blocks (D8). */
    val canCompose: Boolean get() = exchange?.isReadOnly == false && !withdrawing

    /** Send is enabled only with text (finding 42). */
    val canSend: Boolean get() = canCompose && draft.isNotBlank()

    /** 6.31: the proposer's overflow offers "Retirar propuesta" while it is pending. */
    val canWithdraw: Boolean get() = exchange?.let {
        it.viewerRole == ExchangeRole.PROPOSER && it.status == ExchangeStatus.PENDING && !it.isBlocked
    } == true && !withdrawing

    /** 6.39: "Cancelar intercambio" once accepted and until it completes (finding 13). */
    val canCancel: Boolean get() = exchange?.status?.isCoordinating == true

    /** 6.10: the counterpart's meeting proposal, which the viewer may accept or change. */
    val meetingToAnswer: Boolean get() = exchange?.let {
        it.status == ExchangeStatus.COORDINATING && !it.isBlocked && it.meeting?.state == MeetingState.PROPOSED &&
            it.meeting.proposedBy != it.viewerRole
    } == true

    /** 6.34: the viewer's own meeting proposal, waiting for the counterpart. */
    val meetingWaiting: Boolean get() = exchange?.let {
        it.status == ExchangeStatus.COORDINATING && !it.isBlocked && it.meeting?.state == MeetingState.PROPOSED &&
            it.meeting.proposedBy == it.viewerRole
    } == true

    /** 6.37: the accepted meeting is pinned and "Cerrar el intercambio" is the primary action. */
    val meetingFixed: Boolean get() = exchange?.let {
        (it.status == ExchangeStatus.MEETING_FIXED || it.status == ExchangeStatus.CLOSING) && !it.isBlocked
    } == true

    /** The safe point the planner works with. */
    val plannerPoint: SafePoint? get() = planner?.pointId?.let { id -> safePoints?.firstOrNull { it.id == id } }

    /** "Proponer …" in 6.35: a day and an available time are chosen. */
    val canProposeMeeting: Boolean get() {
        val plan = planner ?: return false
        val point = plannerPoint ?: return false
        val day = plan.day ?: return false
        val time = plan.time ?: return false
        val current = now ?: return false
        return !plan.sending && isMeetingTimeAvailable(day, time, point.openingHours, current)
    }
}

sealed interface ThreadEvent {
    /** An action on the exchange failed; the thread stays as it was. */
    data object ActionFailed : ThreadEvent
}

/**
 * One exchange thread (finding 15): the received proposal (6.07), the chat (7.01–7.08), coordination (6.08–6.10,
 * 6.34–6.37) and the endings (6.16, 6.29–6.33, 6.40). The thread is polled while visible (D10); the rules live in
 * the use cases, this only keeps what the screen shows meanwhile.
 */
@Suppress("TooManyFunctions", "LongParameterList")
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel(assistedFactory = ExchangeThreadViewModel.Factory::class)
class ExchangeThreadViewModel @AssistedInject constructor(
    @Assisted private val route: ExchangeThreadRoute,
    private val observeThread: ObserveExchangeThread,
    private val acceptProposal: AcceptProposal,
    private val sendMessage: SendExchangeMessage,
    private val withdrawProposal: WithdrawProposal,
    private val cancelExchange: CancelExchange,
    private val getSafePoints: GetSafePoints,
    private val proposeMeeting: ProposeMeeting,
    private val acceptMeeting: AcceptMeeting,
    private val withdrawMeeting: WithdrawMeeting,
    private val blockInExchange: BlockInExchange,
    private val unblockPerson: UnblockPerson,
    private val saved: SavedStateHandle,
    private val drafts: ChatDrafts,
    private val clock: Clock,
    private val zone: ZoneId,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(route: ExchangeThreadRoute): ExchangeThreadViewModel
    }

    private val id get() = route.exchangeId
    private val retries = MutableStateFlow(0)
    private val local = MutableStateFlow(Local(draft = saved.get<String>(DRAFT_KEY) ?: drafts[route.exchangeId]))
    private var remoteSeq = 0
    private var nextLocalId = 0
    private var withdrawJob: Job? = null

    private val remote = retries
        .flatMapLatest { observeThread(id) }
        .scan(Remote()) { previous, result ->
            when (result) {
                is Outcome.Success -> Remote(
                    seq = previous.seq + 1,
                    loading = false,
                    thread = result.value.value,
                    offline = result.value.fromCache,
                )
                is Outcome.Failure -> previous.copy(
                    seq = previous.seq + 1,
                    loading = false,
                    offline = previous.thread != null && result.error == ExchangesError.Offline,
                    error = result.error.takeIf { previous.thread == null },
                )
            }.also { remoteSeq = it.seq }
        }

    val state: StateFlow<ThreadUiState> = combine(remote, local, ::present)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), ThreadUiState())

    private val mutableEvents = Channel<ThreadEvent>(Channel.BUFFERED)
    val events: Flow<ThreadEvent> = mutableEvents.receiveAsFlow()

    fun retry() = retries.update { it + 1 }

    // region Proposal

    /** 6.07 "Aceptar": the other proposals for the listing are declined and both sides reserved (D4). */
    fun accept() {
        if (state.value.canAnswer) act { acceptProposal(id) }
    }

    /** 6.31 "Retirar propuesta": the thread reads "Retirada" at once; it is sent when the undo window ends. */
    fun withdraw() {
        if (!state.value.canWithdraw || local.value.acting) return
        local.update { it.copy(withdrawing = true) }
        withdrawJob = viewModelScope.launch {
            delay(WITHDRAW_UNDO_WINDOW)
            sendWithdrawal()
        }
    }

    /** 6.32 "Deshacer": nothing was sent, so the proposal is simply pending again. */
    fun undoWithdraw() {
        withdrawJob?.cancel()
        withdrawJob = null
        local.update { it.copy(withdrawing = false) }
    }

    private suspend fun sendWithdrawal() {
        withdrawJob = null
        when (val result = withdrawProposal(id)) {
            is Outcome.Success -> local.update {
                it.copy(withdrawing = false, changed = result.value, changedAt = remoteSeq)
            }
            is Outcome.Failure -> {
                local.update { it.copy(withdrawing = false) }
                mutableEvents.send(ThreadEvent.ActionFailed)
            }
        }
        retry()
    }

    // endregion

    // region Chat

    fun onDraftChange(text: String) {
        drafts[id] = text
        saved[DRAFT_KEY] = text
        local.update { it.copy(draft = text) }
    }

    /** Sends the draft; it shows as "Enviando" until the server has it, then as "No enviado" if it failed (7.04). */
    fun send() {
        val text = local.value.draft.trim()
        if (text.isEmpty() || !state.value.canCompose) return
        val message = OutgoingMessage("local-${nextLocalId++}", text, DeliveryState.SENDING)
        drafts[id] = ""
        saved[DRAFT_KEY] = ""
        local.update { it.copy(draft = "", outgoing = it.outgoing + message) }
        deliver(message)
    }

    /** 7.06 "Reintentar". */
    fun retrySend(localId: String) {
        val message = local.value.outgoing.firstOrNull { it.localId == localId && it.state == DeliveryState.FAILED }
            ?: return
        setDelivery(localId, DeliveryState.SENDING)
        deliver(message)
    }

    /** 7.06 "Eliminar": the failed message never reached the server, so it only leaves this device. */
    fun deleteFailed(localId: String) {
        local.update { current ->
            current.copy(outgoing = current.outgoing.filterNot { it.localId == localId && it.state == DeliveryState.FAILED })
        }
    }

    private fun deliver(message: OutgoingMessage) {
        viewModelScope.launch {
            when (val result = sendMessage(id, message.text)) {
                is Outcome.Success -> local.update { current ->
                    current.copy(
                        outgoing = current.outgoing.filterNot { it.localId == message.localId },
                        sent = current.sent + result.value,
                    )
                }
                is Outcome.Failure -> {
                    setDelivery(message.localId, DeliveryState.FAILED)
                    if (result.error == ExchangesError.Blocked || result.error == ExchangesError.InvalidState) retry()
                }
            }
        }
    }

    private fun setDelivery(localId: String, delivery: DeliveryState) = local.update { current ->
        current.copy(outgoing = current.outgoing.map { if (it.localId == localId) it.copy(state = delivery) else it })
    }

    // endregion

    // region Coordination

    /** "Proponer lugar" (chip, 7.02): the safe points list (6.09). */
    fun planPlace() = openPlanner(MeetingPlanner(PlannerStep.POINT, pointId = currentMeetingPointId()))

    /** "Proponer hora": straight to the day and time sheet when a place is known, else the place first. */
    fun planTime() {
        val pointId = currentMeetingPointId()
        openPlanner(MeetingPlanner(if (pointId != null) PlannerStep.TIME else PlannerStep.POINT, pointId = pointId))
    }

    /** 6.10 "Cambiar": the sheet of 6.35 for the proposed place. */
    fun changeMeeting() = openPlanner(MeetingPlanner(PlannerStep.TIME, pointId = currentMeetingPointId()))

    fun selectPoint(pointId: String) = local.update { it.copy(planner = it.planner?.copy(pointId = pointId)) }

    fun showNearOnly(nearOnly: Boolean) = local.update { it.copy(planner = it.planner?.copy(nearOnly = nearOnly)) }

    /** 6.09 "Proponer este punto": on to the day and time. */
    fun confirmPoint() = local.update { current ->
        val plan = current.planner?.takeIf { it.pointId != null } ?: return@update current
        current.copy(planner = plan.copy(step = PlannerStep.TIME))
    }

    fun selectDay(day: LocalDate) = local.update { it.copy(planner = it.planner?.copy(day = day)) }

    fun selectTime(time: LocalTime) = local.update { it.copy(planner = it.planner?.copy(time = time)) }

    /** Back from the date sheet goes to the list when it came from there; otherwise the planner closes. */
    fun closePlanner() = local.update { it.copy(planner = null) }

    /** "Proponer sáb 5 dic, 10:00" (6.35): the card of 6.34 replaces any proposal still waiting. */
    fun proposeMeetingNow() {
        val current = state.value
        if (!current.canProposeMeeting) return
        val plan = current.planner ?: return
        val at = plan.at(zone)?.toInstant() ?: return
        val pointId = plan.pointId ?: return
        local.update { it.copy(planner = plan.copy(sending = true)) }
        viewModelScope.launch {
            val result = proposeMeeting(id, pointId, at)
            local.update { it.copy(planner = if (result is Outcome.Success) null else it.planner?.copy(sending = false)) }
            handle(result)
        }
    }

    /** 6.10 "Aceptar": "Encuentro fijado" (6.37). */
    fun acceptMeetingNow() {
        val meeting = state.value.exchange?.meeting ?: return
        if (state.value.meetingToAnswer) act { acceptMeeting(id, meeting.id) }
    }

    /** 6.34 "Retirar". */
    fun withdrawMeetingNow() {
        val meeting = state.value.exchange?.meeting ?: return
        if (state.value.meetingWaiting) act { withdrawMeeting(id, meeting.id) }
    }

    private fun openPlanner(planner: MeetingPlanner) {
        if (!state.value.canCompose) return
        val today = clock.instant().atZone(zone).toLocalDate()
        local.update { it.copy(planner = planner.copy(day = planner.day ?: today)) }
        if (local.value.safePoints == null) {
            viewModelScope.launch {
                when (val result = getSafePoints()) {
                    is Outcome.Success -> local.update { it.copy(safePoints = result.value) }
                    is Outcome.Failure -> {
                        local.update { it.copy(planner = null) }
                        mutableEvents.send(ThreadEvent.ActionFailed)
                    }
                }
            }
        }
    }

    private fun currentMeetingPointId(): String? =
        state.value.exchange?.meeting?.takeIf { it.state != MeetingState.WITHDRAWN }?.point?.id

    // endregion

    // region Cancel and block

    /** 6.40 "Cancelar intercambio", after the dialog: the listings are "Activa" again (finding 13). */
    fun cancel() {
        if (state.value.canCancel) act { cancelExchange(id) }
    }

    /** 7.05 "Bloquear", after the dialog: the exchange ends and the thread turns read-only (7.08, D8). */
    fun block() {
        val exchange = state.value.exchange ?: return
        if (exchange.blockedByViewer || local.value.acting) return
        actOnPerson { blockInExchange(exchange) }
    }

    /** 7.08 "Desbloquear": the person can write again; the ended exchange stays ended (D8). */
    fun unblock() {
        val exchange = state.value.exchange ?: return
        if (!exchange.blockedByViewer || local.value.acting) return
        actOnPerson { unblockPerson(exchange.counterpart.id) }
    }

    // endregion

    private fun act(action: suspend () -> ExchangesOutcome<Exchange>) {
        if (local.value.acting) return
        local.update { it.copy(acting = true) }
        viewModelScope.launch {
            val result = action()
            local.update { it.copy(acting = false) }
            handle(result)
        }
    }

    private suspend fun handle(result: ExchangesOutcome<Exchange>) {
        when (result) {
            is Outcome.Success -> local.update { it.copy(changed = result.value, changedAt = remoteSeq) }
            is Outcome.Failure -> mutableEvents.send(ThreadEvent.ActionFailed)
        }
        retry()
    }

    private fun actOnPerson(action: suspend () -> ExchangesOutcome<Unit>) {
        local.update { it.copy(acting = true) }
        viewModelScope.launch {
            val result = action()
            local.update { it.copy(acting = false) }
            if (result is Outcome.Failure) mutableEvents.send(ThreadEvent.ActionFailed)
            retry()
        }
    }

    private fun present(remote: Remote, local: Local): ThreadUiState {
        val now = clock.instant().atZone(zone)
        val thread = remote.thread?.let { withLocalChanges(it, remote.seq, local) }
        val exchange = thread?.exchange
        val today = now.toLocalDate()
        return ThreadUiState(
            loading = remote.loading,
            thread = thread,
            offline = remote.offline,
            error = remote.error,
            acting = local.acting,
            draft = local.draft,
            timeline = thread?.let {
                chatTimeline(it.messages, local.outgoing, it.exchange.viewerRole, it.counterpartReadAt, zone)
            }.orEmpty(),
            suggestions = exchange?.let { chatSuggestions(it, today, zone, local.draft) }.orEmpty(),
            templates = exchange?.let { chatTemplates(it, today, zone) }.orEmpty(),
            contactWarning = ContactData.detect(local.draft),
            withdrawing = local.withdrawing,
            planner = local.planner,
            safePoints = local.safePoints,
            now = now,
        )
    }

    /** The thread as the server sent it, plus what this screen did since the last poll. */
    private fun withLocalChanges(thread: ExchangeThread, seq: Int, local: Local): ExchangeThread {
        var exchange = local.changed?.takeIf { local.changedAt == seq && it.id == thread.exchange.id } ?: thread.exchange
        val known = thread.messages.mapTo(HashSet()) { it.id }
        var messages = thread.messages + local.sent.filter { it.id !in known }
        if (local.withdrawing) {
            exchange = exchange.copy(status = ExchangeStatus.WITHDRAWN)
            messages = messages + Message.System(
                "local-withdrawn",
                clock.instant(),
                SystemEvent.WITHDRAWN,
                ExchangeRole.PROPOSER,
            )
        }
        return thread.copy(exchange = exchange, messages = messages)
    }

    /** Leaving within the undo window does not undo: the withdrawal is sent anyway. */
    override fun onCleared() {
        // viewModelScope, and with it the undo timer, is already cancelled here.
        if (local.value.withdrawing) {
            CoroutineScope(Dispatchers.Main + NonCancellable).launch { withdrawProposal(id) }
        }
    }

    private data class Remote(
        val seq: Int = 0,
        val loading: Boolean = true,
        val thread: ExchangeThread? = null,
        val offline: Boolean = false,
        val error: ExchangesError? = null,
    )

    private data class Local(
        val acting: Boolean = false,
        /** The exchange as the last action returned it, shown until the next poll ([changedAt]) replaces it. */
        val changed: Exchange? = null,
        val changedAt: Int = -1,
        /** Messages the server accepted that a poll has not brought yet. */
        val sent: List<Message.Text> = emptyList(),
        val outgoing: List<OutgoingMessage> = emptyList(),
        val draft: String = "",
        val withdrawing: Boolean = false,
        val planner: MeetingPlanner? = null,
        val safePoints: List<SafePoint>? = null,
    )

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L

        /** The composer text survives process death for the open thread; [ChatDrafts] keeps it across threads. */
        const val DRAFT_KEY = "draft"
    }
}
