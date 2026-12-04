package com.trinitybytes.minka.features.onboarding.presentation

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.trinitybytes.minka.core.designsystem.theme.MinkaTheme

@Preview
@Composable
private fun NotificationsPreview() {
    MinkaTheme { NotificationsContent(onEnable = {}, onNotNow = {}) }
}

@Preview
@Composable
private fun AllSetPreview() {
    MinkaTheme { AllSetContent(AllSetUiState(firstName = "Ana", districtName = "Miraflores"), onExplore = {}) }
}
