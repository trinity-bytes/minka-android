package com.trinitybytes.minka.core.domain

import androidx.lifecycle.SavedStateHandle
import java.time.Clock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * A one-second countdown whose absolute deadline survives process death in [savedState] under [key].
 *
 * [onTick] receives the remaining whole seconds, including zero. With [clearAtZero] the key is removed
 * when the countdown ends; a caller that reads the key to tell "never started" apart from "ended" keeps it.
 */
class SavedCountdown(
    private val scope: CoroutineScope,
    private val clock: Clock,
    private val savedState: SavedStateHandle,
    private val key: String,
    private val clearAtZero: Boolean = true,
    private val onTick: (Long) -> Unit,
) {
    private var job: Job? = null

    /** Stores a new deadline [seconds] from now and counts down to it. */
    fun start(seconds: Long) {
        val deadline = clock.millis() + seconds.coerceAtLeast(0) * 1_000L
        savedState[key] = deadline
        run(deadline)
    }

    /** Continues a stored deadline, if there is one. */
    fun resume() {
        savedState.get<Long>(key)?.let(::run)
    }

    /** Stops ticking and forgets the stored deadline. */
    fun cancel() {
        job?.cancel()
        savedState.remove<Long>(key)
    }

    private fun run(deadline: Long) {
        job?.cancel()
        job = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            countdown(deadline, clock).collect { left ->
                onTick(left)
                if (left == 0L && clearAtZero) savedState.remove<Long>(key)
            }
        }
    }
}
