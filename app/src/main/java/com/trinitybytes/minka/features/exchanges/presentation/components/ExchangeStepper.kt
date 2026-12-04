package com.trinitybytes.minka.features.exchanges.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.trinitybytes.minka.R
import com.trinitybytes.minka.core.designsystem.theme.MinkaSpacing

/** From 150 % text the four labels no longer fit their columns: the stepper becomes one line (E3). */
const val StepperCompactFontScale = 1.5f

/**
 * Figma Exchange stepper (`516:332`): done steps carry a check, the current one a ring and a semibold label,
 * upcoming ones an outlined dot (all indicators ≥3:1 on the surface). At large font scale it reads
 * "Paso 2 de 4 · Coordinación", as it does when [compact] (a thread short of height). TalkBack gets one description for the whole stepper ("Paso 2 de 4: Coordinación").
 */
@Composable
fun ExchangeStepper(state: StepperState, modifier: Modifier = Modifier, compact: Boolean = false) {
    val steps = ExchangeStep.entries
    val position = state.current.ordinal + 1
    val currentLabel = stringResource(state.current.labelRes)
    val description = if (state.allDone) {
        stringResource(R.string.exchange_steps_done, steps.size)
    } else {
        stringResource(R.string.exchange_step_description, position, steps.size, currentLabel)
    }
    val semantics = Modifier.clearAndSetSemantics { contentDescription = description }
    if (compact || LocalDensity.current.fontScale >= StepperCompactFontScale) {
        // The single line already says it all, so TalkBack reads the text itself.
        Text(
            text = if (state.allDone) description else {
                stringResource(R.string.exchange_step_compact, position, steps.size, currentLabel)
            },
            modifier = modifier,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        return
    }
    Row(modifier.fillMaxWidth().then(semantics)) {
        steps.forEach { step ->
            val done = state.allDone || step.ordinal < state.current.ordinal
            val current = !state.allDone && step == state.current
            StepColumn(
                label = stringResource(step.labelRes),
                done = done,
                current = current,
                leadingLine = step.ordinal > 0,
                leadingFilled = state.allDone || step.ordinal <= state.current.ordinal,
                trailingLine = step.ordinal < steps.lastIndex,
                trailingFilled = done,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun StepColumn(
    label: String,
    done: Boolean,
    current: Boolean,
    leadingLine: Boolean,
    leadingFilled: Boolean,
    trailingLine: Boolean,
    trailingFilled: Boolean,
    modifier: Modifier,
) {
    Column(
        modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MinkaSpacing.s4),
        ) {
            Connector(visible = leadingLine, filled = leadingFilled, modifier = Modifier.weight(1f))
            Indicator(done = done, current = current)
            Connector(visible = trailingLine, filled = trailingFilled, modifier = Modifier.weight(1f))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (current) FontWeight.SemiBold else null,
            color = if (current) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun Connector(visible: Boolean, filled: Boolean, modifier: Modifier) {
    val color = if (filled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
    Box(modifier.height(2.dp).then(if (visible) Modifier.background(color) else Modifier))
}

@Composable
private fun Indicator(done: Boolean, current: Boolean) {
    val primary = MaterialTheme.colorScheme.primary
    when {
        done -> Box(Modifier.size(16.dp).background(primary, CircleShape), contentAlignment = Alignment.Center) {
            Icon(
                Icons.Rounded.Check,
                contentDescription = null,
                modifier = Modifier.size(12.dp),
                tint = MaterialTheme.colorScheme.onPrimary,
            )
        }
        current -> Box(Modifier.size(16.dp).border(2.dp, primary, CircleShape), contentAlignment = Alignment.Center) {
            Box(Modifier.size(6.dp).background(primary, CircleShape))
        }
        else -> Box(Modifier.size(16.dp).border(1.5.dp, MaterialTheme.colorScheme.outline, CircleShape))
    }
}
