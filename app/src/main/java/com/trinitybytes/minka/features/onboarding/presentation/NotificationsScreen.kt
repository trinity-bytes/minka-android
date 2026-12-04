package com.trinitybytes.minka.features.onboarding.presentation

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.NotificationsActive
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
import com.trinitybytes.minka.core.designsystem.component.MinkaButtonStyle
import com.trinitybytes.minka.core.designsystem.component.MinkaExpressiveShapes
import com.trinitybytes.minka.core.designsystem.component.MinkaMessageEffect
import com.trinitybytes.minka.core.designsystem.component.MinkaSnackbarHost
import com.trinitybytes.minka.core.designsystem.component.MinkaStickerTone
import com.trinitybytes.minka.core.designsystem.component.ObserveAsEvents
import com.trinitybytes.minka.core.designsystem.theme.MinkaSpacing

/**
 * Figma 1.20. "Activar notificaciones" shows the system dialog on Android 13+ (below it, the
 * notifications are on already); whatever the answer, or with "Ahora no", [onDone] continues.
 */
@Composable
fun NotificationsScreen(onDone: () -> Unit, viewModel: NotificationsViewModel = hiltViewModel()) {
    val done by rememberUpdatedState(onDone)
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    MinkaMessageEffect(
        hostState = snackbar,
        message = uiState.message,
        text = uiState.message?.let { setupMessageText(it) },
        onShown = viewModel::onMessageShown,
    )
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        viewModel.onPermissionResult(granted)
    }
    ObserveAsEvents(viewModel.events) { event ->
        when (event) {
            // Only emitted on Android 13+, where the permission exists.
            NotificationsEvent.RequestPermission -> permission.launch(Manifest.permission.POST_NOTIFICATIONS)
            NotificationsEvent.Done -> done()
        }
    }
    Box(Modifier.fillMaxSize()) {
        NotificationsContent(onEnable = viewModel::onEnable, onNotNow = viewModel::onNotNow)
        MinkaSnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).safeDrawingPadding())
    }
}

@Composable
fun NotificationsContent(onEnable: () -> Unit, onNotNow: () -> Unit, modifier: Modifier = Modifier) {
    PhotoStepLayout(
        stage = NotificationsStage,
        title = stringResource(R.string.setup_notifications_title),
        titleStyle = MaterialTheme.typography.headlineLarge,
        body = stringResource(R.string.setup_notifications_body),
        modifier = modifier,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(MinkaSpacing.s8)) {
            MinkaButton(
                text = stringResource(R.string.setup_notifications_enable),
                onClick = onEnable,
                modifier = Modifier.fillMaxWidth(),
                size = MinkaButtonSize.Large,
            )
            MinkaButton(
                text = stringResource(R.string.setup_notifications_not_now),
                onClick = onNotNow,
                modifier = Modifier.fillMaxWidth(),
                style = MinkaButtonStyle.Text,
                size = MinkaButtonSize.Large,
            )
        }
    }
}


internal val NotificationsStage = PhotoStage(
    photo = R.drawable.onboarding_notifications,
    blob = MinkaExpressiveShapes.BlobA,
    photoTop = 31.dp,
    photoOverflow = 94.dp,
    icon = Icons.Rounded.NotificationsActive,
    accent = StageAccent.Sky,
    sticker = R.string.setup_notifications_sticker,
    stickerTone = MinkaStickerTone.Ink,
    stickerRotation = 4f,
    stickerBottom = 32.dp,
)
