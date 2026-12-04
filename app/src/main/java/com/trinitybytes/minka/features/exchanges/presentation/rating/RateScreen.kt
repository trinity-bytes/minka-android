package com.trinitybytes.minka.features.exchanges.presentation.rating

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavKey
import com.trinitybytes.minka.R
import com.trinitybytes.minka.core.designsystem.component.MinkaAvatar
import com.trinitybytes.minka.core.designsystem.component.MinkaButton
import com.trinitybytes.minka.core.designsystem.component.MinkaButtonSize
import com.trinitybytes.minka.core.designsystem.component.MinkaButtonStyle
import com.trinitybytes.minka.core.designsystem.component.MinkaFilterChip
import com.trinitybytes.minka.core.designsystem.component.MinkaLoadErrorScreen
import com.trinitybytes.minka.core.designsystem.component.MinkaLoadingIndicator
import com.trinitybytes.minka.core.designsystem.component.MinkaOfflineScreen
import com.trinitybytes.minka.core.designsystem.component.MinkaSnackbarHost
import com.trinitybytes.minka.core.designsystem.component.MinkaTextField
import com.trinitybytes.minka.core.designsystem.component.MinkaTopAppBar
import com.trinitybytes.minka.core.designsystem.component.ObserveAsEvents
import com.trinitybytes.minka.core.designsystem.motion.LocalReducedMotion
import com.trinitybytes.minka.core.designsystem.motion.minkaEffectsSpec
import com.trinitybytes.minka.core.designsystem.motion.minkaSpatialSpec
import com.trinitybytes.minka.core.designsystem.component.formColumnWidth
import com.trinitybytes.minka.core.designsystem.component.initialsOf
import com.trinitybytes.minka.core.designsystem.component.isExpandedWindow
import com.trinitybytes.minka.core.designsystem.theme.MinkaSpacing
import com.trinitybytes.minka.features.exchanges.domain.Exchange
import com.trinitybytes.minka.features.exchanges.domain.ExchangesError
import com.trinitybytes.minka.features.exchanges.domain.MAX_STARS
import com.trinitybytes.minka.features.exchanges.presentation.components.FormPanel
import com.trinitybytes.minka.features.exchanges.presentation.components.firstName
import com.trinitybytes.minka.features.exchanges.presentation.components.shortDate
import com.trinitybytes.minka.features.exchanges.presentation.components.tradeTitle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import java.time.ZoneId

/** 6.17: rate the other person of a completed exchange. */
@Serializable
data class RateRoute(val exchangeId: String) : NavKey

data class RateActions(
    val onBack: () -> Unit = {},
    val onRetry: () -> Unit = {},
    val onStars: (Int) -> Unit = {},
    val onTag: (String) -> Unit = {},
    val onComment: (String) -> Unit = {},
    val onSend: () -> Unit = {},
)

/** 6.17 with the validation of 6.46; [onSent] leads to the closed thread with "Calificación enviada" (6.47). */
@Composable
fun RateScreen(
    route: RateRoute,
    onBack: () -> Unit,
    onSent: () -> Unit,
    viewModel: RateViewModel = hiltViewModel<RateViewModel, RateViewModel.Factory>(
        creationCallback = { it.create(route.exchangeId) },
    ),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val failed = stringResource(R.string.exchanges_action_failed)
    ObserveAsEvents(viewModel.events) { event ->
        when (event) {
            RateEvent.Sent -> onSent()
            RateEvent.Failed -> scope.launch { snackbar.showSnackbar(failed) }
        }
    }
    RateContent(
        state,
        RateActions(
            onBack = onBack,
            onRetry = viewModel::load,
            onStars = viewModel::setStars,
            onTag = viewModel::toggleTag,
            onComment = viewModel::onCommentChange,
            onSend = viewModel::send,
        ),
        snackbar,
        expanded = isExpandedWindow(),
    )
}

@Composable
fun RateContent(
    state: RateUiState,
    actions: RateActions,
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
    zone: ZoneId = ZoneId.systemDefault(),
    expanded: Boolean = false,
) {
    val exchange = state.exchange
    Box(Modifier.fillMaxSize()) {
        FormPanel(expanded) {
            when {
                exchange != null -> RateForm(state, exchange, actions, zone)
                state.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { MinkaLoadingIndicator() }
                state.error == ExchangesError.Offline ->
                    MinkaOfflineScreen(onBack = actions.onBack, onRetry = actions.onRetry)
                else -> MinkaLoadErrorScreen(onBack = actions.onBack, onRetry = actions.onRetry)
            }
        }
        MinkaSnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.safeDrawing))
    }
}

