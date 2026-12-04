package com.trinitybytes.minka.core.designsystem.motion

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import kotlinx.coroutines.delay

/** A one-shot spatial settle. Read the value in a draw layer; [play] is sampled on entry only. */
@Composable
internal fun rememberOneShotSettle(
    play: Boolean = true,
    initialValue: Float = 0f,
    delayMillis: Long = 0L,
): State<Float> {
    val reduced = LocalReducedMotion.current
    val progress = remember { Animatable(if (play && !reduced) initialValue else 1f) }
    val spec = minkaSpatialSpec<Float>(fast = true)
    LaunchedEffect(reduced) {
        if (reduced) {
            progress.snapTo(1f)
        } else if (progress.value != 1f) {
            delay(delayMillis)
            progress.animateTo(1f, spec)
        }
    }
    return progress.asState()
}
