package com.trinitybytes.minka.features.auth.presentation

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.trinitybytes.minka.core.designsystem.theme.MinkaTheme

@Composable
private fun RegisterPreview(uiState: RegisterUiState) {
    MinkaTheme {
        RegisterContent(
            uiState = uiState,
            onBack = {},
            onNameChange = {},
            onContactChange = {},
            onPasswordChange = {},
            onConfirmPasswordChange = {},
            onTermsChange = {},
            onContactFocusLost = {},
            onPasswordFocusLost = {},
            onConfirmPasswordFocusLost = {},
            onSubmit = {},
            onMessageShown = {},
            onRetry = {},
        )
    }
}

@Preview
@Composable
private fun RegisterDataPreview() = RegisterPreview(
    RegisterUiState(
        name = "Ana Quispe",
        contact = "ana.quispe@gmail.com",
        password = "minka2026",
        confirmPassword = "minka2026",
        termsAccepted = true,
    ),
)

@Preview
@Composable
private fun RegisterErrorsPreview() = RegisterPreview(
    RegisterUiState(
        name = "Ana Quispe",
        contact = "ana.quispe@gmail.com",
        password = "minka2026",
        confirmPassword = "minka2025",
        contactError = RegisterFieldError.ContactTaken,
        confirmError = RegisterFieldError.PasswordMismatch,
        termsError = true,
    ),
)
