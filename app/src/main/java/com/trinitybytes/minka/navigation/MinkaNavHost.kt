package com.trinitybytes.minka.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.trinitybytes.minka.core.designsystem.motion.NavMotion
import com.trinitybytes.minka.core.designsystem.motion.rememberNavTransitions
import com.trinitybytes.minka.features.auth.presentation.PasswordRecoveryScreen
import com.trinitybytes.minka.features.auth.presentation.RegisterScreen
import com.trinitybytes.minka.features.auth.presentation.SignInScreen
import com.trinitybytes.minka.features.auth.presentation.VerifyCodeScreen
import com.trinitybytes.minka.features.auth.presentation.VerifyCodeViewModel
import com.trinitybytes.minka.features.exchanges.presentation.ExchangesBadgeViewModel
import com.trinitybytes.minka.features.items.presentation.publish.PublishScreen
import com.trinitybytes.minka.features.onboarding.domain.SetupStep
import com.trinitybytes.minka.features.onboarding.presentation.AllSetScreen
import com.trinitybytes.minka.features.onboarding.presentation.DistrictScreen
import com.trinitybytes.minka.features.onboarding.presentation.InterestsScreen
import com.trinitybytes.minka.features.onboarding.presentation.NotificationsScreen
import com.trinitybytes.minka.features.onboarding.presentation.SplashDestination
import com.trinitybytes.minka.features.onboarding.presentation.SplashUiState
import com.trinitybytes.minka.features.onboarding.presentation.WelcomeScreen
import kotlinx.serialization.Serializable

/** Invisible first route, under the system splash until launch is resolved (Figma 1.01). */
@Serializable
data object SplashRoute : NavKey

@Serializable
data object WelcomeRoute : NavKey

/** Sign-in (Figma 1.05–1.09); [withGoogle] opens the Google account picker right away. */
@Serializable
data class SignInRoute(val withGoogle: Boolean = false) : NavKey

/** Password recovery (Figma 1.10–1.11). */
@Serializable
data object PasswordRecoveryRoute : NavKey

/** Registration data (Figma 1.12–1.13). */
@Serializable
data object RegisterRoute : NavKey

/**
 * Code verification (Figma 1.14–1.15) for [challengeId]. Its fields are passed to the
 * ViewModel and populate the keys it reads from SavedStateHandle.
 */
@Serializable
data class VerifyCodeRoute(
    val challengeId: String,
    val destination: String,
    val attemptsLeft: Int,
    val resendAfterSeconds: Int,
) : NavKey

/** Profile setup, district (Figma 1.16–1.18). */
@Serializable
data object DistrictRoute : NavKey

/** Profile setup, interests (Figma 1.19). */
@Serializable
data object InterestsRoute : NavKey

/** Profile setup, notifications (Figma 1.20). */
@Serializable
data object NotificationsRoute : NavKey

/** Profile setup, "Todo listo" (Figma 1.21). */
@Serializable
data object AllSetRoute : NavKey

@Serializable
data object HomeRoute : NavKey

/** Publicar (Figma 5.01–5.11), full screen; with [draftId] it resumes that draft (audit P1). */
@Serializable
data class PublishRoute(val draftId: String? = null) : NavKey

/**
 * Composed from the first frame so the Nav3 back stack restores after process death. [SplashRoute]
 * stays invisible beneath the system splash, resolves [launch], then replaces itself with the
 * resolved destination. User navigation taps use `dropUnlessResumed` to drop repeated actions
 * during a transition, avoiding duplicate pushes or double back navigation.
 */
@Composable
fun MinkaNavHost(launch: SplashUiState) {
    val stack = rememberNavBackStack(SplashRoute)
    var openListing by rememberSaveable(stateSaver = OpenListingEventSaver) { mutableStateOf<OpenListingEvent?>(null) }
    // Push and pop for the auth and setup flows; screens that ask for it (Welcome, Verify, Todo listo, Inicio,
    // Publicar) override the relation through their entry metadata.
    val transitions = rememberNavTransitions<NavKey>()
    NavDisplay(
        backStack = stack,
        onBack = { stack.pop() },
        transitionSpec = transitions.transition,
        popTransitionSpec = transitions.popTransition,
        predictivePopTransitionSpec = transitions.predictivePopTransition,
        entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            rememberViewModelStoreNavEntryDecorator(),
        ),
        entryProvider = entryProvider {
            entry<SplashRoute> {
                LaunchedEffect(launch) {
                    if (launch is SplashUiState.Ready && stack.lastOrNull() == SplashRoute) {
                        stack.replaceAll(launch.destination.startRoute())
                    }
                }
            }
            // First screen after the splash: nothing to travel from, so it fades in.
            entry<WelcomeRoute>(metadata = NavMotion.completion()) {
                WelcomeScreen(
                    onCreateAccount = dropUnlessResumed { stack.add(RegisterRoute) },
                    onSignIn = dropUnlessResumed { stack.add(SignInRoute()) },
                    onContinueWithGoogle = dropUnlessResumed { stack.add(SignInRoute(true)) },
                )
            }
            authEntries(stack)
            setupEntries(stack)
            // These callbacks run outside any entry, where dropUnlessResumed sees the activity
            // lifecycle; the stack guards drop the second tap instead.
            shellEntries(
                onPublish = { if (stack.lastOrNull() !is PublishRoute) pushOnce(stack, PublishRoute()) },
                onResumeDraft = { draftId ->
                    if (stack.lastOrNull() !is PublishRoute) pushOnce(stack, PublishRoute(draftId))
                },
                onClose = { popIf(stack) { it is PublishRoute } },
                onViewListing = { listingId ->
                    openListing = OpenListingEvent(listingId)
                    popIf(stack) { it is PublishRoute }
                },
                openListing = openListing,
                onOpenListingHandled = { openListing = null },
            )
        },
    )
}

