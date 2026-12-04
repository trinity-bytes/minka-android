package com.trinitybytes.minka.navigation

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.navigation3.ListDetailSceneStrategy
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.trinitybytes.minka.core.designsystem.theme.MinkaTheme
import com.trinitybytes.minka.features.exchanges.presentation.ExchangeThreadRoute
import com.trinitybytes.minka.features.exchanges.presentation.exchangesListPane
import com.trinitybytes.minka.features.items.presentation.detail.ListingDetailRoute
import kotlinx.serialization.Serializable
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The shell is composed with plain stand-ins for the tab screens: the real ones use Hilt view models, which
 * a plain Compose rule cannot provide. Publicar itself is covered by `PublishContentTest`.
 */
@Serializable
private data object PushedKey : NavKey

private val standIns: EntryProviderScope<NavKey>.(ShellNavigator) -> Unit = { navigator ->
    entry<HomeTab> {
        Column {
            Text("Inicio screen")
            Button(onClick = { navigator.open(PushedKey) }) { Text("Abrir detalle") }
        }
    }
    entry<PushedKey> { Text("Detalle screen") }
    entry<SearchTab> {
        Column {
            Text("Buscar screen")
            Button(onClick = { navigator.showExchanges(above = PushedKey) }) { Text("Ir al intercambio") }
        }
    }
    entry<ExchangesTab> { Text("Intercambios screen") }
    entry<ProfileTab> { Text("Perfil screen") }
}

/** Intercambios as list and thread panes, with the production list metadata and placeholder. */
@OptIn(ExperimentalMaterial3AdaptiveApi::class)
private val paneStandIns: EntryProviderScope<NavKey>.(ShellNavigator) -> Unit = { navigator ->
    entry<HomeTab> { Text("Inicio screen") }
    entry<SearchTab> { Text("Buscar screen") }
    entry<ExchangesTab>(metadata = exchangesListPane()) {
        Column {
            Text("Intercambios screen")
            Text("Marcado: ${LocalOpenExchangeId.current ?: "ninguno"}")
            Button(onClick = { navigator.open(ExchangeThreadRoute("ex1")) }) { Text("Abrir hilo") }
        }
    }
    entry<ExchangeThreadRoute>(metadata = ListDetailSceneStrategy.detailPane()) { key ->
        Text(if (LocalDetailInPane.current) "Hilo ${key.exchangeId} en panel" else "Hilo ${key.exchangeId} a pantalla completa")
    }
    entry<ProfileTab> { Text("Perfil screen") }
}

@RunWith(AndroidJUnit4::class)
class MinkaShellTest {
    @get:Rule val compose = createComposeRule()

    @Test fun destinationsSwitchAndPublishActionFires() {
        var published = false
        compose.setContent { MinkaTheme { MinkaShell({ published = true }, standIns) } }
        compose.onNodeWithText("Inicio screen").assertIsDisplayed()
        compose.onNode(hasText("Buscar") and hasClickAction()).performClick().assertIsSelected()
        compose.onNodeWithText("Buscar screen").assertIsDisplayed()
        compose.onAllNodes(hasText("Publicar"), useUnmergedTree = true).assertCountEquals(0)
        compose.onNode(hasText("Perfil") and hasClickAction()).performClick().assertIsSelected()
        compose.onNodeWithText("Perfil screen").assertIsDisplayed()
        compose.onNode(hasText("Inicio") and hasClickAction()).performClick()
        compose.onNode(hasText("Publicar"), useUnmergedTree = true).assertIsDisplayed().performClick()
        compose.runOnIdle { assertTrue(published) }
    }

    @Test fun intercambiosSitsBetweenBuscarAndPerfilWithItsBadge() {
        compose.setContent { MinkaTheme { MinkaShell(tabEntries = standIns, exchangesBadge = 2) } }
        val lefts = listOf("Inicio", "Buscar", "Intercambios", "Perfil").map {
            compose.onNode(hasText(it) and hasClickAction()).getBoundsInRoot().left
        }
        assertEquals(lefts.sortedBy { it.value }, lefts)
        compose.onNodeWithContentDescription("2 intercambios necesitan tu respuesta", useUnmergedTree = true)
            .assertIsDisplayed()
        compose.onNode(hasText("Intercambios") and hasClickAction()).performClick().assertIsSelected()
        compose.onNodeWithText("Intercambios screen").assertIsDisplayed()
    }

    @Test fun irAlIntercambioOpensIntercambiosWithTheListUnderneath() {
        compose.setContent { MinkaTheme { MinkaShell(tabEntries = standIns) } }
        compose.onNode(hasText("Buscar") and hasClickAction()).performClick()
        compose.onNodeWithText("Ir al intercambio").performClick()
        compose.onNodeWithText("Detalle screen").assertIsDisplayed()
        Espresso.pressBack()
        compose.onNodeWithText("Intercambios screen").assertIsDisplayed()
        compose.onNode(hasText("Intercambios") and hasClickAction()).assertIsSelected()
    }

