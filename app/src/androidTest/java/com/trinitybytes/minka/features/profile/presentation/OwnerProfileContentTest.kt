package com.trinitybytes.minka.features.profile.presentation

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.trinitybytes.minka.core.designsystem.theme.MinkaTheme
import com.trinitybytes.minka.core.presentation.LoadFailure
import com.trinitybytes.minka.core.presentation.LoadState
import com.trinitybytes.minka.features.exchanges.domain.Review
import com.trinitybytes.minka.features.exchanges.domain.Reviews
import com.trinitybytes.minka.features.items.domain.Category
import com.trinitybytes.minka.features.items.domain.Condition
import com.trinitybytes.minka.features.items.domain.Listing
import com.trinitybytes.minka.features.items.domain.ListingStatus
import com.trinitybytes.minka.features.items.domain.OwnerProfile
import com.trinitybytes.minka.features.items.domain.OwnerSummary
import com.trinitybytes.minka.features.items.domain.Reputation
import com.trinitybytes.minka.navigation.ExpandedWindow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant

@RunWith(AndroidJUnit4::class)
class OwnerProfileContentTest {
    @get:Rule val compose = createComposeRule()

    private val owner = OwnerSummary("carlos", "Carlos Ramos", "Barranco")
    private val guitar = Listing(
        id = "g",
        cover = "",
        morePhotos = emptyList(),
        title = "Guitarra acústica",
        category = Category.HOME,
        condition = Condition.GOOD,
        wants = listOf(Category.SPORTS),
        district = "Barranco",
        status = ListingStatus.ACTIVE,
        owner = owner,
        createdAt = Instant.now(),
        updatedAt = Instant.now(),
    )

    @Test fun showsNameDistrictAndListingsWithoutLaterPhaseElements() {
        var opened = ""
        compose.setContent {
            MinkaTheme {
                OwnerProfileContent(
                    state = OwnerProfileUiState(load = LoadState.Content(), profile = OwnerProfile(owner, listOf(guitar))),
                    onBack = {},
                    onOpenListing = { opened = it },
                    onRetry = {},
                )
            }
        }
        compose.onNodeWithText("Carlos Ramos").assertIsDisplayed()
        compose.onAllNodesWithText("Barranco").onFirst().assertIsDisplayed()
        compose.onNodeWithText("Raíz Verificada").assertDoesNotExist()
        compose.onNodeWithText("Reportar perfil").assertDoesNotExist()
        compose.onNodeWithText("Publicaciones").assertIsDisplayed()
        compose.onNodeWithText("Guitarra acústica").performClick()
        compose.runOnIdle { assertEquals("g", opened) }
    }

    @Test fun memberSinceLineIsHiddenWhenUnknown() {
        compose.setContent {
            MinkaTheme {
                OwnerProfileContent(
                    state = OwnerProfileUiState(load = LoadState.Content(), profile = OwnerProfile(owner, emptyList())),
                    onBack = {},
                    onOpenListing = {},
                    onRetry = {},
                )
            }
        }
        compose.onNodeWithText("Barranco").assertIsDisplayed()
        compose.onNodeWithText("Carlos Ramos no tiene publicaciones activas.").assertIsDisplayed()
    }

    @Test fun notFoundOffersToGoBack() {
        var back = 0
        compose.setContent {
            MinkaTheme {
                OwnerProfileContent(
                    state = OwnerProfileUiState(load = LoadState.Failed(LoadFailure.NotFound)),
                    onBack = { back++ },
                    onOpenListing = {},
                    onRetry = {},
                )
            }
        }
        compose.onNodeWithText("Este perfil no está disponible").assertIsDisplayed()
        compose.onNodeWithText("Volver").performClick()
        compose.runOnIdle { assertEquals(1, back) }
    }

    @Test fun theOverflowOffersDesbloquearForSomeoneBlocked() {
        var unblocked = false
        compose.setContent {
            MinkaTheme {
                OwnerProfileContent(
                    state = OwnerProfileUiState(load = LoadState.Content(), profile = OwnerProfile(owner, emptyList()), blocked = true),
                    onBack = {},
                    onOpenListing = {},
                    onRetry = {},
                    actions = OwnerProfileActions(onUnblock = { unblocked = true }),
                )
            }
        }
        compose.onNodeWithContentDescription("Más opciones").performClick()
        compose.onNodeWithText("Bloquear").assertDoesNotExist()
        compose.onNodeWithText("Desbloquear").performClick()
        compose.runOnIdle { assertEquals(true, unblocked) }
    }

