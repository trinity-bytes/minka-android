package com.trinitybytes.minka.features.exchanges.presentation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.trinitybytes.minka.core.designsystem.theme.MinkaTheme
import com.trinitybytes.minka.features.exchanges.domain.ClosingCode
import com.trinitybytes.minka.features.exchanges.domain.CodeEntry
import com.trinitybytes.minka.features.exchanges.domain.Exchange
import com.trinitybytes.minka.features.exchanges.domain.ExchangeRole
import com.trinitybytes.minka.features.exchanges.domain.ExchangeStatus
import com.trinitybytes.minka.features.exchanges.domain.LocalCloseState
import com.trinitybytes.minka.features.exchanges.presentation.closing.ClosingActions
import com.trinitybytes.minka.features.exchanges.presentation.closing.ClosingContent
import com.trinitybytes.minka.features.exchanges.presentation.closing.ClosingMode
import com.trinitybytes.minka.features.exchanges.presentation.closing.ClosingUiState
import com.trinitybytes.minka.features.exchanges.presentation.closing.ExpandedClosingPromptBody
import com.trinitybytes.minka.features.exchanges.presentation.closing.PromptAction
import com.trinitybytes.minka.navigation.ExpandedWindow
import com.trinitybytes.minka.navigation.assertInCenteredPanel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** 6.12–6.15 and 6.41–6.48 as the closing screen draws them. */
@RunWith(AndroidJUnit4::class)
class ClosingContentTest {
    @get:Rule val compose = createComposeRule()

    private val fixed = exchange("ex", status = ExchangeStatus.MEETING_FIXED)

    private fun show(state: ClosingUiState, actions: ClosingActions = ClosingActions()) {
        compose.setContent { MinkaTheme { ClosingContent(state, actions, zone = SampleZone) } }
    }

    private fun state(mode: ClosingMode, exchange: Exchange = fixed) =
        ClosingUiState(mode = mode, loading = false, exchange = exchange)

    @Test fun theCodeShowsAsQrAndTextWhileWaitingForTheScan() {
        var scanInstead = false
        show(
            state(ClosingMode.SHOW).copy(code = ClosingCode("ex", "MNK-TR-7KPW", "token")),
            ClosingActions(onScanInstead = { scanInstead = true }),
        )
        compose.onNodeWithText("Muestra este código").assertIsDisplayed()
        compose.onNodeWithContentDescription("Código QR para cerrar el intercambio").assertIsDisplayed()
        compose.onNodeWithText("MNK-TR-7KPW").assertIsDisplayed()
        compose.onNodeWithText("Esperando que Lucía escanee…").assertIsDisplayed()
        compose.onNodeWithText("Escanear en su lugar").performClick()
        compose.runOnIdle { assertEquals(true, scanInstead) }
    }

    @Test fun aCodeThatCouldNotLoadOffersToTryAgain() {
        var retried = false
        show(state(ClosingMode.SHOW).copy(codeFailed = true), ClosingActions(onRetryLoad = { retried = true }))
        compose.onNodeWithText("No se pudo completar. Inténtalo de nuevo.").assertIsDisplayed()
        compose.onNodeWithText("Reintentar").performClick()
        compose.runOnIdle { assertEquals(true, retried) }
    }

    @Test fun typingShowsTheFixedPrefixTheFormatAndTheMismatchError() {
        var submitted = false
        show(state(ClosingMode.TYPE).copy(typed = "7KP"), ClosingActions(onSubmitTyped = { submitted = true }))
        compose.onNodeWithText("Ingresa el código").assertIsDisplayed()
        compose.onNodeWithText("MNK-TR-").assertIsDisplayed()
        compose.onNodeWithText("Ej.: MNK-TR-XXXX").assertIsDisplayed()
        compose.onNodeWithText("Continuar").performClick()
        compose.runOnIdle { assertEquals(true, submitted) }
    }

