package com.trinitybytes.minka.core.designsystem.component

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import com.trinitybytes.minka.R
import com.trinitybytes.minka.core.designsystem.motion.LocalReducedMotion
import com.trinitybytes.minka.core.designsystem.motion.MinkaMotion
import com.trinitybytes.minka.core.designsystem.motion.minkaEffectsSpec
import com.trinitybytes.minka.core.designsystem.motion.minkaSpatialSpec
import com.trinitybytes.minka.core.designsystem.motion.tabularNumerals
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

/** A destination shared by the compact bar and expanded rail; [badgeCount] above 0 shows an M3 badge. */
data class MinkaNavigationItem(
    val label: String,
    val icon: ImageVector,
    val selected: Boolean,
    val onClick: () -> Unit,
    val badgeCount: Int = 0,
)

/** The destination icon with its count badge; the count is part of the badge's own description. */
@Composable
internal fun MinkaNavigationIcon(item: MinkaNavigationItem) {
    val reduced = LocalReducedMotion.current
    // The count a badge keeps showing while it fades out after the count dropped to 0.
    val lastCount = remember { intArrayOf(item.badgeCount) }
    if (item.badgeCount > 0) lastCount[0] = item.badgeCount
    val shown = lastCount[0]
    val description = pluralStringResource(R.plurals.nav_badge_description, shown, shown)
    BadgedBox(
        badge = {
            // Present from the first composition: no motion for a badge that was already there.
            AnimatedVisibility(
                visible = item.badgeCount > 0,
                enter = if (reduced) EnterTransition.None else fadeIn(minkaEffectsSpec()) + scaleIn(minkaSpatialSpec(fast = true), BadgeEnterScale),
                exit = if (reduced) ExitTransition.None else fadeOut(minkaEffectsSpec()) + scaleOut(minkaEffectsSpec(), BadgeEnterScale),
            ) {
                Badge(Modifier.testTag("navBadge-${item.label}").semantics { contentDescription = description }) {
                    AnimatedContent(
                        targetState = shown,
                        transitionSpec = { badgeCountTransition(reduced, increasing = targetState > initialState) },
                        label = "badgeCount",
                    ) { count ->
                        // A count badge is a decoration of the icon, which does not scale with the font: at 200 %
                        // the number would grow the badge over the glyph, so its text keeps the default size.
                        val density = LocalDensity.current
                        CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 1f)) {
                            Text(
                                text = if (count > MaxBadgeCount) "$MaxBadgeCount+" else count.toString(),
                                style = LocalTextStyle.current.tabularNumerals(),
                            )
                        }
                    }
                }
            }
        },
    ) {
        Icon(item.icon, contentDescription = null, modifier = Modifier.testTag("navIcon-${item.label}"))
    }
}

/** A destination label: one line with an ellipsis (M3 navigation guidance), never broken mid-word at large font. */
@Composable
internal fun MinkaNavigationLabel(text: String) {
    Text(text, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

private const val BadgeEnterScale = 0.7f

/** Subtle vertical cross-fade: the new number comes from below when the count grows, from above when it shrinks. */
private fun AnimatedContentTransitionScope<Int>.badgeCountTransition(reduced: Boolean, increasing: Boolean): ContentTransform {
    val fade = fadeIn(tween(MinkaMotion.PressMs)) togetherWith fadeOut(tween(MinkaMotion.PressMs))
    if (reduced) return fade
    val direction = if (increasing) 1 else -1
    return (slideInVertically(tween(MinkaMotion.EnterMs, easing = MinkaMotion.EaseOut)) { direction * it / 2 } + fadeIn(tween(MinkaMotion.PressMs)))
        .togetherWith(slideOutVertically(tween(MinkaMotion.ExitMs, easing = MinkaMotion.EaseOut)) { -direction * it / 2 } + fadeOut(tween(MinkaMotion.PressMs)))
}

private const val MaxBadgeCount = 99

internal data class MinkaNavigationColors(
    val container: Color,
    val indicator: Color,
    val selectedIcon: Color,
    val selectedText: Color,
    val unselected: Color,
)

@Composable
internal fun minkaNavigationColors(): MinkaNavigationColors = MinkaNavigationColors(
    container = MaterialTheme.colorScheme.surfaceContainerLowest,
    indicator = MaterialTheme.colorScheme.inverseSurface,
    selectedIcon = MaterialTheme.colorScheme.inverseOnSurface,
    selectedText = MaterialTheme.colorScheme.onSurface,
    unselected = MaterialTheme.colorScheme.onSurfaceVariant,
)

/** Compact navigation with the Figma selection and surface colors. */
@Composable
fun MinkaNavigationBar(items: List<MinkaNavigationItem>) {
    val colors = minkaNavigationColors()
    NavigationBar(containerColor = colors.container) {
        items.forEach { item ->
            NavigationBarItem(
                selected = item.selected,
                onClick = item.onClick,
                icon = { MinkaNavigationIcon(item) },
                label = { MinkaNavigationLabel(item.label) },
                colors = NavigationBarItemDefaults.colors(
                    indicatorColor = colors.indicator,
                    selectedIconColor = colors.selectedIcon,
                    selectedTextColor = colors.selectedText,
                    unselectedIconColor = colors.unselected,
                    unselectedTextColor = colors.unselected,
                ),
            )
        }
    }
}
