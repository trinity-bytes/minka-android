package com.trinitybytes.minka.core.designsystem.motion

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed

/** The two scopes a shared element needs: the layout that hosts the transition and the current destination. */
@Immutable
@OptIn(ExperimentalSharedTransitionApi::class)
class MinkaSharedScope(
    val transition: SharedTransitionScope,
    val visibility: AnimatedVisibilityScope,
)

/** Null when no shared transition is running (list-detail panes, previews, tests). */
val LocalMinkaSharedScope = compositionLocalOf<MinkaSharedScope?> { null }

/**
 * Marks a listing's cover photo as a shared element with [key] (for example `photo-<id>`). A no-op
 * when there is no [LocalMinkaSharedScope] or motion is reduced. Photos only, never text.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
fun Modifier.minkaSharedPhoto(key: String): Modifier = composed {
    val scope = LocalMinkaSharedScope.current
    if (scope == null || LocalReducedMotion.current) return@composed Modifier
    with(scope.transition) {
        Modifier.sharedElement(
            sharedContentState = rememberSharedContentState(key),
            animatedVisibilityScope = scope.visibility,
        )
    }
}