@Composable
private fun RateForm(state: RateUiState, exchange: Exchange, actions: RateActions, zone: ZoneId) {
    val name = firstName(exchange.counterpart.name)
    Column(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
            .imePadding(),
    ) {
        MinkaTopAppBar(title = "", onBack = actions.onBack)
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = MinkaSpacing.s16),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(Modifier.formColumnWidth(), verticalArrangement = Arrangement.spacedBy(MinkaSpacing.s16)) {
                Text(
                    stringResource(R.string.rate_title, name),
                    modifier = Modifier.semantics { heading() },
                    style = MaterialTheme.typography.headlineMedium,
                )
                Person(exchange, zone)
                StarPicker(state.stars, actions.onStars)
                if (state.starsError) {
                    Text(
                        stringResource(R.string.rate_error),
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .semantics { liveRegion = LiveRegionMode.Polite },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                } else if (state.stars > 0) {
                    Text(
                        stringResource(starLabels[state.stars - 1]),
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(MinkaSpacing.s8),
                    verticalArrangement = Arrangement.spacedBy(MinkaSpacing.s8),
                ) {
                    RATING_TAGS.forEach { tag ->
                        MinkaFilterChip(tag, selected = tag in state.tags, onClick = { actions.onTag(tag) })
                    }
                }
                MinkaTextField(
                    value = state.comment,
                    onValueChange = actions.onComment,
                    label = stringResource(R.string.rate_comment_label),
                    placeholder = stringResource(R.string.rate_comment_hint),
                    supportingText = stringResource(R.string.rate_comment_count, state.comment.length, COMMENT_MAX),
                    singleLine = false,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                )
            }
        }
        Column(
            Modifier.fillMaxWidth().padding(MinkaSpacing.s16),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(MinkaSpacing.s4),
        ) {
            MinkaButton(
                stringResource(R.string.rate_send),
                onClick = actions.onSend,
                modifier = Modifier.formColumnWidth(),
                size = MinkaButtonSize.Large,
                loading = state.sending,
            )
            MinkaButton(stringResource(R.string.rate_later), onClick = actions.onBack, style = MinkaButtonStyle.Text)
        }
    }
}

private val starLabels = listOf(
    R.string.rate_label_1,
    R.string.rate_label_2,
    R.string.rate_label_3,
    R.string.rate_label_4,
    R.string.rate_label_5,
)

@Composable
private fun Person(exchange: Exchange, zone: ZoneId) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MinkaSpacing.s12)) {
        MinkaAvatar(initialsOf(exchange.counterpart.name))
        Column {
            Text(exchange.counterpart.name, style = MaterialTheme.typography.titleMedium)
            val day = (exchange.completedAt ?: exchange.updatedAt).atZone(zone).toLocalDate()
            Text(
                stringResource(R.string.rate_subtitle, tradeTitle(exchange), shortDate(day)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Five 48 dp stars in one selectable group; each reads "4 estrellas" and filled stars use the dark amber (E6). */
@Composable
private fun StarPicker(stars: Int, onStars: (Int) -> Unit) {
    val group = stringResource(R.string.rate_stars_group)
    Row(
        Modifier
            .fillMaxWidth()
            .selectableGroup()
            .semantics { contentDescription = group },
        horizontalArrangement = Arrangement.Center,
    ) {
        (1..MAX_STARS).forEach { value ->
            val description = pluralStringResource(R.plurals.rate_star, value, value)
            Box(
                Modifier
                    .size(56.dp)
                    .selectable(selected = value == stars, role = Role.RadioButton, onClick = { onStars(value) })
                    .semantics { contentDescription = description },
                contentAlignment = Alignment.Center,
            ) {
                Star(value = value, stars = stars)
            }
        }
    }
}

/**
 * One star. When the rating changes, the stars up to the selection pop in turn (30 ms apart, the selected one
 * biggest) and fill with a cross-fade: feedback that the tap registered. The first draw is settled; reduced
 * motion snaps.
 */
@Composable
private fun Star(value: Int, stars: Int) {
    val reduced = LocalReducedMotion.current
    val scale = remember { Animatable(1f) }
    val spec = minkaSpatialSpec<Float>(fast = true)
    val previous = remember { mutableIntStateOf(stars) }
    LaunchedEffect(stars, reduced) {
        val ratingChanged = previous.intValue != stars
        previous.intValue = stars
        if (reduced) {
            scale.snapTo(1f)
            return@LaunchedEffect
        }
        if (!ratingChanged) return@LaunchedEffect
        if (value > stars) {
            scale.animateTo(1f, spec)
            return@LaunchedEffect
        }
        delay(StarStaggerMs * (value - 1))
        scale.animateTo(if (value == stars) SelectedPop else NeighborPop, spec)
        scale.animateTo(1f, spec)
    }
    val filled = value <= stars
    Crossfade(
        targetState = filled,
        modifier = Modifier.graphicsLayer {
            scaleX = scale.value
            scaleY = scale.value
        },
        animationSpec = minkaEffectsSpec(),
        label = "star",
    ) { isFilled ->
        Icon(
            if (isFilled) Icons.Rounded.Star else Icons.Rounded.StarBorder,
            contentDescription = null,
            modifier = Modifier.size(40.dp),
            tint = if (isFilled) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outline,
        )
    }
}

private const val StarStaggerMs = 30L
private const val SelectedPop = 1.15f
private const val NeighborPop = 1.08f
