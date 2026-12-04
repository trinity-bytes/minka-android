package com.trinitybytes.minka.core.designsystem.motion

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.navigation3.ListDetailSceneStrategy
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.navigation3.scene.Scene

/**
 * Screen transitions, one definition per relation between two screens (audit 2):
 *
 * - push and pop: parent to child, shared-axis X (the new screen enters from the right, the old one shifts a
 *   little the other way); pop is the exact reverse.
 * - predictive pop: the back gesture drives the same relation with a scale, so the screen below grows into place.
 * - fade-through: siblings with no spatial relation (tabs, completion screens, `replaceAll`).
 * - modal: a task opened from the bottom (Publish, Propose, Closing, Rate) slides up over a still screen and
 *   slides down when it closes.
 * - panes: at expanded widths in Buscar and Intercambios the list stays still and the detail changes in place.
 *
 * Travel uses tweens, not the theme's spatial springs: the expressive spring overshoots, which would show a gap
 * beside a full-screen slide. Opacity uses the same tweens. With reduced motion every relation snaps, except
 * fade-through, which keeps its short fade so a state change is still visible.
 *
 * Entries opt in to a relation through metadata ([modal], [completion]); the transition lambdas below read it
 * from the entering scene on push and from the leaving scene on pop. Everything else is a plain push or pop.
 */
object NavMotion {
    internal const val RelationKey = "minka.motion.relation"

    /** The relations an entry can ask for; a screen with none is a plain push or pop. */
    enum class Relation { Modal, FadeThrough }

    /** Metadata for a task screen that slides up from the bottom and back down. */
    fun modal(): Map<String, Any> = mapOf(RelationKey to Relation.Modal)

    /** Metadata for a screen that is a mood change or a terminal state (completion, first screen of a flow). */
    fun completion(): Map<String, Any> = mapOf(RelationKey to Relation.FadeThrough)

    internal fun relationOf(scene: Scene<*>): Relation? =
        scene.entries.lastOrNull()?.metadata?.get(RelationKey) as? Relation

    /**
     * Metadata for a list pane that never moves: no enter, exit or bounds animation when the detail beside it
     * changes. Add to the entry's list-pane metadata.
     */
    @OptIn(ExperimentalMaterial3AdaptiveApi::class)
    fun stillListPane(): Map<String, Any> =
        ListDetailSceneStrategy.paneAnimation(EnterTransition.None, ExitTransition.None, snap())

    /**
     * Metadata for a detail pane that cross-fades when the selection changes (Buscar and Intercambios at
     * expanded widths): opacity only, no slide, no bounds animation. Add to the entry's detail-pane metadata.
     * The durations follow the system animator scale, so they are instant when animations are off.
     */
    @OptIn(ExperimentalMaterial3AdaptiveApi::class)
    fun crossFadingDetailPane(): Map<String, Any> = ListDetailSceneStrategy.paneAnimation(
        fadeIn(tween(MinkaMotion.EnterMs, easing = MinkaMotion.EaseOut)),
        fadeOut(tween(MinkaMotion.ExitMs, easing = MinkaMotion.EaseOut)),
        snap(),
    )

    private const val PushEnterFraction = 0.30f
    private const val PushExitFraction = 0.15f
    private const val PredictiveScale = 0.9f
    private const val PredictiveSlideFraction = 0.25f
    private const val PredictiveEdgeRight = 1

    private val enterTween get() = tween<Float>(MinkaMotion.EnterMs, easing = MinkaMotion.EaseOut)
    private val exitTween get() = tween<Float>(MinkaMotion.ExitMs, easing = MinkaMotion.EaseOut)

    private fun fraction(size: Int, fraction: Float) = (size * fraction).toInt()

    /**
     * Keeps the leaving screen drawn, unchanged, while the screen above it finishes entering. (Compose's own
     * `KeepUntilTransitionsFinished` is internal in this version; a fade to full opacity lasts as long.)
     */
    private val hold: ExitTransition
        get() = fadeOut(tween(MinkaMotion.EnterMs), targetAlpha = 1f)

    private val snap: ContentTransform = EnterTransition.None togetherWith ExitTransition.None

    /** The new screen enters from the right over the old one, which shifts left and dims. */
    fun push(reduced: Boolean): ContentTransform {
        if (reduced) return snap
        return (
            slideInHorizontally(tween(MinkaMotion.EnterMs, easing = MinkaMotion.EaseOut)) { fraction(it, PushEnterFraction) } +
                fadeIn(enterTween)
            ) togetherWith (
            slideOutHorizontally(tween(MinkaMotion.EnterMs, easing = MinkaMotion.EaseOut)) { -fraction(it, PushExitFraction) } +
                fadeOut(exitTween, targetAlpha = 0.6f)
            )
    }

    /** Reverse of [push]: the old screen leaves to the right, the one below returns from the left. */
    fun pop(reduced: Boolean): ContentTransform {
        if (reduced) return snap
        return (
            slideInHorizontally(tween(MinkaMotion.EnterMs, easing = MinkaMotion.EaseOut)) { -fraction(it, PushExitFraction) } +
                fadeIn(enterTween, initialAlpha = 0.6f)
            ) togetherWith (
            slideOutHorizontally(tween(MinkaMotion.EnterMs, easing = MinkaMotion.EaseOut)) { fraction(it, PushEnterFraction) } +
                fadeOut(exitTween)
            )
    }

