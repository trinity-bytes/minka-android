package com.trinitybytes.minka.core.designsystem.motion

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Fades in and rises [distance] once, when the composable first enters the composition (empty and
 * error states). Draw-only: it never relayouts. No effect when motion is reduced.
 */
fun Modifier.minkaRiseIn(distance: Dp = 8.dp): Modifier = composed {
    val reduced = LocalReducedMotion.current
    val progress = remember { Animatable(if (reduced) 1f else 0f) }
    val spec = minkaEffectsSpec<Float>(fast = false)
    LaunchedEffect(Unit) { if (progress.value < 1f) progress.animateTo(1f, spec) }
    minkaRiseIn(distance) { progress.value }
}

/** Draw phase of a rise whose timeline is owned by the caller. */
internal fun Modifier.minkaRiseIn(distance: Dp, progress: () -> Float): Modifier = graphicsLayer {
    val p = progress()
    alpha = p
    translationY = (1f - p) * distance.toPx()
}
