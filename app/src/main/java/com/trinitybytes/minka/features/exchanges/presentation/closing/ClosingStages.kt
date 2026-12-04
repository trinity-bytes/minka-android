package com.trinitybytes.minka.features.exchanges.presentation.closing

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.trinitybytes.minka.R
import com.trinitybytes.minka.core.designsystem.component.FormMaxWidth
import com.trinitybytes.minka.core.designsystem.component.MinkaBottomSheet
import com.trinitybytes.minka.core.designsystem.component.MinkaButton
import com.trinitybytes.minka.core.designsystem.component.MinkaButtonSize
import com.trinitybytes.minka.core.designsystem.component.MinkaButtonStyle
import com.trinitybytes.minka.core.designsystem.component.MinkaCodeInput
import com.trinitybytes.minka.core.designsystem.component.MinkaLoadingIndicator
import com.trinitybytes.minka.core.designsystem.motion.LocalReducedMotion
import com.trinitybytes.minka.core.designsystem.motion.MinkaMotion
import com.trinitybytes.minka.core.designsystem.theme.MinkaElevation
import com.trinitybytes.minka.core.designsystem.theme.MinkaSpacing
import com.trinitybytes.minka.core.designsystem.theme.MinkaTheme
import com.trinitybytes.minka.core.designsystem.theme.minkaShadow
import com.trinitybytes.minka.features.exchanges.domain.ClosingCodes
import com.trinitybytes.minka.features.exchanges.domain.Exchange

/** E5: codes in Inter with tabular figures and a slashed zero, so K/R, 8/B and 2/Z never blur. */
private val CodeStyle: TextStyle
    @Composable get() = MaterialTheme.typography.titleMedium.copy(
        fontSize = 24.sp,
        lineHeight = 32.sp,
        letterSpacing = 1.sp,
        fontFeatureSettings = "tnum, zero",
    )

