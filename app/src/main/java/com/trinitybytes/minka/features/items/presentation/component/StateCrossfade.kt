package com.trinitybytes.minka.features.items.presentation.component

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.trinitybytes.minka.core.designsystem.motion.LocalReducedMotion
import com.trinitybytes.minka.core.designsystem.motion.MinkaMotion

/** Cross-fade between loading, content, empty and error. Fast, opacity only (no size change), snaps when reduced. */
@Composable
fun <T> StateCrossfade(
    targetState: T,
    modifier: Modifier = Modifier,
    label: String = "stateCrossfade",
    content: @Composable (T) -> Unit,
) {
    val spec = if (LocalReducedMotion.current) snap<Float>() else tween(MinkaMotion.ExitMs, easing = MinkaMotion.EaseOut)
    Crossfade(targetState = targetState, modifier = modifier, animationSpec = spec, label = label, content = content)
}