    @Test fun bloquearAsksFirst() {
        var blocked = false
        compose.setContent {
            MinkaTheme {
                OwnerProfileContent(
                    state = OwnerProfileUiState(load = LoadState.Content(), profile = OwnerProfile(owner, emptyList()), blocked = false),
                    onBack = {},
                    onOpenListing = {},
                    onRetry = {},
                    actions = OwnerProfileActions(onBlock = { blocked = true }),
                )
            }
        }
        compose.onNodeWithContentDescription("Más opciones").performClick()
        compose.onNodeWithText("Bloquear").performClick()
        compose.onNodeWithText("¿Bloquear a Carlos?").assertIsDisplayed()
        compose.runOnIdle { assertEquals(false, blocked) }
        compose.onAllNodesWithText("Bloquear").onLast().performClick()
        compose.runOnIdle { assertEquals(true, blocked) }
    }

    @Test fun theReviewsTabShowsOnlyWhatIsRevealedWithTheSummary() {
        val reviews = Reviews(
            Reputation.of(listOf(5, 5, 4), 3),
            listOf(
                Review("Lucía M.", 5, "Todo tal cual las fotos.", emptyList(), Instant.parse("2026-11-26T10:00:00Z")),
                Review("Jorge H.", 5, null, emptyList(), Instant.parse("2026-11-21T10:00:00Z")),
                Review("Rosa P.", 4, null, emptyList(), Instant.parse("2026-11-07T10:00:00Z")),
            ),
        )
        compose.setContent {
            MinkaTheme {
                OwnerProfileContent(
                    state = OwnerProfileUiState(
                        load = LoadState.Content(),
                        profile = OwnerProfile(owner, emptyList()),
                        tab = OwnerProfileTab.REVIEWS,
                        reviews = reviews,
                    ),
                    onBack = {},
                    onOpenListing = {},
                    onRetry = {},
                    now = Instant.parse("2026-11-28T10:00:00Z"),
                )
            }
        }
        compose.onNodeWithText("Reseñas de Carlos").assertIsDisplayed()
        compose.onNodeWithContentDescription("Promedio 4,7 de 5").assertIsDisplayed()
        compose.onNodeWithText("3 reseñas").assertIsDisplayed()
        compose.onNodeWithContentDescription("5 estrellas: 2").assertExists()
        compose.onNodeWithText("Lucía M.").assertExists()
        compose.onNodeWithText("hace 2 días").assertExists()
        compose.onNodeWithText("Todo tal cual las fotos.").assertExists()
    }

    @Test fun noReviewsShowsTheEmptyState() {
        compose.setContent {
            MinkaTheme {
                OwnerProfileContent(
                    state = OwnerProfileUiState(
                        load = LoadState.Content(),
                        profile = OwnerProfile(owner, emptyList()),
                        tab = OwnerProfileTab.REVIEWS,
                        reviews = Reviews(Reputation.None, emptyList()),
                    ),
                    onBack = {},
                    onOpenListing = {},
                    onRetry = {},
                )
            }
        }
        compose.onNodeWithText("Aún no hay reseñas").assertIsDisplayed()
        compose.onNodeWithText("Carlos recibirá reseñas cuando cierre sus primeros intercambios.").assertIsDisplayed()
    }

    @Test fun onAnExpandedWindowTheSummaryStaysBesideTheReviews() {
        val reviews = Reviews(
            Reputation.of(listOf(5, 5, 4), 3),
            listOf(
                Review("Lucía M.", 5, "Todo tal cual las fotos.", emptyList(), Instant.parse("2026-11-26T10:00:00Z")),
                Review("Jorge H.", 5, null, emptyList(), Instant.parse("2026-11-21T10:00:00Z")),
                Review("Rosa P.", 4, null, emptyList(), Instant.parse("2026-11-07T10:00:00Z")),
            ),
        )
        compose.setContent {
            ExpandedWindow {
                MinkaTheme {
                    OwnerProfileContent(
                        state = OwnerProfileUiState(
                            load = LoadState.Content(),
                            profile = OwnerProfile(owner, emptyList()),
                            tab = OwnerProfileTab.REVIEWS,
                            reviews = reviews,
                        ),
                        onBack = {},
                        onOpenListing = {},
                        onRetry = {},
                        now = Instant.parse("2026-11-28T10:00:00Z"),
                        expanded = true,
                    )
                }
            }
        }
        val summary = compose.onNodeWithText("3 reseñas").getUnclippedBoundsInRoot()
        val firstReview = compose.onNodeWithText("Lucía M.").getUnclippedBoundsInRoot()
        assertTrue("the first review starts beside the summary", firstReview.left > summary.right)
        assertTrue("the first review starts at the summary's height", firstReview.top < summary.bottom)
    }
}
