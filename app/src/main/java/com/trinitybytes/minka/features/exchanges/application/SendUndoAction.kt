package com.trinitybytes.minka.features.exchanges.application

import com.trinitybytes.minka.core.domain.Outcome
import com.trinitybytes.minka.features.exchanges.domain.ExchangesError
import com.trinitybytes.minka.features.exchanges.domain.ExchangesOutcome
import java.util.logging.Level
import java.util.logging.Logger
import kotlinx.coroutines.CancellationException

private val undoSendLogger = Logger.getLogger("ExchangesUndo")

/** A send can fail before reaching the repository's HTTP outcome, for example while reading the session. */
internal suspend fun <T> sendUndoAction(send: suspend () -> ExchangesOutcome<T>): ExchangesOutcome<T> = try {
    send()
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (failure: Exception) {
    undoSendLogger.log(Level.SEVERE, "Unexpected failure sending an exchange undo action", failure)
    Outcome.Failure(ExchangesError.Unexpected)
}
