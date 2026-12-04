package com.trinitybytes.minka.features.exchanges.presentation

import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.trinitybytes.minka.core.designsystem.theme.MinkaTheme
import com.trinitybytes.minka.features.exchanges.domain.Exchange
import com.trinitybytes.minka.features.exchanges.domain.ExchangeRole
import com.trinitybytes.minka.features.exchanges.domain.ExchangeStatus
import com.trinitybytes.minka.features.exchanges.domain.Party
import com.trinitybytes.minka.features.exchanges.presentation.list.ExchangesActions
import com.trinitybytes.minka.features.exchanges.presentation.list.ExchangesContent
import com.trinitybytes.minka.features.exchanges.presentation.list.ExchangesTabKind
import com.trinitybytes.minka.features.exchanges.presentation.list.ExchangesUiState
import com.trinitybytes.minka.features.exchanges.presentation.list.ListingFilter
import com.trinitybytes.minka.features.exchanges.presentation.list.PendingReject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.time.ZoneOffset

/** Mis intercambios 6.04–6.06 and 6.22–6.27 from stateless content. */
@RunWith(AndroidJUnit4::class)
class ExchangesContentTest {
    @get:Rule val compose = createComposeRule()

    private val now = Instant.parse("2026-11-26T15:00:00Z")

    private val all = listOf(
        exchange("rate", ExchangeStatus.COMPLETED, ExchangeRole.PROPOSER),
        exchange("answer", unreadCount = 2),
        exchange("coord", ExchangeStatus.MEETING_FIXED, updatedAt = Instant.parse("2026-11-25T09:00:00Z")),
        exchange("wait", viewerRole = ExchangeRole.PROPOSER, counterpart = Party("rosa", "Rosa M.")),
    )

    private fun show(state: ExchangesUiState, actions: ExchangesActions = ExchangesActions()) {
        compose.setContent {
            MinkaTheme { ExchangesContent(state, now, ZoneOffset.UTC, SnackbarHostState(), actions) }
        }
    }

    @Test fun activeGroupsRowsAndActions() {
        var opened: Exchange? = null
        var rated: Exchange? = null
        show(
            ExchangesUiState(loading = false, exchanges = all),
            ExchangesActions(onOpen = { opened = it }, onRate = { rated = it }),
        )
        compose.onNode(hasText("Activos") and hasClickAction()).assertIsSelected()
        listOf("Por calificar", "Por responder", "En coordinación", "Esperando respuesta").forEach {
            compose.onAllNodesWithText(it)[0].assertIsDisplayed()
        }
        compose.onNodeWithText("Propuesta de Lucía M.").assertIsDisplayed()
        compose.onNodeWithText("Por tu bicicleta").assertIsDisplayed()
        compose.onNodeWithText("Nueva").assertIsDisplayed()
        compose.onNodeWithText("Encuentro fijado").assertIsDisplayed()
        compose.onNodeWithText("Enviada").assertIsDisplayed()
        compose.onNodeWithText("Ayer").assertIsDisplayed()
        compose.onNodeWithContentDescription("2 mensajes sin leer").assertIsDisplayed()
        compose.onAllNodesWithContentDescription("Buscar").assertCountEquals(0)

        compose.onNodeWithText("Calificar").performClick()
        assertEquals("rate", rated?.id)
        compose.onNodeWithText("Propuesta de Lucía M.").performClick()
        assertEquals("answer", opened?.id)
    }