    @Test fun aCodeThatDoesNotMatchSaysSo() {
        show(state(ClosingMode.TYPE).copy(typed = "7KPM", typedError = true))
        compose.onNodeWithText("Este código no coincide. Revisa el teléfono de Lucía.").assertIsDisplayed()
    }

    @Test fun theDoubleConfirmationShowsTheTradeAndWhoAlreadyConfirmed() {
        var confirmed = false
        var notYet = false
        val closing = fixed.copy(status = ExchangeStatus.CLOSING, confirmedBy = setOf(ExchangeRole.PROPOSER))
        show(
            state(ClosingMode.SHOW, closing),
            ClosingActions(onConfirm = { confirmed = true }, onNotYet = { notYet = true }),
        )
        compose.onNodeWithText("Confirma el intercambio").assertIsDisplayed()
        compose.onNodeWithText("Entregas: Bicicleta").assertIsDisplayed()
        compose.onNodeWithText("Recibes: Mesa").assertIsDisplayed()
        compose.onNodeWithText("Lucía ya confirmó").assertIsDisplayed()
        compose.onNodeWithText("Confirmar intercambio").performClick()
        compose.onNodeWithText("Todavía no").performClick()
        compose.runOnIdle {
            assertEquals(true, confirmed)
            assertEquals(true, notYet)
        }
    }

    @Test fun aScannedCodeAsksToConfirmWithoutClaimingTheOtherConfirmed() {
        show(state(ClosingMode.SCAN).copy(entry = CodeEntry.Scanned("MNK1|ex|MNK-TR-7KPW|t")))
        compose.onNodeWithText("Confirma el intercambio").assertIsDisplayed()
        compose.onNodeWithText("Lucía ya confirmó").assertDoesNotExist()
    }

    @Test fun aScanOfAnotherExchangeOffersToScanAgainOrType() {
        var again = false
        var type = false
        show(
            state(ClosingMode.SCAN).copy(scanError = true),
            ClosingActions(onScanInstead = { again = true }, onTypeInstead = { type = true }),
        )
        compose.onNodeWithText("Este código no es de este intercambio").assertIsDisplayed()
        compose.onNodeWithText("Volver a escanear").performClick()
        compose.runOnIdle { assertEquals(true, again) }
        compose.onAllNodesWithText("Escribir el código")[1].performClick()
        compose.runOnIdle { assertEquals(true, type) }
    }

    @Test fun afterConfirmingFirstItWaitsForTheOther() {
        show(state(ClosingMode.TYPE, fixed.copy(status = ExchangeStatus.CLOSING, confirmedBy = setOf(ExchangeRole.OWNER))))
        compose.onNodeWithText("Esperando a Lucía").assertIsDisplayed()
        compose.onNodeWithText("Confirmaste el intercambio").assertIsDisplayed()
        compose.onNodeWithText("Esperando que Lucía confirme…").assertIsDisplayed()
        compose.onNodeWithText("Volver al hilo").assertIsDisplayed()
    }

    @Test fun completedCelebratesAndOffersRating() {
        var rated = false
        var exchanges = false
        show(
            state(ClosingMode.SHOW, fixed.copy(status = ExchangeStatus.COMPLETED)),
            ClosingActions(onRate = { rated = true }, onOpenExchanges = { exchanges = true }),
        )
        compose.onNodeWithText("¡Trueque completado!").assertIsDisplayed()
        compose.onNodeWithText("Tú y Lucía confirmaron el intercambio. ¡Que lo disfruten!").assertIsDisplayed()
        compose.onNodeWithText("Entregaste: Bicicleta").assertExists()
        compose.onNodeWithText("Calificar a Lucía").performClick()
        compose.onNodeWithText("Ir a Intercambios").performClick()
        compose.runOnIdle {
            assertEquals(true, rated)
            assertEquals(true, exchanges)
        }
    }

