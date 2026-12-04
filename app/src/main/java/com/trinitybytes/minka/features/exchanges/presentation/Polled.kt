package com.trinitybytes.minka.features.exchanges.presentation

import com.trinitybytes.minka.core.domain.Loaded
import com.trinitybytes.minka.core.domain.Outcome
import com.trinitybytes.minka.features.exchanges.domain.Exchange
import com.trinitybytes.minka.features.exchanges.domain.ExchangesError
import com.trinitybytes.minka.features.exchanges.domain.ExchangesOutcome
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.scan

/**
 * What the server last said about a polled resource. [value] stays from the last success when a later poll fails;
 * [error] is only set while there is no [value] to show.
 */
data class Polled<out T>(
    val loading: Boolean = true,
    val value: T? = null,
    /** The value comes from the cache, or a poll failed for lack of connection while a value is shown. */
    val offline: Boolean = false,
    val error: ExchangesError? = null,
)

/**
 * Observes again each time this counter changes ("Reintentar"), folding every poll into a [Polled]: the retry,
 * `flatMapLatest` and `scan` the list, the thread and the closing screens share.
 */
@OptIn(ExperimentalCoroutinesApi::class)
fun <T> Flow<Int>.polled(observe: () -> Flow<ExchangesOutcome<Loaded<T>>>): Flow<Polled<T>> =
    flatMapLatest { observe() }.scan(Polled()) { previous, result -> previous.after(result) }

private fun <T> Polled<T>.after(result: ExchangesOutcome<Loaded<T>>): Polled<T> = when (result) {
    is Outcome.Success -> Polled(loading = false, value = result.value.value, offline = result.value.fromCache)
    is Outcome.Failure -> copy(
        loading = false,
        offline = value != null && result.error == ExchangesError.Offline,
        error = result.error.takeIf { value == null },
    )
}

/**
 * The one rule for a local result over a fetched one: the exchange as an action answered it stands until a poll
 * brings the same or a newer version: an equal `updatedAt` means the server already holds it (and may add flags
 * that do not bump it, such as a block).
 */
fun Exchange.overlay(recorded: Exchange?): Exchange =
    if (recorded != null && recorded.id == id && recorded.updatedAt.isAfter(updatedAt)) recorded else this
