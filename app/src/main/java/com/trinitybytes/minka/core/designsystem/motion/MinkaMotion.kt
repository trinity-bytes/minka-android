package com.trinitybytes.minka.core.designsystem.motion

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable

/**
 * Motion tokens. Position, size, shape and scale use the theme's spatial specs; opacity and color
 * use its effects specs (see [minkaSpatialSpec] and [minkaEffectsSpec]). Durations exist only where
 * a spec does not fit (tween enters and exits); easing is ease-out, never ease-in on UI.
 */
object MinkaMotion {
    /** Enters ease out; they are slower than exits. */
    const val EnterMs = 220

    /** Exits run about 30 % faster than enters. */
    const val ExitMs = 150

    /** Press feedback. */
    const val PressMs = 100

    /** Gap between staggered items; at most 4 items, onboarding and success moments only. */
    const val StaggerMs = 40

    /** Strong ease-out for tween enters. */
    val EaseOut = CubicBezierEasing(0.23f, 1f, 0.32f, 1f)

    /** Scale a pressed card or row settles at. */
    const val PressedScale = 0.97f
}

/**
 * Spec for position, size, scale and shape. Small elements use [fast]. Snaps when motion is reduced.
 * Overshoots in the expressive scheme: keep it off text and photo edges.
 */
@Composable
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
fun <T> minkaSpatialSpec(fast: Boolean = false): FiniteAnimationSpec<T> {
    if (LocalReducedMotion.current) return snap()
    val scheme = MaterialTheme.motionScheme
    return if (fast) scheme.fastSpatialSpec() else scheme.defaultSpatialSpec()
}

/** Spec for opacity and color; never overshoots. Snaps when motion is reduced. */
@Composable
fun <T> minkaEffectsSpec(fast: Boolean = true): FiniteAnimationSpec<T> {
    if (LocalReducedMotion.current) return snap()
    val scheme = MaterialTheme.motionScheme
    return if (fast) scheme.fastEffectsSpec() else scheme.defaultEffectsSpec()
}
