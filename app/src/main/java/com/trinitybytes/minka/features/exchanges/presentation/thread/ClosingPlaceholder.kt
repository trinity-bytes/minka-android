package com.trinitybytes.minka.features.exchanges.presentation.thread

import androidx.compose.runtime.Composable
import com.trinitybytes.minka.core.designsystem.component.MinkaLoadErrorScreen

/**
 * TODO(T4): stands in for 6.12 (show code), 6.13 (scan) and 6.14 (type code) until T4 builds them, so the
 * route keys of 6.38 exist and compile. Not reachable as a finished state: T4 replaces it in the same phase.
 */
@Composable
fun ClosingPlaceholder(onBack: () -> Unit) {
    MinkaLoadErrorScreen(onBack = onBack, onRetry = onBack)
}
