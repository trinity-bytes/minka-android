package com.trinitybytes.minka.features.exchanges.presentation

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.trinitybytes.minka.core.designsystem.theme.MinkaTheme
import com.trinitybytes.minka.features.exchanges.domain.SafePoint
import com.trinitybytes.minka.features.exchanges.presentation.thread.MeetingPlanner
import com.trinitybytes.minka.features.exchanges.presentation.thread.PlannerStep
import com.trinitybytes.minka.features.exchanges.presentation.thread.SafePointsScreen
import com.trinitybytes.minka.navigation.ExpandedWindow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** 6.09 and its E1 expanded variant (Figma 528:10951): list on the left, the chosen point on the right. */
@RunWith(AndroidJUnit4::class)
class SafePointsContentTest {
    @get:Rule val compose = createComposeRule()

    private val points = listOf(
        SafePoint("kennedy", "Parque Kennedy", "Miraflores", "Av. Larco", "8:00–20:00", "Comisaría a 100 m"),
        SafePoint("larcomar", "Larcomar", "Miraflores", "Malecón", "10:00–22:00", "Seguridad privada"),
    )

    private fun show(selected: String?, expanded: Boolean, onSelect: (String) -> Unit = {}, onConfirm: () -> Unit = {}) {
        compose.setContent {
            val screen: @Composable () -> Unit = {
                MinkaTheme {
                    SafePointsScreen(
                        points = points,
                        planner = MeetingPlanner(PlannerStep.POINT, pointId = selected),
                        counterpart = "Lucía",
                        counterpartDistrict = "Miraflores",
                        onBack = {},
                        onNearOnly = {},
                        onSelect = onSelect,
                        onConfirm = onConfirm,
                    )
                }
            }
            if (expanded) ExpandedWindow { screen() } else screen()
        }
    }

    @Test fun onAnExpandedWindowTheChosenPointShowsItsDetailBesideTheList() {
        var confirmed = false
        show("kennedy", expanded = true, onConfirm = { confirmed = true })
        compose.onNodeWithText("Por qué es seguro").assertIsDisplayed()
        compose.onNodeWithText("Miraflores · abierto de 8:00 a 20:00").assertIsDisplayed()
        compose.onAllNodesWithText("Parque Kennedy").assertCountEquals(2)
        compose.onNodeWithText("Larcomar").assertIsDisplayed()
        compose.onNodeWithText("Proponer este punto").assertIsEnabled().performClick()
        assertEquals(true, confirmed)
    }

    @Test fun onAnExpandedWindowWithoutAChoiceTheDetailAsksForOneAndCannotConfirm() {
        show(null, expanded = true)
        compose.onNodeWithText("Elige un punto para ver por qué es seguro.").assertIsDisplayed()
        compose.onNodeWithText("Proponer este punto").assertIsNotEnabled()
    }

    @Test fun onAnExpandedWindowTappingAnotherPointSelectsIt() {
        val chosen = mutableListOf<String>()
        show("kennedy", expanded = true, onSelect = { chosen += it })
        compose.onNodeWithText("Larcomar").performClick()
        assertEquals(listOf("larcomar"), chosen)
    }

    @Test fun onACompactWindowThereIsNoDetailPaneAndTheActionStaysBelowTheList() {
        show("kennedy", expanded = false)
        compose.onAllNodesWithText("Por qué es seguro").assertCountEquals(0)
        compose.onAllNodesWithText("Parque Kennedy").assertCountEquals(1)
        compose.onNodeWithText("Proponer este punto").assertIsEnabled()
    }
}
