package com.trinitybytes.minka.core.designsystem.motion

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Cross-fade between loading, content, empty and error. Fast, opacity only (no size change), snaps when reduced.
 * [contentKey] says when two targets are the same content: a change of target under the same key updates it in place
 * and the fade runs only when the key changes, so the outgoing content keeps the payload it was shown with.
 */
@Composable
fun <T> StateCrossfade(
    targetState: T,
    modifier: Modifier = Modifier,
    label: String = "stateCrossfade",
    contentKey: ((T) -> Any?)? = null,
    content: @Composable (T) -> Unit,
) {
    val spec = if (LocalReducedMotion.current) snap<Float>() else tween(MinkaMotion.ExitMs, easing = MinkaMotion.EaseOut)
    if (contentKey == null) {
        Crossfade(targetState = targetState, modifier = modifier, animationSpec = spec, label = label, content = content)
    } else {
        AnimatedContent(
            targetState = targetState,
            modifier = modifier,
            transitionSpec = { fadeIn(spec) togetherWith fadeOut(spec) },
            label = label,
            contentKey = contentKey,
            content = { content(it) },
        )
    }
}