    /** Back gesture in progress: the screen below grows from 0.9 as the current one shrinks and slides away. */
    fun predictivePop(reduced: Boolean, swipeEdge: Int): ContentTransform {
        if (reduced) return snap
        val direction = if (swipeEdge == PredictiveEdgeRight) -1 else 1
        return (scaleIn(enterTween, initialScale = PredictiveScale) + fadeIn(enterTween, initialAlpha = 0.6f)) togetherWith (
            scaleOut(exitTween, targetScale = PredictiveScale) +
                slideOutHorizontally(tween(MinkaMotion.EnterMs, easing = MinkaMotion.EaseOut)) {
                    direction * fraction(it, PredictiveSlideFraction)
                } +
                fadeOut(exitTween)
            )
    }

    /** Siblings: the old screen fades out, then the new one fades in with a slight scale. No slide. */
    fun fadeThroughTransition(reduced: Boolean): ContentTransform = fadeThrough(reduced)

    /** A task slides up over the screen that opened it; that screen stays still underneath. */
    fun modalIn(reduced: Boolean): ContentTransform {
        if (reduced) return snap
        return (
            slideInVertically(tween(MinkaMotion.EnterMs, easing = MinkaMotion.EaseOut)) { it } +
                fadeIn(enterTween)
            ) togetherWith hold
    }

    /** The task slides down and away, revealing the screen that opened it. */
    fun modalOut(reduced: Boolean): ContentTransform {
        if (reduced) return snap
        return EnterTransition.None togetherWith (
            slideOutVertically(tween(MinkaMotion.ExitMs, easing = MinkaMotion.EaseOut)) { it } + fadeOut(exitTween)
            )
    }

    /**
     * Expanded list-detail: nothing travels. A new scene fades in over the old one (which stays until it is
     * covered, so the list pane never dips); on pop the leaving scene fades out over the one below.
     */
    fun panesIn(reduced: Boolean): ContentTransform {
        if (reduced) return snap
        return fadeIn(enterTween) togetherWith hold
    }

    /** Pop counterpart of [panesIn]. */
    fun panesOut(reduced: Boolean): ContentTransform {
        if (reduced) return snap
        return EnterTransition.None togetherWith fadeOut(exitTween)
    }
}

/**
 * The three transition lambdas a `NavDisplay` takes, for scenes of [T]. [isTabSwitch] tells, from the scene
 * being left and the scene being entered, whether they belong to different tabs (the whole content swaps, so
 * siblings fade through); it is read whenever a transition runs, so it holds until that transition settles.
 * [panes] is true at expanded widths in a tab whose root is a list pane.
 */
class NavTransitions<T : Any>(
    val transition: AnimatedContentTransitionScope<Scene<T>>.() -> ContentTransform,
    val popTransition: AnimatedContentTransitionScope<Scene<T>>.() -> ContentTransform,
    val predictivePopTransition: AnimatedContentTransitionScope<Scene<T>>.(Int) -> ContentTransform,
)

/** Builds [NavTransitions] for the current reduced-motion setting. */
@Composable
fun <T : Any> rememberNavTransitions(
    panes: Boolean = false,
    isTabSwitch: (initial: Scene<T>, target: Scene<T>) -> Boolean = { _, _ -> false },
): NavTransitions<T> {
    val reduced = LocalReducedMotion.current
    // The lambdas are built once; the check they call always sees the latest tab entries.
    val currentCheck by rememberUpdatedState(isTabSwitch)
    return remember(reduced, panes) { navTransitions(reduced, panes) { initial, target -> currentCheck(initial, target) } }
}

internal fun <T : Any> navTransitions(
    reduced: Boolean,
    panes: Boolean,
    isTabSwitch: (Scene<T>, Scene<T>) -> Boolean = { _, _ -> false },
): NavTransitions<T> =
    NavTransitions(
        transition = {
            when {
                isTabSwitch(initialState, targetState) -> NavMotion.fadeThroughTransition(reduced)
                NavMotion.relationOf(targetState) == NavMotion.Relation.Modal -> NavMotion.modalIn(reduced)
                NavMotion.relationOf(targetState) == NavMotion.Relation.FadeThrough -> NavMotion.fadeThroughTransition(reduced)
                panes -> NavMotion.panesIn(reduced)
                else -> NavMotion.push(reduced)
            }
        },
        popTransition = {
            when {
                isTabSwitch(initialState, targetState) -> NavMotion.fadeThroughTransition(reduced)
                NavMotion.relationOf(initialState) == NavMotion.Relation.Modal -> NavMotion.modalOut(reduced)
                NavMotion.relationOf(initialState) == NavMotion.Relation.FadeThrough -> NavMotion.fadeThroughTransition(reduced)
                panes -> NavMotion.panesOut(reduced)
                else -> NavMotion.pop(reduced)
            }
        },
        predictivePopTransition = { swipeEdge ->
            when {
                isTabSwitch(initialState, targetState) -> NavMotion.fadeThroughTransition(reduced)
                NavMotion.relationOf(initialState) == NavMotion.Relation.Modal -> NavMotion.modalOut(reduced)
                NavMotion.relationOf(initialState) == NavMotion.Relation.FadeThrough -> NavMotion.fadeThroughTransition(reduced)
                panes -> NavMotion.panesOut(reduced)
                else -> NavMotion.predictivePop(reduced, swipeEdge)
            }
        },
    )
