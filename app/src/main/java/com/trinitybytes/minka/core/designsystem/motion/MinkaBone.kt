package com.trinitybytes.minka.core.designsystem.motion

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer

private const val PulseMs = 1200
private const val PulseLowAlpha = 0.5f

/**
 * Skeleton placeholder: a surface-container block whose alpha pulses between 0.5 and 1. It is
 * static when motion is reduced. The alpha is read inside `graphicsLayer`, so the pulse only
 * redraws. Under a test clock use `mainClock.autoAdvance = false`: the pulse never goes idle.
 */
@Composable
fun MinkaBone(modifier: Modifier = Modifier, shape: Shape = MaterialTheme.shapes.medium) {
    val reduced = LocalReducedMotion.current
    val pulse = if (reduced) {
        null
    } else {
        rememberInfiniteTransition(label = "bone").animateFloat(
            initialValue = 1f,
            targetValue = PulseLowAlpha,
            animationSpec = infiniteRepeatable(tween(PulseMs / 2, easing = LinearEasing), RepeatMode.Reverse),
            label = "boneAlpha",
        )
    }
    Box(
        modifier
            .graphicsLayer { alpha = pulse?.value ?: 1f }
            .background(MaterialTheme.colorScheme.surfaceContainerHigh, shape),
    )
}