/** 6.12: the code and its QR, centered, never stretched; the window is bright while it shows. */
@Composable
internal fun ShowCode(state: ClosingUiState, name: String, actions: ClosingActions) {
    KeepScreenBright()
    Page(
        onBack = actions.onBack,
        bottom = {
            Row(
                Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MinkaSpacing.s12),
            ) {
                MinkaLoadingIndicator(Modifier.size(32.dp))
                Text(
                    stringResource(R.string.closing_waiting_scan, name),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            MinkaButton(
                stringResource(R.string.closing_scan_instead),
                onClick = actions.onScanInstead,
                style = MinkaButtonStyle.Text,
                leadingIcon = Icons.Rounded.QrCodeScanner,
            )
        },
    ) {
        Title(stringResource(R.string.closing_show_title))
        Spacer(Modifier.size(MinkaSpacing.s16))
        Body(stringResource(R.string.closing_show_body, name), center = true)
        Spacer(Modifier.size(MinkaSpacing.s32))
        val code = state.code
        // The code is revealed once, when it arrives while the page is open (fade and scale from 0.96).
        // A code already there when the page opens rides on the page's own fade-through.
        val reveal = rememberRevealProgress(ready = code != null)
        val revealed = Modifier.graphicsLayer {
            val p = reveal.value
            alpha = p
            scaleX = RevealStartScale + (1f - RevealStartScale) * p
            scaleY = scaleX
        }
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MinkaTheme.colors.raised,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        ) {
            Column(
                Modifier.padding(MinkaSpacing.s24),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(MinkaSpacing.s16),
            ) {
                Box(Modifier.size(QrSize), contentAlignment = Alignment.Center) {
                    if (code == null && state.codeFailed) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(MinkaSpacing.s8),
                        ) {
                            Text(
                                stringResource(R.string.exchanges_action_failed),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                            MinkaButton(
                                stringResource(R.string.closing_retry),
                                onClick = actions.onRetryLoad,
                                style = MinkaButtonStyle.Text,
                            )
                        }
                    } else if (code == null) {
                        MinkaLoadingIndicator()
                    } else {
                        QrCode(
                            code.payload,
                            stringResource(R.string.closing_qr_description),
                            MaterialTheme.colorScheme.onSurface,
                            Modifier.size(QrSize).then(revealed),
                        )
                    }
                }
                Text(
                    code?.code ?: ClosingCodes.EXAMPLE,
                    modifier = if (code != null) revealed else Modifier,
                    style = CodeStyle,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

private val QrSize = 200.dp
private const val RevealStartScale = 0.96f

/**
 * 0 -> 1 once when [ready] turns true while composed; already 1 when it starts ready or motion is reduced.
 * Read it inside `graphicsLayer`, so the reveal never recomposes or relayouts.
 */
@Composable
private fun rememberRevealProgress(ready: Boolean): Animatable<Float, AnimationVector1D> {
    val reduced = LocalReducedMotion.current
    val progress = remember { Animatable(if (ready || reduced) 1f else 0f) }
    LaunchedEffect(ready, reduced) {
        if (reduced) {
            progress.snapTo(1f)
        } else if (ready && progress.value < 1f) {
            progress.animateTo(1f, tween(MinkaMotion.EnterMs, easing = MinkaMotion.EaseOut))
        }
    }
    return progress
}

/** The page under the system scanner (6.41): it opens by itself, and comes back here when closed. */
@Composable
internal fun ScanBase(name: String, actions: ClosingActions) {
    Page(
        onBack = actions.onBack,
        bottom = {
            MinkaButton(
                stringResource(R.string.closing_scan_open),
                onClick = actions.onScan,
                modifier = Modifier.fillMaxWidth(),
                leadingIcon = Icons.Rounded.QrCodeScanner,
                size = MinkaButtonSize.Large,
            )
            MinkaButton(stringResource(R.string.close_type), onClick = actions.onTypeInstead, style = MinkaButtonStyle.Text)
        },
    ) {
        Title(stringResource(R.string.closing_scan_title, name))
        Spacer(Modifier.size(MinkaSpacing.s16))
        Body(stringResource(R.string.closing_scan_body, name))
        Spacer(Modifier.size(MinkaSpacing.s32))
        Hero(Icons.Rounded.QrCodeScanner, MinkaTheme.colors.mint, MaterialTheme.colorScheme.primary)
    }
}

/** 6.14 and 6.43: the fixed prefix is shown, only the four variable characters are typed (finding 16). */
@Composable
internal fun TypeBase(state: ClosingUiState, name: String, actions: ClosingActions) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    Page(
        onBack = actions.onBack,
        bottom = {
            MinkaButton(
                stringResource(R.string.closing_continue),
                onClick = actions.onSubmitTyped,
                modifier = Modifier.fillMaxWidth(),
                size = MinkaButtonSize.Large,
            )
        },
    ) {
        Title(stringResource(R.string.closing_type_title))
        Spacer(Modifier.size(MinkaSpacing.s16))
        Body(stringResource(R.string.closing_type_body, name))
        Spacer(Modifier.size(MinkaSpacing.s24))
        val label = stringResource(R.string.closing_type_label, name)
        Text(label, style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.size(MinkaSpacing.s8))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MinkaSpacing.s8)) {
            Text(ClosingCodes.PREFIX, style = CodeStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
            // The field keeps its own text so fast typing never races the ViewModel's state round trip.
            var typed by rememberSaveable { mutableStateOf(state.typed) }
            MinkaCodeInput(
                value = typed,
                onValueChange = {
                    typed = cleanTypedCode(it)
                    actions.onTypedChange(typed)
                },
                length = ClosingCodes.LENGTH,
                label = label,
                modifier = Modifier.weight(1f).focusRequester(focus),
                isError = state.typedError,
                onDone = actions.onSubmitTyped,
                accept = Char::isLetterOrDigit,
                keyboardType = KeyboardType.Ascii,
                textStyle = CodeStyle,
            )
        }
        Spacer(Modifier.size(MinkaSpacing.s8))
        val error = when {
            !state.typedError -> null
            state.typed.length < ClosingCodes.LENGTH -> stringResource(R.string.closing_type_incomplete)
            else -> stringResource(R.string.closing_type_error, name)
        }
        Text(
            error ?: stringResource(R.string.closing_type_example, ClosingCodes.EXAMPLE),
            modifier = Modifier.semantics { if (error != null) liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.bodySmall,
            color = if (error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** One action of a closing prompt; the first is filled, the second a text button. */
internal class PromptAction(val text: String, val onClick: () -> Unit, val loading: Boolean = false)

/**
 * The closing prompts (6.13, 6.42, 6.44): a bottom sheet on compact windows with the actions stacked, a centered
 * dialog on expanded ones (Figma `528:10585`) with them side by side, the text button first as M3 dialogs ask.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ClosingPrompt(
    title: String,
    onDismiss: () -> Unit,
    dialog: Boolean,
    primary: PromptAction?,
    secondary: PromptAction,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (!dialog) {
        MinkaBottomSheet(title = title, onDismiss = onDismiss) {
            content()
            if (primary != null) {
                MinkaButton(
                    primary.text,
                    onClick = primary.onClick,
                    modifier = Modifier.fillMaxWidth(),
                    size = MinkaButtonSize.Large,
                    loading = primary.loading,
                )
            }
            MinkaButton(
                secondary.text,
                onClick = secondary.onClick,
                modifier = Modifier.align(Alignment.CenterHorizontally),
                style = MinkaButtonStyle.Text,
            )
        }
        return
    }
    BasicAlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        ExpandedClosingPromptBody(title, primary, secondary, content)
    }
}

@Composable
internal fun ExpandedClosingPromptBody(
    title: String,
    primary: PromptAction?,
    secondary: PromptAction,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = MaterialTheme.shapes.extraLarge
    Surface(
        modifier = Modifier
            .padding(horizontal = MinkaSpacing.s16)
            .widthIn(max = FormMaxWidth)
            .fillMaxWidth()
            .minkaShadow(MinkaElevation.modal, shape),
        shape = shape,
        color = MinkaTheme.colors.overlay,
    ) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(MinkaSpacing.s24),
            verticalArrangement = Arrangement.spacedBy(MinkaSpacing.s16),
        ) {
            Text(
                title,
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            content()
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(MinkaSpacing.s8, Alignment.End),
                verticalArrangement = Arrangement.spacedBy(MinkaSpacing.s8),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                MinkaButton(secondary.text, onClick = secondary.onClick, style = MinkaButtonStyle.Text)
                if (primary != null) {
                    MinkaButton(
                        primary.text,
                        onClick = primary.onClick,
                        size = MinkaButtonSize.Large,
                        loading = primary.loading,
                    )
                }
            }
        }
    }
}

/** 6.13: the trade summary and the double confirmation; "Todavía no" goes back to the thread (finding 24). */
@Composable
internal fun ConfirmSheet(state: ClosingUiState, exchange: Exchange, name: String, actions: ClosingActions, dialog: Boolean) {
    ClosingPrompt(
        title = stringResource(R.string.closing_confirm_title),
        onDismiss = actions.onNotYet,
        dialog = dialog,
        primary = PromptAction(stringResource(R.string.closing_confirm), actions.onConfirm, loading = state.confirming),
        secondary = PromptAction(stringResource(R.string.closing_not_yet), actions.onNotYet),
    ) {
        TradeSummary(exchange, past = false)
        if (state.counterpartConfirmed) Check(stringResource(R.string.closing_counterpart_confirmed, name))
    }
}

/** 6.44: the viewer confirmed; the prompt moves to 6.45 by itself when the other person confirms. */
@Composable
internal fun WaitingSheet(exchange: Exchange, name: String, actions: ClosingActions, dialog: Boolean) {
    ClosingPrompt(
        title = stringResource(R.string.closing_waiting_title, name),
        onDismiss = actions.onBack,
        dialog = dialog,
        primary = null,
        secondary = PromptAction(stringResource(R.string.closing_back_to_thread), actions.onBack),
    ) {
        TradeSummary(exchange, past = false)
        Check(stringResource(R.string.closing_you_confirmed))
        Row(
            Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MinkaSpacing.s8),
        ) {
            MinkaLoadingIndicator(Modifier.size(24.dp))
            Text(
                stringResource(R.string.closing_waiting_other, name),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** 6.42: the scanner read a code of another exchange. */
@Composable
internal fun OtherCodeSheet(name: String, actions: ClosingActions, dialog: Boolean) {
    ClosingPrompt(
        title = stringResource(R.string.closing_scan_other_title),
        onDismiss = actions.onTypeInstead,
        dialog = dialog,
        primary = PromptAction(stringResource(R.string.closing_scan_again), actions.onScanInstead),
        secondary = PromptAction(stringResource(R.string.close_type), actions.onTypeInstead),
    ) {
        Body(stringResource(R.string.closing_scan_other_body, name))
    }
}

@Composable
private fun Check(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MinkaSpacing.s8)) {
        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
    }
}