private fun NavBackStack<NavKey>.replaceAll(route: NavKey) {
    clear()
    add(route)
}

private fun EntryProviderScope<NavKey>.authEntries(stack: NavBackStack<NavKey>) {
    entry<SignInRoute> { key ->
        SignInScreen(
            withGoogle = key.withGoogle,
            onBack = stack.dropBack(),
            onSignedIn = { stack.replaceAll(it?.route() ?: HomeRoute) },
            onRecoverPassword = dropUnlessResumed { stack.add(PasswordRecoveryRoute) },
            onRegister = dropUnlessResumed { stack.add(RegisterRoute) },
        )
    }
    entry<PasswordRecoveryRoute> {
        PasswordRecoveryScreen(onBack = stack.dropBack())
    }
    entry<RegisterRoute> {
        RegisterScreen(
            onBack = stack.dropBack(),
            onCodeSent = { challenge ->
                stack.add(
                    VerifyCodeRoute(
                        challengeId = challenge.id,
                        destination = challenge.destination,
                        attemptsLeft = challenge.attemptsLeft,
                        resendAfterSeconds = challenge.resendAfterSeconds,
                    ),
                )
            },
        )
    }
    entry<VerifyCodeRoute>(metadata = NavMotion.completion()) { key ->
        val viewModel = hiltViewModel<VerifyCodeViewModel, VerifyCodeViewModel.Factory>(
            creationCallback = { it.create(key) },
        )
        VerifyCodeScreen(
            onBack = stack.dropBack(),
            onVerified = { stack.replaceAll(DistrictRoute) },
            onContactSupport = {},
            viewModel = viewModel,
        )
    }
}

/** The setup screens move along [SetupStep.next]; Back pops, or at a root (a resumed setup) goes to the step before. */
private fun EntryProviderScope<NavKey>.setupEntries(stack: NavBackStack<NavKey>) {
    entry<DistrictRoute> {
        DistrictScreen(
            onBack = if (stack.size > 1) stack.dropBack() else null,
            onChosen = { SetupStep.District.next()?.let { stack.add(it.route()) } },
        )
    }
    entry<InterestsRoute> {
        InterestsScreen(
            onBack = dropUnlessResumed {
                if (stack.size > 1) stack.pop() else SetupStep.Interests.previous()?.let { stack.replaceAll(it.route()) }
            },
            onDone = { stack.advanceFrom(SetupStep.Interests) },
        )
    }
    entry<NotificationsRoute> {
        NotificationsScreen(onDone = { stack.advanceFrom(SetupStep.Notifications) })
    }
    entry<AllSetRoute>(metadata = NavMotion.completion()) {
        AllSetScreen(onGoHome = { stack.advanceFrom(SetupStep.AllSet) })
    }
}

/** Replaces the stack with the step after [step]; "Todo listo" opens Inicio with nothing behind. */
private fun NavBackStack<NavKey>.advanceFrom(step: SetupStep) = replaceAll(step.next()?.route() ?: HomeRoute)

private fun EntryProviderScope<NavKey>.shellEntries(
    onPublish: () -> Unit,
    onResumeDraft: (String) -> Unit,
    onClose: () -> Unit,
    onViewListing: (String) -> Unit,
    openListing: OpenListingEvent?,
    onOpenListingHandled: () -> Unit,
) {
    entry<HomeRoute>(metadata = NavMotion.completion()) {
        val badge = hiltViewModel<ExchangesBadgeViewModel>()
        val count by badge.count.collectAsStateWithLifecycle()
        MinkaShell(
            onPublish = onPublish,
            onResumeDraft = onResumeDraft,
            exchangesBadge = count,
            openListing = openListing,
            onOpenListingHandled = onOpenListingHandled,
        )
    }
    publishEntries(onClose, onViewListing)
}

/** "Ver publicación" (5.10) closes Publicar and opens the new listing's detail in the shell. */
private fun EntryProviderScope<NavKey>.publishEntries(onClose: () -> Unit, onViewListing: (String) -> Unit) {
    entry<PublishRoute>(metadata = NavMotion.modal()) { key ->
        PublishScreen(route = key, onClose = onClose, onViewListing = onViewListing)
    }
}

/** The route the app starts at for a launch [SplashDestination]. */
fun SplashDestination.startRoute(): NavKey = when (this) {
    SplashDestination.Home -> HomeRoute
    SplashDestination.Welcome -> WelcomeRoute
    is SplashDestination.Setup -> step.route()
}

private fun SetupStep.route(): NavKey = when (this) {
    SetupStep.District -> DistrictRoute
    SetupStep.Interests -> InterestsRoute
    SetupStep.Notifications -> NotificationsRoute
    SetupStep.AllSet -> AllSetRoute
}