    @Test fun largeTextTradeTitleFitsBesideThePhotosWithoutLosingTheRateAction() {
        val longTitle = "Recetario peruano de cocina criolla"
        val trade = all.first().let { it.copy(requested = it.requested.copy(title = longTitle)) }
        var rated: Exchange? = null
        compose.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(2f)) {
                MinkaTheme {
                    ExchangesContent(
                        ExchangesUiState(loading = false, exchanges = listOf(trade)),
                        now, ZoneOffset.UTC, SnackbarHostState(), ExchangesActions(onRate = { rated = it }),
                    )
                }
            }
        }
        compose.onNodeWithText(longTitle, substring = true, useUnmergedTree = true).performSemanticsAction(
            SemanticsActions.GetTextLayoutResult,
        ) { getLayouts ->
            val layouts = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
            assertTrue(getLayouts(layouts))
            assertTrue("Trade title overflows at 200% font scale", !layouts.single().hasVisualOverflow)
        }
        compose.onNodeWithText("Calificar").assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals(trade, rated) }
    }

    @Test fun offlineDisablesCalificarButKeepsTheList() {
        show(ExchangesUiState(loading = false, exchanges = all, offline = true))
        compose.onNodeWithText("Calificar").assertIsNotEnabled()
        compose.onNodeWithText("Propuesta de Lucía M.").assertIsDisplayed()
        compose.onNodeWithText("Sin conexión. Ves lo último guardado.").assertIsDisplayed()
    }

    @Test fun historyShowsEndedExchangesByMonth() {
        var tab: ExchangesTabKind? = null
        val history = listOf(
            exchange(
                "done",
                ExchangeStatus.COMPLETED,
                viewerRated = true,
                updatedAt = Instant.parse("2026-10-07T10:00:00Z"),
            ),
            exchange("expired", ExchangeStatus.EXPIRED, updatedAt = Instant.parse("2026-09-15T10:00:00Z")),
        )
        show(
            ExchangesUiState(loading = false, exchanges = history, tab = ExchangesTabKind.HISTORY),
            ExchangesActions(onSelectTab = { tab = it }),
        )
        compose.onNodeWithText("Octubre").assertIsDisplayed()
        compose.onNodeWithText("Setiembre").assertIsDisplayed()
        compose.onNodeWithText("Finalizado").assertIsDisplayed()
        compose.onNodeWithText("Vencida").assertIsDisplayed()
        compose.onNodeWithText("15 set.").assertIsDisplayed()
        compose.onNode(hasText("Activos") and hasClickAction()).performClick()
        assertEquals(ExchangesTabKind.ACTIVE, tab)
    }

    @Test fun emptyStatesTellWhereToGo() {
        var explored = false
        show(ExchangesUiState(loading = false), ExchangesActions(onExplore = { explored = true }))
        compose.onNodeWithText("Aún no tienes intercambios").assertIsDisplayed()
        compose.onNodeWithText("Explorar cerca de ti").performClick()
        assertTrue(explored)
    }

    @Test fun activeEmptyWithHistoryOffersHistorial() {
        var tab: ExchangesTabKind? = null
        show(
            ExchangesUiState(loading = false, exchanges = listOf(exchange("x", ExchangeStatus.CANCELLED))),
            ExchangesActions(onSelectTab = { tab = it }),
        )
        compose.onNodeWithText("No tienes intercambios activos").assertIsDisplayed()
        compose.onNodeWithText("Ver historial").performClick()
        assertEquals(ExchangesTabKind.HISTORY, tab)
    }

    @Test fun historyEmpty() {
        show(ExchangesUiState(loading = false, tab = ExchangesTabKind.HISTORY))
        compose.onNodeWithText("Aún no hay intercambios cerrados").assertIsDisplayed()
    }

    @Test fun loadingShowsTheSkeleton() {
        show(ExchangesUiState())
        compose.onNodeWithContentDescription("Cargando intercambios").assertIsDisplayed()
    }

    @Test fun theListingFilterShowsWhatEachProposalOffersAndClears() {
        var cleared = false
        show(
            ExchangesUiState(loading = false, exchanges = all, filter = ListingFilter("bike", "Bicicleta de montaña")),
            ExchangesActions(onClearFilter = { cleared = true }),
        )
        compose.onNodeWithText("Te ofrece mesa").assertIsDisplayed()
        compose.onAllNodesWithText("Esperando respuesta").assertCountEquals(0)
        compose.onNodeWithContentDescription("Quitar filtro: Bicicleta de montaña").performClick()
        assertTrue(cleared)
    }

    @Test fun aPendingRejectionHidesTheRowAndOffersUndo() {
        var undone = false
        show(
            ExchangesUiState(loading = false, exchanges = all, pendingReject = PendingReject("answer", "Lucía M.")),
            ExchangesActions(onUndoReject = { undone = true }),
        )
        compose.onAllNodesWithText("Propuesta de Lucía M.").assertCountEquals(0)
        compose.onNodeWithText("Rechazaste la propuesta de Lucía M.").assertIsDisplayed()
        compose.onNodeWithText("Deshacer").performClick()
        compose.waitForIdle()
        assertTrue(undone)
    }

    @Test fun theRowWhoseThreadIsOpenBesideTheListIsMarkedSelected() {
        compose.setContent {
            MinkaTheme {
                ExchangesContent(
                    ExchangesUiState(loading = false, exchanges = all),
                    now,
                    ZoneOffset.UTC,
                    SnackbarHostState(),
                    ExchangesActions(),
                    selectedId = "answer",
                )
            }
        }
        compose.onNode(hasText("Propuesta de Lucía M.") and hasClickAction(), useUnmergedTree = false).assertIsSelected()
        compose.onNode(hasText("Enviada", substring = true) and hasClickAction()).assertIsNotSelected()
    }
}
