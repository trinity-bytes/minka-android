package com.trinitybytes.minka.core.designsystem.component

import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.trinitybytes.minka.R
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
    if (item.badgeCount <= 0) {
        Icon(item.icon, contentDescription = null)
        return
    }
    val description = pluralStringResource(R.plurals.nav_badge_description, item.badgeCount, item.badgeCount)
    BadgedBox(
        badge = {
            Badge(Modifier.semantics { contentDescription = description }) {
                Text(if (item.badgeCount > MaxBadgeCount) "$MaxBadgeCount+" else item.badgeCount.toString())
            }
        },
    ) {
        Icon(item.icon, contentDescription = null)
    }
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
                label = { Text(item.label) },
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
