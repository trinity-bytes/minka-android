package com.trinitybytes.minka.features.exchanges.presentation.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.trinitybytes.minka.core.designsystem.component.FormMaxWidth
import com.trinitybytes.minka.core.designsystem.theme.MinkaSpacing

/**
 * Figma "Ventanas ≥840dp" forms (6.01, 6.12, 6.17): on an [expanded] window the whole form, app bar and fixed
 * actions included, sits in one centered panel of at most [FormMaxWidth] instead of stretching beside the rail.
 * The panel keeps the system bars clear itself, so the form inside does not pad for them again. Compact windows
 * get [content] as it is.
 */
@Composable
fun FormPanel(expanded: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    if (!expanded) {
        Box(modifier.fillMaxSize()) { content() }
        return
    }
    Box(
        modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(MinkaSpacing.s24),
        contentAlignment = Alignment.TopCenter,
    ) {
        Surface(
            Modifier
                .widthIn(max = FormMaxWidth)
                .fillMaxWidth()
                .fillMaxHeight()
                .consumeWindowInsets(WindowInsets.safeDrawing),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
        ) {
            content()
        }
    }
}