    @Test fun aCloseSavedOfflineSaysItWillBeSent() {
        show(state(ClosingMode.STATUS, fixed.copy(localClose = LocalCloseState.PENDING_SYNC)))
        compose.onNodeWithText("Cierre guardado").assertIsDisplayed()
        compose.onNodeWithText(
            "Estás sin conexión, pero verificamos el código de Lucía en tu teléfono. " +
                "Se enviará solo cuando vuelvas a tener conexión.",
        ).assertIsDisplayed()
        compose.onNodeWithText("Ir a Intercambios").assertIsDisplayed()
    }

    @Test fun aCloseThatFailedOffersRetryAndWriting() {
        var retried = false
        show(
            state(ClosingMode.STATUS, fixed.copy(localClose = LocalCloseState.SYNC_FAILED)),
            ClosingActions(onRetryClose = { retried = true }),
        )
        compose.onNodeWithText("No pudimos registrar el cierre").assertIsDisplayed()
        compose.onNodeWithText("Escribir a Lucía").assertIsDisplayed()
        compose.onNodeWithText("Reintentar").performClick()
        compose.runOnIdle { assertEquals(true, retried) }
    }

    private val closing = fixed.copy(status = ExchangeStatus.CLOSING, confirmedBy = setOf(ExchangeRole.PROPOSER))

    private fun confirmActionsCenterY(): Pair<Float, Float> {
        val notYet = compose.onNodeWithText("Todavía no").getUnclippedBoundsInRoot()
        val confirm = compose.onNodeWithText("Confirmar intercambio").getUnclippedBoundsInRoot()
        return ((notYet.top + notYet.bottom) / 2).value to ((confirm.top + confirm.bottom) / 2).value
    }

    @Test fun expandedConfirmationShowsADialogWithBothActions() {
        compose.setContent {
            MinkaTheme { ClosingContent(state(ClosingMode.SHOW, closing), ClosingActions(), zone = SampleZone, expanded = true) }
        }
        compose.onNode(isDialog()).assertExists()
        compose.onNodeWithText("Confirma el intercambio").assertIsDisplayed()
        val notYet = compose.onNodeWithText("Todavía no").assertIsDisplayed().getUnclippedBoundsInRoot()
        val confirm = compose.onNodeWithText("Confirmar intercambio").assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue(notYet.right <= confirm.left || notYet.bottom <= confirm.top)
    }

    @Test fun expandedConfirmationBodyAlignsActionsSideBySide() {
        val host = DpSize(600.dp, 500.dp)
        compose.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(host)) {
                MinkaTheme {
                    Box(Modifier.width(host.width)) {
                        ExpandedClosingPromptBody(
                            title = "Confirma el intercambio",
                            primary = PromptAction("Confirmar intercambio", {}),
                            secondary = PromptAction("Todavía no", {}),
                        ) {}
                    }
                }
            }
        }
        val notYet = compose.onNodeWithText("Todavía no").assertIsDisplayed().getUnclippedBoundsInRoot()
        val confirm = compose.onNodeWithText("Confirmar intercambio").assertIsDisplayed().getUnclippedBoundsInRoot()
        val (notYetY, confirmY) = confirmActionsCenterY()
        assertEquals("Actions should have the same vertical center", confirmY, notYetY, 1f)
        assertTrue("Secondary action should be before the primary on the same row", notYet.right <= confirm.left)
    }

    @Test fun onACompactWindowTheConfirmationStaysASheetWithStackedActions() {
        show(state(ClosingMode.SHOW, closing))
        compose.onNodeWithText("Confirma el intercambio").assertIsDisplayed()
        val (notYet, confirm) = confirmActionsCenterY()
        assertTrue(notYet > confirm + 20f)
    }

    @Test fun onAnExpandedWindowTheCodeSitsInACenteredPanel() {
        compose.setContent {
            ExpandedWindow {
                MinkaTheme {
                    ClosingContent(
                        state(ClosingMode.SHOW).copy(code = ClosingCode("ex", "MNK-TR-7KPW", "token")),
                        ClosingActions(),
                        zone = SampleZone,
                        expanded = true,
                    )
                }
            }
        }
        compose.onNodeWithContentDescription("Volver").assertInCenteredPanel(compose.onRoot())
    }
}
