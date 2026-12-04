package com.trinitybytes.minka.features.onboarding.presentation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trinitybytes.minka.R
import com.trinitybytes.minka.core.designsystem.component.MinkaButton
import com.trinitybytes.minka.core.designsystem.component.MinkaButtonSize
import com.trinitybytes.minka.core.designsystem.component.MinkaExpressiveShapes
import com.trinitybytes.minka.core.designsystem.component.MinkaMessageEffect
import com.trinitybytes.minka.core.designsystem.component.MinkaSnackbarHost
import com.trinitybytes.minka.core.designsystem.component.MinkaStickerTone
import com.trinitybytes.minka.core.designsystem.component.ObserveAsEvents

/** Figma 1.21. "Explorar Mink'a" completes onboarding; [onGoHome] opens Inicio with nothing behind. */
@Composable
fun AllSetScreen(onGoHome: () -> Unit, viewModel: AllSetViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val goHome by rememberUpdatedState(onGoHome)
    val snackbar = remember { SnackbarHostState() }
    MinkaMessageEffect(
        hostState = snackbar,
        message = uiState.message,
        text = uiState.message?.let { setupMessageText(it) },
        onShown = viewModel::onMessageShown,
    )
    ObserveAsEvents(viewModel.events) { event ->
        when (event) {
            AllSetEvent.GoHome -> goHome()
        }
    }
    Box(Modifier.fillMaxSize()) {
        AllSetContent(uiState = uiState, onExplore = viewModel::onExplore)
        MinkaSnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).safeDrawingPadding())
    }
}

@Composable
fun AllSetContent(uiState: AllSetUiState, onExplore: () -> Unit, modifier: Modifier = Modifier) {
    PhotoStepLayout(
        stage = AllSetStage,
        title = if (uiState.firstName.isBlank()) {
            stringResource(R.string.setup_all_set_title_no_name)
        } else {
            stringResource(R.string.setup_all_set_title, uiState.firstName)
        },
        titleStyle = MaterialTheme.typography.displaySmall,
        body = uiState.districtName
            ?.let { stringResource(R.string.setup_all_set_body, it) }
            ?: stringResource(R.string.setup_all_set_body_no_district),
        modifier = modifier,
    ) {
        MinkaButton(
            text = stringResource(R.string.setup_explore),
            onClick = onExplore,
            modifier = Modifier.fillMaxWidth(),
            size = MinkaButtonSize.Large,
            loading = uiState.isFinishing,
        )
    }
}


internal val AllSetStage = PhotoStage(
    photo = R.drawable.onboarding_all_set,
    blob = MinkaExpressiveShapes.BlobB,
    photoTop = 37.dp,
    photoOverflow = 112.dp,
    icon = Icons.Rounded.Check,
    accent = StageAccent.Coral,
    sticker = R.string.setup_all_set_sticker,
    stickerTone = MinkaStickerTone.Paper,
    stickerRotation = -5f,
    stickerBottom = 44.dp,
)