    private val listingStandIns: EntryProviderScope<NavKey>.(ShellNavigator) -> Unit = { navigator ->
        standIns(navigator)
        entry<ListingDetailRoute> { key -> Text("Detalle de ${key.listingId}") }
    }

    @Test fun verPublicacionOpensTheListingDetailOnceAboveTheCurrentTab() {
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            // The root keeps the request until the shell reports it handled, as MinkaNavHost does.
            var request by rememberSaveable(stateSaver = OpenListingEventSaver) {
                mutableStateOf<OpenListingEvent?>(OpenListingEvent("l42"))
            }
            MinkaTheme {
                MinkaShell(
                    tabEntries = listingStandIns,
                    openListing = request,
                    onOpenListingHandled = { request = null },
                )
            }
        }
        compose.onNodeWithText("Detalle de l42").assertIsDisplayed()
        Espresso.pressBack()
        compose.onNodeWithText("Inicio screen").assertIsDisplayed()
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("Inicio screen").assertIsDisplayed()
        compose.onNodeWithText("Detalle de l42").assertDoesNotExist()
    }

    @Test fun aRecreatedShellDoesNotReopenAListingItAlreadyOpened() {
        var request by mutableStateOf<OpenListingEvent?>(OpenListingEvent("l42"))
        var shown by mutableStateOf(true)
        compose.setContent {
            MinkaTheme {
                // Leaving and re-entering composition is what a new Inicio entry does after replaceAll.
                if (shown) {
                    MinkaShell(
                        tabEntries = listingStandIns,
                        openListing = request,
                        onOpenListingHandled = { request = null },
                    )
                }
            }
        }
        compose.onNodeWithText("Detalle de l42").assertIsDisplayed()
        shown = false
        compose.waitForIdle()
        shown = true
        compose.onNodeWithText("Inicio screen").assertIsDisplayed()
        compose.onNodeWithText("Detalle de l42").assertDoesNotExist()
    }

    @Test fun selectedTabSurvivesStateRestoration() {
        val restoration = StateRestorationTester(compose)
        restoration.setContent { MinkaTheme { MinkaShell(tabEntries = standIns) } }
        compose.onNode(hasText("Buscar") and hasClickAction()).performClick().assertIsSelected()
        restoration.emulateSavedInstanceStateRestore()
        compose.onNode(hasText("Buscar") and hasClickAction()).assertIsSelected()
        compose.onNodeWithText("Buscar screen").assertIsDisplayed()
    }

    @Test fun aPushedScreenHidesTheNavigationBarAndThePublishAction() {
        compose.setContent { MinkaTheme { MinkaShell(tabEntries = standIns) } }
        compose.onNode(hasText("Publicar"), useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("Abrir detalle").performClick()
        compose.onNodeWithText("Detalle screen").assertIsDisplayed()
        compose.onAllNodesWithContentDescription("Publicar").assertCountEquals(0)
        compose.onAllNodes(hasText("Publicar"), useUnmergedTree = true).assertCountEquals(0)
        compose.onAllNodes(hasText("Buscar") and hasClickAction()).assertCountEquals(0)
    }

    @Test fun anExpandedWindowShowsTheIntercambiosListBesideAPlaceholderAndThenTheThread() {
        compose.setContent { ExpandedWindow { MinkaTheme { MinkaShell(tabEntries = paneStandIns) } } }
        compose.onNode(hasText("Intercambios") and hasClickAction()).performClick()
        compose.onNodeWithText("Elige un intercambio").assertIsDisplayed()
        compose.onNodeWithText("Su hilo, el encuentro y el cierre aparecen aquí.").assertIsDisplayed()
        compose.onNodeWithText("Abrir hilo").performClick()
        compose.onNodeWithText("Intercambios screen").assertIsDisplayed()
        compose.onNodeWithText("Hilo ex1 en panel").assertIsDisplayed()
        compose.onNodeWithText("Marcado: ex1").assertIsDisplayed()
    }

    @Test fun aCompactWindowOpensTheThreadFullScreenWithoutMarkingTheList() {
        compose.setContent { MinkaTheme { MinkaShell(tabEntries = paneStandIns) } }
        compose.onNode(hasText("Intercambios") and hasClickAction()).performClick()
        compose.onNodeWithText("Elige un intercambio").assertDoesNotExist()
        compose.onNodeWithText("Abrir hilo").performClick()
        compose.onNodeWithText("Hilo ex1 a pantalla completa").assertIsDisplayed()
        compose.onNodeWithText("Intercambios screen").assertDoesNotExist()
    }
}
