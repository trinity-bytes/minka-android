package com.trinitybytes.minka.features.exchanges.presentation

import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.trinitybytes.minka.core.designsystem.theme.MinkaTheme
import com.trinitybytes.minka.features.exchanges.presentation.propose.ProposeActions
import com.trinitybytes.minka.features.exchanges.presentation.propose.ProposeContent
import com.trinitybytes.minka.features.exchanges.presentation.propose.ProposeUiState
import com.trinitybytes.minka.features.items.domain.Category
import com.trinitybytes.minka.features.items.domain.Condition
import com.trinitybytes.minka.features.items.domain.Listing
import com.trinitybytes.minka.features.items.domain.ListingStatus
import com.trinitybytes.minka.features.items.domain.OwnerSummary
import com.trinitybytes.minka.navigation.ExpandedWindow
import com.trinitybytes.minka.navigation.assertInCenteredPanel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant

/** Proponer 6.01, 6.02, 6.20 and 6.21 from stateless content. */
@RunWith(AndroidJUnit4::class)
class ProposeContentTest {
    @get:Rule val compose = createComposeRule()

    private fun listing(id: String, title: String, status: ListingStatus = ListingStatus.ACTIVE) = Listing(
        id = id,
        cover = "none",
        morePhotos = emptyList(),
        title = title,
        category = Category.BOOKS,
        condition = Condition.GOOD,
        wants = listOf(Category.BOOKS, Category.TOOLS),
        district = "Miraflores",
        status = status,
        owner = OwnerSummary("lucia", "Lucía M.", "Miraflores"),
        createdAt = Instant.EPOCH,
        updatedAt = Instant.EPOCH,
    )

    private val form = ProposeUiState(
        loading = false,
        listing = listing("bike", "Bicicleta de montaña"),
        mine = listOf(listing("cookbook", "Libros de cocina"), listing("drill", "Taladro", ListingStatus.RESERVED)),
    )

    private fun show(state: ProposeUiState, actions: ProposeActions = ProposeActions()) {
        compose.setContent { MinkaTheme { ProposeContent(state, SnackbarHostState(), actions) } }
    }

    @Test fun showsTheListingTheOwnerWantsAndMyListings() {
        var toggled: String? = null
        show(form.copy(selected = listOf("cookbook")), ProposeActions(onToggle = { toggled = it }))
        compose.onNodeWithText("¿Qué ofreces?").assertIsDisplayed()
        compose.onNodeWithText("Para: Bicicleta de montaña").assertIsDisplayed()
        compose.onNodeWithText("Lucía M. · Miraflores").assertIsDisplayed()
        compose.onNodeWithText("Herramientas").assertIsDisplayed()
        compose.onNodeWithText("1 de 10").assertIsDisplayed()
        compose.onNode(isToggleable() and hasText("Libros de cocina", substring = true)).assertIsOn().performClick()
        assertEquals("cookbook", toggled)
        compose.onNode(isToggleable() and hasText("Taladro", substring = true)).assertIsOff().assertIsNotEnabled()
        compose.onNodeWithText("Libros · Reservada").assertIsDisplayed()
    }

    @Test fun sendingWithNothingChosenShowsTheError() {
        var sent = false
        show(form.copy(showPickError = true), ProposeActions(onSend = { sent = true }))
        compose.onNodeWithText("Elige al menos un objeto").assertIsDisplayed()
        compose.onNodeWithText("Enviar propuesta").performScrollTo().performClick()
        assertTrue(sent)
    }

    @Test fun theDiscardDialogKeepsEditingOrDiscards() {
        var kept = false
        var discarded = false
        show(
            form.copy(selected = listOf("cookbook"), confirmingDiscard = true),
            ProposeActions(onKeepEditing = { kept = true }, onDiscard = { discarded = true }),
        )
        compose.onNodeWithText("¿Descartar la propuesta?").assertIsDisplayed()
        compose.onNodeWithText("Perderás los objetos que elegiste y tu mensaje.").assertIsDisplayed()
        compose.onNodeWithText("Seguir editando").performClick()
        compose.onNodeWithText("Descartar").performClick()
        assertTrue(kept)
        assertTrue(discarded)
    }

    @Test fun noListingsOffersOnlyPublishing() {
        var published = false
        show(form.copy(mine = emptyList()), ProposeActions(onPublish = { published = true }))
        compose.onNodeWithText("Aún no tienes publicaciones").assertIsDisplayed()
        compose.onNodeWithText("Publica algo que ya no uses para poder ofrecerlo.").assertIsDisplayed()
        compose.onNodeWithText("Publicar un objeto").performClick()
        assertTrue(published)
    }

    @Test fun onAnExpandedWindowTheFormSitsInACenteredPanel() {
        compose.setContent {
            ExpandedWindow { MinkaTheme { ProposeContent(form, SnackbarHostState(), ProposeActions(), expanded = true) } }
        }
        compose.onNodeWithContentDescription("Volver").assertInCenteredPanel(compose.onRoot())
    }
}
