package com.trinitybytes.minka.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.navigation3.rememberListDetailSceneStrategy
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.scene.Scene
import androidx.navigation3.scene.SceneDecoratorStrategy
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import androidx.navigation3.ui.NavDisplay
import com.trinitybytes.minka.R
import com.trinitybytes.minka.core.designsystem.component.MinkaAdaptiveBox
import com.trinitybytes.minka.core.designsystem.component.MinkaNavigationBar
import com.trinitybytes.minka.core.designsystem.component.MinkaNavigationItem
import com.trinitybytes.minka.core.designsystem.component.MinkaNavigationRail
import com.trinitybytes.minka.core.designsystem.component.isExpandedWidth
import com.trinitybytes.minka.core.designsystem.motion.LocalMinkaSharedScope
import com.trinitybytes.minka.core.designsystem.motion.LocalReducedMotion
import com.trinitybytes.minka.core.designsystem.motion.MinkaSharedScope
import com.trinitybytes.minka.core.designsystem.motion.minkaEffectsSpec
import com.trinitybytes.minka.core.designsystem.motion.rememberNavTransitions
import com.trinitybytes.minka.features.exchanges.presentation.ExchangeThreadRoute
import com.trinitybytes.minka.features.exchanges.presentation.exchangesEntries
import com.trinitybytes.minka.features.items.presentation.detail.ListingDetailRoute
import com.trinitybytes.minka.features.items.presentation.detail.detailEntries
import com.trinitybytes.minka.features.items.presentation.home.homeEntries
import com.trinitybytes.minka.features.items.presentation.search.searchEntries
import com.trinitybytes.minka.features.profile.presentation.profileEntries
import kotlinx.serialization.Serializable

@Serializable
data object HomeTab : NavKey

@Serializable
data object SearchTab : NavKey

/** Intercambios (Figma 6.04–6.06): the list of the viewer's exchanges. */
@Serializable
data object ExchangesTab : NavKey

/** Monotonically increasing request, consumed by the future Buscar search field. */
val LocalSearchFocusRequest = staticCompositionLocalOf { 0 }

/** True when the shell shows the navigation rail (expanded width), so screens can lay out their wide variant. */
internal val LocalShellExpanded = staticCompositionLocalOf { false }

/** The listing whose detail is on the selected tab's stack, so a list pane can mark it; null when none is open. */
internal val LocalOpenListingId = staticCompositionLocalOf<String?> { null }

/**
 * True when a detail entry shows beside its list pane: Buscar and Intercambios at expanded widths. A detail
 * pane draws no back arrow (system back still pops it).
 */
internal val LocalDetailInPane = staticCompositionLocalOf { false }

/** The exchange whose thread is open beside the Intercambios list, so the list can mark it; null when none. */
internal val LocalOpenExchangeId = staticCompositionLocalOf<String?> { null }

@Serializable
data object ProfileTab : NavKey

internal fun <T> selectTab(current: T, selected: T, stacks: Map<T, MutableList<T>>): T {
    if (selected == current) {
        val stack = stacks.getValue(selected)
        while (stack.size > 1) {
            stack.removeAt(stack.lastIndex)
        }
    }
    return selected
}

/** How the Publicar action shows on compact widths. */
internal enum class PublishAction { Hidden, Collapsed, Extended }

/** The bottom chrome of the shell for the current screen. */
internal data class ShellChrome(val showNavigationBar: Boolean, val publish: PublishAction)

/**
 * Figma flows 04 and 11 draw pushed screens (detail, owner profile, Mis publicaciones) full screen, without the
 * navigation bar or the Publicar action; only tab roots show the bar. The action is drawn on Inicio only (2.02 to
 * 2.04: extended, collapsed once the feed scrolls); Buscar and Perfil roots (3.01, 11.01) have none. The expanded
 * shell keeps the rail, which carries the action itself.
 */
internal fun shellChrome(isRoot: Boolean, homeRoot: Boolean, homeScrolled: Boolean, expanded: Boolean): ShellChrome =
    when {
        expanded || !isRoot -> ShellChrome(showNavigationBar = false, publish = PublishAction.Hidden)
        !homeRoot -> ShellChrome(showNavigationBar = true, publish = PublishAction.Hidden)
        homeScrolled -> ShellChrome(showNavigationBar = true, publish = PublishAction.Collapsed)
        else -> ShellChrome(showNavigationBar = true, publish = PublishAction.Extended)
    }

