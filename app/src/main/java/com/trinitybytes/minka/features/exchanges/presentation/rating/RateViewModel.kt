package com.trinitybytes.minka.features.exchanges.presentation.rating

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.trinitybytes.minka.core.domain.Outcome
import com.trinitybytes.minka.features.exchanges.application.GetExchangeThread
import com.trinitybytes.minka.features.exchanges.application.RateExchange
import com.trinitybytes.minka.features.exchanges.domain.Exchange
import com.trinitybytes.minka.features.exchanges.domain.ExchangesError
import com.trinitybytes.minka.features.exchanges.domain.MAX_STARS
import com.trinitybytes.minka.features.exchanges.domain.MIN_STARS
import com.trinitybytes.minka.features.exchanges.domain.Rating
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The attribute chips of 6.17, sent as they read. */
val RATING_TAGS = listOf("Puntual", "Amable", "Como se describía", "Buena comunicación")

/** "Comentario (máx. 200)". */
const val COMMENT_MAX = 200

data class RateUiState(
    val loading: Boolean = true,
    val exchange: Exchange? = null,
    val error: ExchangesError? = null,
    /** 0 until the viewer picks a star. */
    val stars: Int = 0,
    val tags: List<String> = emptyList(),
    val comment: String = "",
    /** "Elige de 1 a 5 estrellas" (6.46). */
    val starsError: Boolean = false,
    val sending: Boolean = false,
)

sealed interface RateEvent {
    /** 6.47: back to the closed thread with "Calificación enviada". */
    data object Sent : RateEvent

    data object Failed : RateEvent
}

/** 6.17: stars, attribute chips and an optional comment for the other person; validated on "Enviar". */
@HiltViewModel(assistedFactory = RateViewModel.Factory::class)
class RateViewModel @AssistedInject constructor(
    @Assisted private val exchangeId: String,
    private val getThread: GetExchangeThread,
    private val rateExchange: RateExchange,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(exchangeId: String): RateViewModel
    }

    private val mutableState = MutableStateFlow(RateUiState())
    val state: StateFlow<RateUiState> = mutableState.asStateFlow()

    private val mutableEvents = Channel<RateEvent>(Channel.BUFFERED)
    val events: Flow<RateEvent> = mutableEvents.receiveAsFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            mutableState.update { it.copy(loading = true, error = null) }
            when (val result = getThread(exchangeId)) {
                is Outcome.Success -> mutableState.update {
                    it.copy(loading = false, exchange = result.value.value.exchange)
                }
                is Outcome.Failure -> mutableState.update { it.copy(loading = false, error = result.error) }
            }
        }
    }

    fun setStars(stars: Int) {
        mutableState.update { it.copy(stars = stars.coerceIn(MIN_STARS, MAX_STARS), starsError = false) }
    }

    fun toggleTag(tag: String) {
        mutableState.update { state ->
            val tags = if (tag in state.tags) state.tags - tag else RATING_TAGS.filter { it in state.tags || it == tag }
            state.copy(tags = tags)
        }
    }

    fun onCommentChange(text: String) {
        mutableState.update { it.copy(comment = text.take(COMMENT_MAX)) }
    }

    /** "Enviar calificación": nothing leaves without a star (finding 37). */
    fun send() {
        val current = mutableState.value
        if (current.sending) return
        val rating = Rating(current.stars, current.comment.trim().ifEmpty { null }, current.tags)
        if (!rating.isValid) {
            mutableState.update { it.copy(starsError = true) }
            return
        }
        mutableState.update { it.copy(sending = true) }
        viewModelScope.launch {
            val result = rateExchange(exchangeId, rating)
            mutableState.update { it.copy(sending = false) }
            val done = result is Outcome.Success ||
                (result is Outcome.Failure && result.error == ExchangesError.AlreadyRated)
            mutableEvents.send(if (done) RateEvent.Sent else RateEvent.Failed)
        }
    }
}
