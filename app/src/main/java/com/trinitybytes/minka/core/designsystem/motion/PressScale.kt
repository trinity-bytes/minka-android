package com.trinitybytes.minka.core.designsystem.motion

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer

/**
 * Scales a card or row to [pressedScale] while it is pressed, for surfaces without Material press
 * feedback (buttons morph their shape instead). Pass the same [interactionSource] to the clickable
 * so the ripple stays. The scale is read inside `graphicsLayer`, so a press never recomposes or
 * relayouts. No effect when motion is reduced.
 */
fun Modifier.minkaPressScale(
    interactionSource: InteractionSource,
    pressedScale: Float = MinkaMotion.PressedScale,
): Modifier = composed {
    if (LocalReducedMotion.current) return@composed Modifier
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = minkaEffectsSpec(),
        label = "pressScale",
    )
    Modifier.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}
