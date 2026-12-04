package com.trinitybytes.minka.features.exchanges.presentation.closing

import com.trinitybytes.minka.features.exchanges.domain.ExchangeStatus
import com.trinitybytes.minka.features.exchanges.domain.LocalCloseState
import com.trinitybytes.minka.features.exchanges.presentation.exchange
import org.junit.Assert.assertEquals
import org.junit.Test

class OfflineStageIndependentTest {
    @Test fun confirmedOnServerReplacesOfflineWaitingWithoutLeavingTheScreen() {
        val pending = ClosingUiState(mode = ClosingMode.SCAN, savedOffline = true,
            exchange = exchange("ex", status = ExchangeStatus.MEETING_FIXED)
                .copy(localClose = LocalCloseState.PENDING_SYNC))
        assertEquals(ClosingStage.SAVED_OFFLINE, pending.stage)
        val synced = pending.copy(exchange = pending.exchange!!.copy(
            localClose = null, status = ExchangeStatus.COMPLETED))
        assertEquals(ClosingStage.COMPLETED, synced.stage)
    }
}
