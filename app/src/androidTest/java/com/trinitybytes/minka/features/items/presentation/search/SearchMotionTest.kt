package com.trinitybytes.minka.features.items.presentation.search

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.trinitybytes.minka.core.designsystem.theme.MinkaTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Search results area: loading -> empty cross-fade, and the Filtros count label after a filter is applied. */
@RunWith(AndroidJUnit4::class)
class SearchMotionTest {
    @get:Rule val compose = createComposeRule()

    @Test fun loadingGivesWayToTheEmptyState() {
        var state by mutableStateOf(SearchUiState(text = "patines", stage = SearchStage.Results, loading = true))
        compose.mainClock.autoAdvance = false
        compose.setContent { MinkaTheme { SearchContent(state, SearchActions(), {}) } }
        compose.mainClock.advanceTimeBy(100)
        compose.onNodeWithText("Sin resultados para", substring = true).assertDoesNotExist()
        compose.runOnUiThread { state = state.copy(loading = false) }
        compose.mainClock.advanceTimeBy(600)
        compose.onNodeWithText("Sin resultados para", substring = true).assertIsDisplayed()
    }

    @Test fun filtersLabelShowsTheNewCountOnceSettled() {
        var state by mutableStateOf(SearchUiState(text = "patines", stage = SearchStage.Results))
        compose.mainClock.autoAdvance = false
        compose.setContent { MinkaTheme { SearchContent(state, SearchActions(), {}) } }
        compose.mainClock.advanceTimeBy(600)
        compose.onNodeWithText("Filtros").assertIsDisplayed()
        compose.runOnUiThread { state = state.copy(filters = SearchFilters(distanceKm = 5.0)) }
        compose.mainClock.advanceTimeBy(600)
        compose.onNodeWithText("Filtros · 1").assertIsDisplayed()
        compose.onNodeWithText("Filtros").assertDoesNotExist()
    }
}
