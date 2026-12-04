package com.trinitybytes.minka.features.exchanges.application

import com.trinitybytes.minka.core.domain.Outcome
import com.trinitybytes.minka.features.exchanges.domain.ExchangeRole
import com.trinitybytes.minka.features.exchanges.domain.ExchangeStatus
import com.trinitybytes.minka.features.exchanges.domain.ExchangesError
import com.trinitybytes.minka.features.exchanges.presentation.FakeExchangesRepository
import com.trinitybytes.minka.features.exchanges.presentation.exchange
import java.time.Instant
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class GetReceivedProposalsTest {
    private val repository = FakeExchangesRepository()
    private val received = GetReceivedProposals(repository)

    @Test fun `returns only the unanswered proposals the viewer received for that listing, newest first`() =
        runTest {
            val first = Instant.parse("2026-11-01T10:00:00Z")
            repository.exchanges += exchange("old", requestedId = "l1", updatedAt = first)
            repository.exchanges += exchange("new", requestedId = "l1", updatedAt = first.plusSeconds(86_400))
            repository.exchanges += exchange("other-listing", requestedId = "l2")
            repository.exchanges += exchange("mine", viewerRole = ExchangeRole.PROPOSER, requestedId = "l1")
            repository.exchanges += exchange("answered", status = ExchangeStatus.COORDINATING, requestedId = "l1")
            val result = received("l1") as Outcome.Success
            assertEquals(listOf("new", "old"), result.value.map { it.id })
        }

    @Test fun `passes the failure through`() = runTest {
        repository.listFailure = ExchangesError.Offline
        assertEquals(Outcome.Failure(ExchangesError.Offline), received("l1"))
    }
}
