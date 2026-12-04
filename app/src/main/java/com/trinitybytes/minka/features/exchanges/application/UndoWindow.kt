package com.trinitybytes.minka.features.exchanges.application

import kotlin.time.Duration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * An action that waits [window] for "Deshacer" before it is sent (6.26, 6.32). It runs in [scope], which must
 * outlive the screen, so leaving the screen never loses it: [flush] sends it at once. Once the request has begun
 * [undo] refuses, and the request is never cancelled. Starting another action sends a waiting one first.
 */
class UndoWindow internal constructor(
    private val scope: CoroutineScope,
    private val window: Duration,
    // Test seam for a timer that resumed just before another action takes the slot.
    private val beforeExpiryClaim: () -> Unit,
) {
    constructor(scope: CoroutineScope, window: Duration) : this(scope, window, {})

    private var waiting: Job? = null
    private class Pending(val send: suspend () -> Unit)
    private var pending: Pending? = null

    /** Sends [action] when the window ends, unless [undo] comes first. */
    @Synchronized
    fun start(action: suspend () -> Unit) {
        flush()
        val candidate = Pending(action)
        pending = candidate
        waiting = scope.launch {
            delay(window)
            beforeExpiryClaim()
            claim(candidate)?.invoke()
        }
    }

    /** Takes the waiting action back. False when nothing waits any more: it was sent, or is being sent. */
    @Synchronized
    fun undo(): Boolean {
        if (pending == null) return false
        pending = null
        waiting?.cancel()
        waiting = null
        return true
    }

    /** Sends a waiting action now, for when the screen goes away. */
    @Synchronized
    fun flush() {
        val candidate = pending ?: return
        pending = null
        waiting?.cancel()
        waiting = null
        scope.launch { candidate.send() }
    }

    @Synchronized
    private fun claim(candidate: Pending): (suspend () -> Unit)? {
        // Cancellation cannot stop a timer that has already resumed and is waiting for the monitor.
        if (pending !== candidate) return null
        pending = null
        waiting = null
        return candidate.send
    }
}
