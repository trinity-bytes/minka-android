package com.trinitybytes.minka.core.designsystem.component

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged

/** Calls [onLost] when the field had focus and loses it (validation on leaving a field, 1.06 and 1.13). */
@Composable
fun Modifier.onFocusLost(onLost: () -> Unit): Modifier {
    // Remembered so a recomposition while typing does not forget that the field had focus.
    val hadFocus = remember { BooleanArray(1) }
    val lost by rememberUpdatedState(onLost)
    return onFocusChanged { state ->
        if (hadFocus[0] && !state.hasFocus) lost()
        hadFocus[0] = state.hasFocus
    }
}
