package com.trinitybytes.minka.features.onboarding.presentation

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.trinitybytes.minka.core.designsystem.component.MinkaSticker
import com.trinitybytes.minka.core.designsystem.component.MinkaStickerTone
import com.trinitybytes.minka.core.designsystem.theme.MinkaShapes
import com.trinitybytes.minka.core.designsystem.theme.MinkaSpacing
import com.trinitybytes.minka.core.designsystem.theme.MinkaTheme

/** The 1.20/1.21 layout: a photo stage, centered texts and the actions, adapted by [AdaptivePhotoLayout]. */
@Composable
internal fun PhotoStepLayout(
    stage: PhotoStage,
    title: String,
    titleStyle: TextStyle,
    body: String,
    modifier: Modifier = Modifier,
    actions: @Composable () -> Unit,
) {
    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        AdaptivePhotoLayout(
            photo = { photoModifier -> PhotoStageBox(stage, photoModifier) },
            modifier = Modifier
                .safeDrawingPadding()
                .padding(MinkaSpacing.s16),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = title,
                style = titleStyle,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            actions()
        }
    }
}

/** Bento stage with the blob photo running off its edges, the icon disc and the sticker (as in 1.02–1.04). */
@Composable
private fun PhotoStageBox(stage: PhotoStage, modifier: Modifier = Modifier) {
    val colors = stage.colors()
    Box(modifier.clip(MinkaShapes.bento).background(colors.stage)) {
        Image(
            painter = painterResource(stage.photo),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .overflowing(x = 8.dp, y = stage.photoTop, extraWidth = 60.dp, extraHeight = stage.photoOverflow)
                .clip(stage.blob),
        )
        Box(
            modifier = Modifier
                .padding(MinkaSpacing.s20)
                .size(64.dp)
                .background(colors.stage, CircleShape)
                .padding(MinkaSpacing.s4)
                .background(colors.disc, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(stage.icon, contentDescription = null, tint = colors.onDisc, modifier = Modifier.size(32.dp))
        }
        MinkaSticker(
            text = stringResource(stage.sticker),
            tone = stage.stickerTone,
            rotation = stage.stickerRotation,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = MinkaSpacing.s20, bottom = stage.stickerBottom),
        )
    }
}

internal enum class StageAccent { Sky, Coral }

private data class StageColors(val stage: Color, val disc: Color, val onDisc: Color)

@Composable
private fun PhotoStage.colors(): StageColors {
    val minka = MinkaTheme.colors
    return when (accent) {
        StageAccent.Sky -> StageColors(minka.skyContainer, minka.sky, minka.onSky)
        StageAccent.Coral -> StageColors(minka.coralContainer, minka.coral, minka.onCoral)
    }
}

internal data class PhotoStage(
    @DrawableRes val photo: Int,
    val blob: Shape,
    val photoTop: Dp,
    /** How far the photo runs past the stage bottom (Figma photo height − stage height + top). */
    val photoOverflow: Dp,
    val icon: ImageVector,
    val accent: StageAccent,
    @StringRes val sticker: Int,
    val stickerTone: MinkaStickerTone,
    val stickerRotation: Float,
    val stickerBottom: Dp,
)
