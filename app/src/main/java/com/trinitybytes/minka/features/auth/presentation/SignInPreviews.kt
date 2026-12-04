package com.trinitybytes.minka.features.auth.presentation

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.trinitybytes.minka.core.designsystem.theme.MinkaTheme

@Composable
private fun SignInPreview(uiState: SignInUiState, lockSecondsLeft: Long? = null) {
    MinkaTheme {
        SignInContent(
            uiState = uiState,
            lockSecondsLeft = { lockSecondsLeft },
            onBack = {},
            onContactChange = {},
            onPasswordChange = {},
            onContactFocusLost = {},
            onSubmit = {},
            onForgotPassword = {},
            onGoogle = {},
            onRegister = {},
            onChooseGoogleAccount = {},
            onDismissGoogle = {},
            onDismissLock = {},
            onMessageShown = {},
            onRetry = {},
        )
    }
}

@Preview
@Composable
private fun SignInEmptyPreview() = SignInPreview(SignInUiState())

@Preview
@Composable
private fun SignInErrorPreview() = SignInPreview(
    SignInUiState(
        contact = "ana.quispe@",
        password = "1234",
        contactError = SignInFieldError.InvalidContact,
    ),
)

@Preview
@Composable
private fun SignInLoadingPreview() =
    SignInPreview(SignInUiState(contact = "ana.quispe@gmail.com", password = "Minka2026!", isLoading = true))

@Preview
@Composable
private fun SignInLockedPreview() =
    SignInPreview(
        SignInUiState(contact = "ana.quispe@gmail.com", password = "Minka2026", isLocked = true),
        lockSecondsLeft = 899,
    )
