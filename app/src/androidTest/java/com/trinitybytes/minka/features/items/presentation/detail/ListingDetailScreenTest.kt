package com.trinitybytes.minka.features.items.presentation.detail

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.trinitybytes.minka.core.designsystem.motion.LocalMinkaSharedScope
import com.trinitybytes.minka.core.designsystem.motion.LocalReducedMotion
import com.trinitybytes.minka.core.designsystem.motion.MinkaSharedScope
import com.trinitybytes.minka.core.designsystem.motion.minkaSharedPhoto
import com.trinitybytes.minka.core.designsystem.theme.MinkaTheme
import com.trinitybytes.minka.core.domain.Loaded
import com.trinitybytes.minka.features.exchanges.presentation.exchange
import com.trinitybytes.minka.features.items.domain.Category
import com.trinitybytes.minka.features.items.domain.Condition
import com.trinitybytes.minka.features.items.domain.Listing
import com.trinitybytes.minka.features.items.domain.ListingStatus
import com.trinitybytes.minka.features.items.domain.OwnerSummary
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ListingDetailScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val now = Instant.parse("2026-11-22T15:00:00Z")

    private fun listing(status: ListingStatus = ListingStatus.ACTIVE) = Listing(
        id = "l1",
        cover = "none",
        morePhotos = emptyList(),
        title = "Bicicleta de montaña aro 26",
        category = Category.SPORTS,
        condition = Condition.GOOD,
        wants = listOf(Category.BOOKS, Category.TOOLS),
        district = "Miraflores",
        status = status,
        owner = OwnerSummary("carlos", "Carlos R.", "Miraflores"),
        createdAt = Instant.parse("2026-11-20T15:00:00Z"),
        updatedAt = Instant.parse("2026-11-20T15:00:00Z"),
        description = "Aro 26, 21 cambios.",
        distanceKm = 1.2,
    )

    private fun show(state: DetailUiState, actions: DetailActions = DetailActions(), coverPhoto: String? = null) {
        compose.setContent {
            MinkaTheme {
                ListingDetailContent(state, actions, SnackbarHostState(), now, coverPhoto = coverPhoto)
            }
        }
    }

    @Test
    fun theLoadingDetailShowsTheCoverPassedFromTheCard() {
        show(DetailUiState(phase = DetailPhase.Loading), coverPhoto = "none")

        compose.onNodeWithTag("detail-cover").assertIsDisplayed()
    }

    @Test
    fun theLoadingDetailWithoutACoverKeepsTheBone() {
        show(DetailUiState(phase = DetailPhase.Loading))

        compose.onAllNodesWithTag("detail-cover").assertCountEquals(0)
    }

    @OptIn(ExperimentalSharedTransitionApi::class)
    @Test
    fun aFastLoadDuringThePushKeepsOneDestinationCover() {
        var pushed by mutableStateOf(false)
        var detail by mutableStateOf(DetailUiState())
        var sharedScope: SharedTransitionScope? = null
        compose.mainClock.autoAdvance = false
        compose.setContent {
            MinkaTheme {
                CompositionLocalProvider(LocalReducedMotion provides false) {
                    SharedTransitionLayout {
                        val shared = this
                        SideEffect { sharedScope = shared }
                        AnimatedContent(pushed, label = "test push") { shown ->
                            CompositionLocalProvider(LocalMinkaSharedScope provides MinkaSharedScope(shared, this)) {
                                if (shown) {
                                    ListingDetailContent(
                                        detail, DetailActions(), SnackbarHostState(), now,
                                        coverPhoto = "none", sharedPhotoKey = "photo-l1",
                                    )
                                } else {
                                    Box(Modifier.size(80.dp).minkaSharedPhoto("photo-l1"))
                                }
                            }
                        }
                    }
                }
            }
        }
        val destinationCover = hasTestTag("detail-cover") or hasContentDescription("Foto 1 de 1")
        compose.mainClock.advanceTimeBy(100)
        compose.runOnUiThread { pushed = true }
        compose.mainClock.advanceTimeBy(64)
        compose.onAllNodes(destinationCover, useUnmergedTree = true).assertCountEquals(1)
        val loadingCover = compose.onNode(destinationCover, useUnmergedTree = true).fetchSemanticsNode().id
        compose.runOnUiThread {
            assertTrue(checkNotNull(sharedScope).isTransitionActive)
            detail = loaded(owner = false)
        }
        compose.mainClock.advanceTimeBy(64)
        compose.onAllNodes(destinationCover, useUnmergedTree = true).assertCountEquals(1)
        assertEquals(loadingCover, compose.onNode(destinationCover, useUnmergedTree = true).fetchSemanticsNode().id)
        compose.mainClock.advanceTimeBy(600)
        compose.onNodeWithContentDescription("Foto 1 de 1").assertIsDisplayed()
    }

    private fun loaded(
        owner: Boolean,
        status: ListingStatus = ListingStatus.ACTIVE,
        confirmingDelete: Boolean = false,
    ) = DetailUiState(
        phase = DetailPhase.Loaded,
        listing = listing(status),
        isOwner = owner,
        confirmingDelete = confirmingDelete,
    )

    @Test
    fun visitorSeesTheListingAndOpensTheOwner() {
        var opened: String? = null
        show(loaded(owner = false), DetailActions(onOpenOwner = { opened = it }))

        compose.onNodeWithText("Bicicleta de montaña aro 26").assertIsDisplayed()
        compose.onNodeWithText("Miraflores · 1,2 km · publicada hace 2 días").assertIsDisplayed()
        compose.onNodeWithText("Busca a cambio").assertIsDisplayed()
        compose.onAllNodesWithText("Pausar").assertCountEquals(0)
        compose.onNodeWithText("Carlos R.").performClick()
        assertEquals("carlos", opened)
    }

    @Test
    fun visitorProposesAndSeesTheOwnerReputation() {
        var proposed = false
        show(loaded(owner = false), DetailActions(onPropose = { proposed = true }))

        compose.onNodeWithText("Sin reseñas aún").assertIsDisplayed()
        compose.onNodeWithText("Proponer intercambio").performClick()
        assertEquals(true, proposed)
    }

    @Test
    fun aPendingProposalOpensItsThread() {
        var opened: String? = null
        show(loaded(owner = false).copy(myProposalId = "ex-1"), DetailActions(onViewProposal = { opened = it }))

        compose.onAllNodesWithText("Proponer intercambio").assertCountEquals(0)
        compose.onNodeWithText("Ver tu propuesta").performClick()
        assertEquals("ex-1", opened)
    }

    @Test
    fun aReservedListingOffersSimilarObjects() {
        var searched = false
        show(loaded(owner = false, status = ListingStatus.RESERVED), DetailActions(onFindSimilar = { searched = true }))

        compose.onNodeWithText("RESERVADA").assertIsDisplayed()
        compose.onNodeWithText("Está reservada en un intercambio con otra persona.").assertIsDisplayed()
        compose.onAllNodesWithText("Proponer intercambio").assertCountEquals(0)
        compose.onNodeWithText("Ver objetos similares").performClick()
        assertEquals(true, searched)
    }

    @Test
    fun theOwnerOpensTheReceivedProposals() {
        var opened = false
        val proposal = exchange("ex-1", requestedId = "l1")
        show(
            loaded(owner = true).copy(receivedProposals = listOf(proposal)),
            DetailActions(onViewProposals = { opened = true }),
        )

        compose.onNodeWithText("Lucía M. ofrece mesa").assertIsDisplayed()
        compose.onNodeWithText("Ver la propuesta").performClick()
        assertEquals(true, opened)
    }

    @Test
    fun theMoreMenuOnlyOffersHide() {
        var hidden = false
        show(loaded(owner = false), DetailActions(onHide = { hidden = true }))

        compose.onNodeWithContentDescription("Más opciones").performClick()
        compose.onAllNodesWithText("Reportar publicación").assertCountEquals(0)
        compose.onNodeWithText("Ocultar").performClick()
        assertEquals(true, hidden)
    }

    @Test
    fun ownerToolbarPausesAndAsksBeforeDeleting() {
        var paused = false
        var deleteRequested = false
        show(loaded(owner = true), DetailActions(onPause = { paused = true }, onDelete = { deleteRequested = true }))

        compose.onNodeWithText("Pausar").performClick()
        compose.onNodeWithText("Borrar").performClick()
        assertEquals(true, paused)
        assertEquals(true, deleteRequested)
        compose.onAllNodesWithText("Reanudar").assertCountEquals(0)
    }

    @Test
    fun pausedOwnerViewShowsTheTagAndResume() {
        var resumed = false
        show(loaded(owner = true, status = ListingStatus.PAUSED), DetailActions(onResume = { resumed = true }))

        compose.onNodeWithText("PAUSADA").assertIsDisplayed()
        compose.onNodeWithText("Reanudar").performClick()
        assertEquals(true, resumed)
    }

    @Test
    fun deleteConfirmationOffersPausingInstead() {
        var paused = false
        var confirmed = false
        show(
            loaded(owner = true, confirmingDelete = true),
            DetailActions(onPause = { paused = true }, onConfirmDelete = { confirmed = true }),
        )

        compose.onNodeWithText("¿Borrar esta publicación?").assertIsDisplayed()
        compose.onNodeWithText("Pausar en su lugar").performClick()
        assertEquals(true, paused)
        assertEquals(false, confirmed)
    }

    @Test
    fun loadingSkeletonKeepsTheBackButton() {
        var back = false
        show(DetailUiState(), DetailActions(onBack = { back = true }))

        compose.onNodeWithContentDescription("Volver").performClick()
        assertEquals(true, back)
    }

    @Test
    fun unavailableListingLeadsToSimilarObjects() {
        var searched = false
        show(DetailUiState(phase = DetailPhase.Unavailable), DetailActions(onFindSimilar = { searched = true }))

        compose.onNodeWithText("Ya no disponible").assertIsDisplayed()
        compose.onNodeWithText("Ver similares cerca").performClick()
        assertEquals(true, searched)
    }
}
