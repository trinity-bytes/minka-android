package com.trinitybytes.minka.core.designsystem.motion

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith

private const val ExitFadeMs = 90
private const val EnterFadeMs = MinkaMotion.EnterMs - ExitFadeMs
private const val EnterScale = 0.96f

/**
 * Fade-through for siblings with no spatial relation (tabs, completion screens): the old content
 * fades out first, then the new fades in with a slight scale up. With [reduced] it is a short fade
 * with no scale.
 */
fun fadeThroughEnter(reduced: Boolean = false): EnterTransition =
    if (reduced) {
        fadeIn(tween(ReducedFadeMs))
    } else {
        fadeIn(tween(EnterFadeMs, delayMillis = ExitFadeMs, easing = MinkaMotion.EaseOut)) +
            scaleIn(tween(EnterFadeMs, delayMillis = ExitFadeMs, easing = MinkaMotion.EaseOut), initialScale = EnterScale)
    }

/** Exit half of [fadeThrough]. */
fun fadeThroughExit(reduced: Boolean = false): ExitTransition =
    fadeOut(tween(if (reduced) ReducedFadeMs else ExitFadeMs, easing = MinkaMotion.EaseOut))

/** Enter and exit as one pair. */
fun fadeThrough(reduced: Boolean = false): ContentTransform =
    fadeThroughEnter(reduced) togetherWith fadeThroughExit(reduced)

private const val ReducedFadeMs = 90
