package com.trinitybytes.minka.navigation

import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.dropUnlessResumed

/**
 * Pushes [key] unless it is already on top. Taps that navigate run outside a Nav3 entry's lifecycle,
 * so `dropUnlessResumed` cannot drop the second tap of a double tap; comparing with the top does.
 */
internal fun <T> pushOnce(stack: MutableList<T>, key: T) {
    if (stack.lastOrNull() != key) stack.add(key)
}

/** Pops the top only when it matches [isTop], so a repeated close never pops the screen below. */
internal fun <T> popIf(stack: MutableList<T>, isTop: (T) -> Boolean) {
    val top = stack.lastOrNull() ?: return
    if (stack.size > 1 && isTop(top)) stack.removeAt(stack.lastIndex)
}

/** Replaces the top with [key] (6.03 replaces 6.01, so back skips the finished form); a root is never replaced. */
internal fun <T> replaceTop(stack: MutableList<T>, key: T) {
    if (stack.size > 1) stack[stack.lastIndex] = key else stack.add(key)
}

/** Pops back to the root and pushes [above] when given: "Ir al intercambio" opens [list, thread]. */
internal fun <T> resetAbove(stack: MutableList<T>, above: T?) {
    while (stack.size > 1) stack.removeAt(stack.lastIndex)
    if (above != null) stack.add(above)
}

/** Removes the top unless it is the root, which Back never pops. */
internal fun <T> MutableList<T>.pop() {
    if (size > 1) removeAt(lastIndex)
}

/** A Back handler for an entry's screen: pops once, and drops a repeat tap while the transition runs. */
@Composable
internal fun <T> MutableList<T>.dropBack(): () -> Unit = dropUnlessResumed { pop() }
