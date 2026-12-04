package com.trinitybytes.minka.features.exchanges.application

import com.trinitybytes.minka.core.domain.map
import com.trinitybytes.minka.features.exchanges.domain.Exchange
import com.trinitybytes.minka.features.exchanges.domain.ExchangeRole
import com.trinitybytes.minka.features.exchanges.domain.ExchangeStatus
import com.trinitybytes.minka.features.exchanges.domain.ExchangesOutcome
import com.trinitybytes.minka.features.exchanges.domain.ExchangesRepository
import javax.inject.Inject

/** The proposals the owner has not answered yet for one of their listings, newest first (4.03, finding 26). */
class GetReceivedProposals @Inject constructor(private val repository: ExchangesRepository) {
    suspend operator fun invoke(listingId: String): ExchangesOutcome<List<Exchange>> =
        repository.exchanges().map { loaded ->
            loaded.value
                .filter {
                    it.requested.id == listingId && it.viewerRole == ExchangeRole.OWNER &&
                        it.status == ExchangeStatus.PENDING
                }
                .sortedByDescending { it.createdAt }
        }
}
