package com.trinitybytes.minka.features.exchanges.presentation.thread

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.SuggestionChipDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.trinitybytes.minka.R
import com.trinitybytes.minka.core.designsystem.theme.MinkaShapes
import com.trinitybytes.minka.core.designsystem.theme.MinkaSpacing
import com.trinitybytes.minka.features.exchanges.domain.ContactKind

private const val ComposerMaxLines = 5

/**
 * The composer (7.01): a 48 dp "+" that opens the templates (7.02, the only way in), the field, and send,
 * disabled while the field is empty (finding 42). With a hardware keyboard Enter sends and Shift+Enter adds a
 * new line (adaptive: chat input).
 */
@Composable
fun ChatComposer(
    draft: String,
    canSend: Boolean,
    showTemplates: Boolean,
    onDraftChange: (String) -> Unit,
    onSend: () -> Unit,
    onTemplates: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier.fillMaxWidth().padding(horizontal = MinkaSpacing.s16, vertical = MinkaSpacing.s8),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(MinkaSpacing.s8),
    ) {
        if (showTemplates) {
            FilledIconButton(
                onClick = onTemplates,
                modifier = Modifier.size(48.dp),
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = scheme.surfaceContainerHigh,
                    contentColor = scheme.onSurface,
                ),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.thread_templates))
            }
        }
        val placeholder = stringResource(R.string.thread_composer_placeholder)
        BasicTextField(
            value = draft,
            onValueChange = onDraftChange,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .semantics { contentDescription = placeholder }
                .onPreviewKeyEvent { event ->
                    val enter = event.key == Key.Enter || event.key == Key.NumPadEnter
                    if (!enter || event.isShiftPressed || event.type != KeyEventType.KeyDown) {
                        return@onPreviewKeyEvent enter && !event.isShiftPressed
                    }
                    if (event.nativeKeyEvent.repeatCount == 0 && canSend) onSend()
                    true
                },
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = scheme.onSurface),
            cursorBrush = SolidColor(scheme.primary),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            maxLines = ComposerMaxLines,
            decorationBox = { field ->
                Box(
                    Modifier
                        .background(scheme.surfaceContainerHigh, MaterialTheme.shapes.extraLarge)
                        .padding(horizontal = MinkaSpacing.s16, vertical = MinkaSpacing.s12),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (draft.isEmpty()) {
                        Text(placeholder, style = MaterialTheme.typography.bodyLarge, color = scheme.onSurfaceVariant)
                    }
                    field()
                }
            },
        )
        FilledIconButton(
            onClick = onSend,
            enabled = canSend,
            modifier = Modifier.size(48.dp),
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = scheme.primaryContainer,
                contentColor = scheme.onPrimaryContainer,
                disabledContainerColor = scheme.surfaceContainerHigh,
                disabledContentColor = scheme.onSurfaceVariant,
            ),
        ) {
            Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = stringResource(R.string.thread_send))
        }
    }
}

/** At most two step suggestions over the composer (finding 32). */
@Composable
fun SuggestionRow(suggestions: List<ChatTemplate>, onTemplate: (ChatTemplate) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = MinkaSpacing.s16),
        horizontalArrangement = Arrangement.spacedBy(MinkaSpacing.s8),
    ) {
        suggestions.forEach { template ->
            SuggestionChip(
                onClick = { onTemplate(template) },
                label = { Text(template.title()) },
                shape = MinkaShapes.full,
                colors = SuggestionChipDefaults.suggestionChipColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                ),
            )
        }
    }
}

/** 7.07 (D12): a gentle warning over the composer; sending stays enabled. TalkBack reads it once, politely. */
@Composable
fun ContactWarning(kind: ContactKind) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = MinkaSpacing.s16)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.shapes.large)
            .padding(MinkaSpacing.s16)
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MinkaSpacing.s12),
    ) {
        Icon(Icons.Rounded.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Column {
            Text(
                stringResource(
                    if (kind == ContactKind.PHONE) R.string.thread_warning_phone else R.string.thread_warning_email,
                ),
                style = MaterialTheme.typography.titleSmall,
            )
            Text(
                stringResource(R.string.thread_warning_body),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun ChatTemplate.title(): String = when (this) {
    ChatTemplate.PROPOSE_PLACE -> stringResource(R.string.template_place)
    ChatTemplate.PROPOSE_TIME -> stringResource(R.string.template_time)
    ChatTemplate.CONFIRM_MEETING -> stringResource(R.string.template_confirm)
    ChatTemplate.CANCEL_MEETING -> stringResource(R.string.template_cancel)
    ChatTemplate.ON_MY_WAY -> stringResource(R.string.template_on_my_way)
}

@Composable
fun ChatTemplate.body(counterpart: String): String = when (this) {
    ChatTemplate.PROPOSE_PLACE -> stringResource(R.string.template_place_body)
    ChatTemplate.PROPOSE_TIME -> stringResource(R.string.template_time_body)
    ChatTemplate.CONFIRM_MEETING -> stringResource(R.string.template_confirm_body)
    ChatTemplate.CANCEL_MEETING -> stringResource(R.string.template_cancel_body, counterpart)
    ChatTemplate.ON_MY_WAY -> stringResource(R.string.template_on_my_way_body)
}

/** The ready text a template puts in the draft; null for the two that open the planner. */
@Composable
fun ChatTemplate.draftText(): String? = when (this) {
    ChatTemplate.PROPOSE_PLACE, ChatTemplate.PROPOSE_TIME -> null
    ChatTemplate.CONFIRM_MEETING -> stringResource(R.string.template_confirm_text)
    ChatTemplate.CANCEL_MEETING -> stringResource(R.string.template_cancel_text)
    ChatTemplate.ON_MY_WAY -> stringResource(R.string.template_on_my_way_text)
}
