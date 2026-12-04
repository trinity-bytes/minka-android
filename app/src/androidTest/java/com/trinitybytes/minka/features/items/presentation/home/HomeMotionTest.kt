package com.trinitybytes.minka.features.items.presentation.home

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.trinitybytes.minka.core.designsystem.theme.MinkaTheme
import com.trinitybytes.minka.core.presentation.LoadState
import com.trinitybytes.minka.features.items.domain.Category
import com.trinitybytes.minka.features.items.domain.Condition
import com.trinitybytes.minka.features.items.domain.Feed
import com.trinitybytes.minka.features.items.domain.Listing
import com.trinitybytes.minka.features.items.domain.ListingStatus
import com.trinitybytes.minka.features.items.domain.OwnerSummary
import java.time.Instant
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Loading -> content cross-fade and the empty state on Inicio; end states only, the bones pulse forever. */
@RunWith(AndroidJUnit4::class)
class HomeMotionTest {
    @get:Rule val compose = createComposeRule()

    @Test fun loadingGivesWayToTheFeedAndTheBonesAreGone() {
        var state by mutableStateOf(HomeUiState(load = LoadState.Loading))
        compose.mainClock.autoAdvance = false
        compose.setContent { MinkaTheme { HomeContent(state, {}, {}, {}) } }
        compose.mainClock.advanceTimeBy(100)
        compose.onNodeWithText("Bicicleta").assertDoesNotExist()
        compose.runOnUiThread { state = HomeUiState(load = LoadState.Content(), feed = Feed(listOf(listing()), emptyList())) }
        compose.mainClock.advanceTimeBy(600)
        compose.onNodeWithText("Bicicleta").assertIsDisplayed()
        compose.onNodeWithText("Buscar objetos o servicios").assertIsDisplayed()
    }

    @Test fun emptyNearbyIsDisplayedOnceItHasRisen() {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            MinkaTheme { HomeContent(HomeUiState(load = LoadState.Content(), feed = Feed(emptyList(), emptyList())), {}, {}, {}) }
        }
        compose.mainClock.advanceTimeBy(600)
        compose.onNodeWithText("Aún no hay trueques cerca").assertIsDisplayed()
    }

    private fun listing() = Listing(
        id = "one", cover = "", morePhotos = emptyList(), title = "Bicicleta", category = Category.SPORTS,
        condition = Condition.GOOD, wants = listOf(Category.BOOKS), district = "Miraflores",
        status = ListingStatus.ACTIVE, owner = OwnerSummary("owner", "Ana", "Miraflores"),
        createdAt = Instant.EPOCH, updatedAt = Instant.EPOCH, distanceKm = 1.2,
    )
}