private enum class Tab(val root: NavKey, val label: Int, val icon: ImageVector) {
    Home(HomeTab, R.string.nav_home, Icons.Rounded.Home),
    Search(SearchTab, R.string.nav_search, Icons.Rounded.Search),
    Exchanges(ExchangesTab, R.string.nav_exchanges, Icons.Rounded.SwapHoriz),
    Profile(ProfileTab, R.string.nav_profile, Icons.Rounded.Person),
}

/**
 * Signed-in navigation keeps a saveable back stack per tab. Reselecting the active tab pops it
 * to its root; switching tabs preserves each stack. All stacks stay decorated, including inactive
 * ones, so their saveable entry state and ViewModel stores are retained while another tab is shown.
 *
 * [tabEntries] replaces the feature screens of every tab; tests pass plain stand-ins so the shell can be
 * composed without Hilt. [exchangesBadge] is the number of exchanges that need the viewer (D7): an M3 badge on
 * the Intercambios destination of the bar and the rail.
 */
@OptIn(ExperimentalMaterial3AdaptiveApi::class, ExperimentalSharedTransitionApi::class)
@Composable
fun MinkaShell(
    onPublish: () -> Unit = {},
    tabEntries: (EntryProviderScope<NavKey>.(ShellNavigator) -> Unit)? = null,
    onResumeDraft: (String) -> Unit = {},
    exchangesBadge: Int = 0,
    openListing: OpenListingEvent? = null,
) {
    var selected by rememberSaveable { mutableStateOf(Tab.Home) }
    var searchFocusRequest by rememberSaveable { mutableIntStateOf(0) }
    var homeScrolled by rememberSaveable { mutableStateOf(false) }
    val home = rememberNavBackStack(HomeTab)
    val search = rememberNavBackStack(SearchTab)
    val exchanges = rememberNavBackStack(ExchangesTab)
    val profile = rememberNavBackStack(ProfileTab)
    var exchangesRequest by rememberSaveable(stateSaver = ExchangesRequestSaver) {
        mutableStateOf<ExchangesRequestEvent?>(null)
    }
    val stacks = mapOf<NavKey, MutableList<NavKey>>(
        HomeTab to home,
        SearchTab to search,
        ExchangesTab to exchanges,
        ProfileTab to profile,
    )
    val navigator = object : ShellNavigator {
        override fun open(key: NavKey) {
            pushOnce(stacks.getValue(selected.root), key)
        }

        override fun back() {
            val stack = stacks.getValue(selected.root)
            if (stack.size > 1) stack.removeAt(stack.lastIndex) else selected = Tab.Home
        }

        override fun openSearch() {
            searchFocusRequest++
            selected = Tab.Search
        }

        override fun publish(draftId: String?) {
            if (draftId == null) onPublish() else onResumeDraft(draftId)
        }

        override fun replace(key: NavKey) {
            replaceTop(stacks.getValue(selected.root), key)
        }

        override fun showExchanges(request: ExchangesRequest?, above: NavKey?) {
            resetAbove(exchanges, above)
            if (request != null) {
                exchangesRequest = ExchangesRequestEvent((exchangesRequest?.id ?: 0) + 1, request)
            }
            selected = Tab.Exchanges
        }
    }
    // Each "Ver publicación" request opens the listing above the current tab once, also after recreation.
    var handledOpenListing by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(openListing?.id) {
        val request = openListing ?: return@LaunchedEffect
        if (request.id > handledOpenListing) {
            handledOpenListing = request.id
            navigator.open(ListingDetailRoute(request.listingId))
        }
    }
    val provider = entryProvider<NavKey> {
        if (tabEntries != null) {
            tabEntries(navigator)
        } else {
            homeEntries(navigator, onScrollChanged = { homeScrolled = it })
            searchEntries(navigator)
            detailEntries(navigator)
            exchangesEntries(navigator)
            profileEntries(navigator)
        }
    }
    val sharedDecorator = remember { sharedPhotoDecorator() }
    val homeEntries = decorated(Tab.Home, home, provider, sharedDecorator)
    val searchEntries = decorated(Tab.Search, search, provider, sharedDecorator)
    val exchangesEntries = decorated(Tab.Exchanges, exchanges, provider, sharedDecorator)
    val profileEntries = decorated(Tab.Profile, profile, provider, sharedDecorator)
    val entries = when (selected) {
        Tab.Home -> homeEntries
        Tab.Search -> searchEntries
        Tab.Exchanges -> exchangesEntries
        Tab.Profile -> profileEntries
    }
    val currentStack = stacks.getValue(selected.root)
    val back: () -> Unit = {
        if (currentStack.size > 1) {
            currentStack.removeAt(currentStack.lastIndex)
        } else {
            selected = Tab.Home
        }
    }
    val openListingId = currentStack.filterIsInstance<ListingDetailRoute>().lastOrNull()?.listingId
    val openExchangeId = exchanges.filterIsInstance<ExchangeThreadRoute>().lastOrNull()?.exchangeId
    BackHandler(enabled = currentStack.size > 1 || selected != Tab.Home, onBack = back)
    val items = Tab.entries.map { tab ->
        MinkaNavigationItem(
            label = stringResource(tab.label),
            icon = tab.icon,
            selected = selected == tab,
            onClick = {
                selectTab(selected.root, tab.root, stacks)
                selected = tab
            },
            badgeCount = if (tab == Tab.Exchanges) exchangesBadge else 0,
        )
    }
    MinkaAdaptiveBox(Modifier.fillMaxSize()) {
        val expanded = isExpandedWidth
        Row(Modifier.fillMaxSize()) {
            if (expanded) {
                MinkaNavigationRail(items = items, header = { PublishFab(onPublish) })
            }
            val targetChrome = shellChrome(
                isRoot = currentStack.size <= 1,
                homeRoot = selected == Tab.Home,
                homeScrolled = homeScrolled,
                expanded = expanded,
            )
            val targetKey = entries.last().contentKey
            var settledKey by remember { mutableStateOf<Any?>(targetKey) }
            var sharedPhotoActive by remember { mutableStateOf(false) }
            val reporter = remember {
                val report: (Any, Boolean) -> Unit = { key, settled ->
                    if (settled) settledKey = key else if (settledKey == key) settledKey = null
                }
                SceneDecoratorStrategy<NavKey> { scene -> ReportingScene(scene, report) }
            }
            val reduced = LocalReducedMotion.current
            // Latch only returning slots. A new stack target invalidates the old scene's signal immediately,
            // and keeping the bar out until settlement also keeps its padding off the departing scene.
            val canReveal = reduced || (settledKey == targetKey && !sharedPhotoActive)
            var shownChrome by remember { mutableStateOf(targetChrome) }
            val chrome = ShellChrome(
                showNavigationBar = targetChrome.showNavigationBar && (canReveal || shownChrome.showNavigationBar),
                publish = if (canReveal || shownChrome.publish != PublishAction.Hidden) {
                    targetChrome.publish
                } else {
                    PublishAction.Hidden
                },
            )
            SideEffect { shownChrome = chrome }
            Scaffold(
                bottomBar = {
                    AnimatedVisibility(
                        visible = chrome.showNavigationBar,
                        enter = fadeIn(minkaEffectsSpec()),
                        exit = ExitTransition.None,
                    ) { MinkaNavigationBar(items) }
                },
                floatingActionButton = {
                    AnimatedVisibility(
                        visible = chrome.publish != PublishAction.Hidden,
                        enter = fadeIn(minkaEffectsSpec()),
                        exit = ExitTransition.None,
                    ) {
                        PublishFab(onPublish, extended = chrome.publish == PublishAction.Extended)
                    }
                },
            ) { padding ->
                CompositionLocalProvider(
                    LocalSearchFocusRequest provides searchFocusRequest,
                    LocalShellExpanded provides expanded,
                    LocalOpenListingId provides openListingId,
                    LocalDetailInPane provides (expanded && selected in PaneTabs),
                    LocalOpenExchangeId provides openExchangeId.takeIf { expanded },
                    LocalExchangesRequest provides exchangesRequest,
                ) {
                    val transitions = rememberNavTransitions<NavKey>(
                        panes = expanded && selected in PaneTabs,
                        isTabSwitch = ::tabSwitch,
                    )
                    // Hosts the shared listing photo (compact only: the decorator hands out no scope in panes).
                    SharedTransitionLayout(
                        // Consumed, so a screen that pads for the system bars or the keyboard itself does not
                        // add the bars the scaffold already kept clear (the gap above the keyboard in 7.01).
                        modifier = Modifier.padding(padding).consumeWindowInsets(padding),
                    ) {
                        val photoActive = isTransitionActive
                        SideEffect { sharedPhotoActive = photoActive }
                        CompositionLocalProvider(LocalShellSharedTransition provides this) {
                            NavDisplay(
                                entries = entries,
                                onBack = back,
                                sceneStrategies = listOf(rememberListDetailSceneStrategy<NavKey>()),
                                sceneDecoratorStrategies = listOf(reporter),
                                sharedTransitionScope = this@SharedTransitionLayout,
                                transitionSpec = transitions.transition,
                                popTransitionSpec = transitions.popTransition,
                                predictivePopTransitionSpec = transitions.predictivePopTransition,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Tabs whose root is a list pane, so their detail entries show beside it at expanded widths. */
private val PaneTabs = setOf(Tab.Search, Tab.Exchanges)

internal const val ShellTabMetadata = "minka.shell.tab"

/** Metadata survives NavDisplay's entry decorators, unlike NavEntry reference identity. */
internal fun tabSwitch(initial: Scene<*>, target: Scene<*>): Boolean {
    val from = initial.entries.lastOrNull()?.metadata?.get(ShellTabMetadata)
    val to = target.entries.lastOrNull()?.metadata?.get(ShellTabMetadata)
    return from != null && to != null && from != to
}

/** Observe the scene, not an entry lifecycle: NavDisplay keeps its scenes STARTED during transitions. */
private data class ReportingScene(
    val scene: Scene<NavKey>,
    val report: (Any, Boolean) -> Unit,
) : Scene<NavKey> by scene {
    // Preserve NavDisplay's distinction between equal keys from different scene strategies.
    override val key: Any = scene::class to scene.key

    override val content: @Composable () -> Unit = {
        val lifecycle = LocalLifecycleOwner.current.lifecycle
        val entryKey = entries.last().contentKey
        DisposableEffect(lifecycle, entryKey) {
            val observer = LifecycleEventObserver { _, _ ->
                report(entryKey, lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
            }
            lifecycle.addObserver(observer)
            onDispose {
                lifecycle.removeObserver(observer)
                report(entryKey, false)
            }
        }
        scene.content()
    }
}

/** The shell's [SharedTransitionScope], for [sharedPhotoDecorator]; null outside the shell. */
private val LocalShellSharedTransition = compositionLocalOf<SharedTransitionScope?> { null }

/**
 * Gives every entry the scope its listing photo needs for a shared element ([LocalMinkaSharedScope]): the shell's
 * transition layout plus the entry's own animated-content scope. Expanded layouts get none, so panes never share
 * elements (the photo shared element is for compact widths only).
 */
@OptIn(ExperimentalSharedTransitionApi::class)
private fun sharedPhotoDecorator(): NavEntryDecorator<NavKey> = NavEntryDecorator { entry ->
    val transition = LocalShellSharedTransition.current
    val visibility = LocalNavAnimatedContentScope.current
    val scope = if (transition == null || LocalShellExpanded.current || LocalDetailInPane.current) {
        null
    } else {
        remember(transition, visibility) { MinkaSharedScope(transition, visibility) }
    }
    CompositionLocalProvider(LocalMinkaSharedScope provides scope) { entry.Content() }
}

@Composable
private fun decorated(
    tab: Tab,
    stack: List<NavKey>,
    provider: (NavKey) -> NavEntry<NavKey>,
    sharedDecorator: NavEntryDecorator<NavKey>,
): List<NavEntry<NavKey>> {
    val decorated = rememberDecoratedNavEntries(
        backStack = stack,
        entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            rememberViewModelStoreNavEntryDecorator(),
            sharedDecorator,
        ),
        entryProvider = provider,
    )
    return remember(tab, decorated) {
        stack.zip(decorated) { key, entry ->
            // The display needs distinct scenes even when two stacks hold exactly the same route.
            // Keep the original keys inside each stack's saveable state and ViewModel decorators.
            NavEntry(key, tab.name to entry.contentKey, entry.metadata + (ShellTabMetadata to tab)) { entry.Content() }
        }
    }
}

@Composable
private fun PublishFab(onPublish: () -> Unit, extended: Boolean = false) {
    if (extended) {
        ExtendedFloatingActionButton(
            onClick = onPublish,
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
            text = { Text(stringResource(R.string.nav_publish)) },
        )
        return
    }
    FloatingActionButton(
        onClick = onPublish,
        containerColor = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    ) {
        Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.nav_publish))
    }
}
