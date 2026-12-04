package com.trinitybytes.minka.features.exchanges.application

import com.trinitybytes.minka.core.domain.Outcome
import com.trinitybytes.minka.features.exchanges.domain.ExchangesError
import com.trinitybytes.minka.features.exchanges.domain.ExchangesOutcome
import com.trinitybytes.minka.features.exchanges.domain.ProposalContext
import com.trinitybytes.minka.features.items.application.GetListingDetail
import com.trinitybytes.minka.features.items.application.GetMyListings
import com.trinitybytes.minka.features.items.domain.ItemsError
import com.trinitybytes.minka.features.items.domain.ListingStatus
import javax.inject.Inject
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

/**
 * The listing and the viewer's own listings that 6.01 shows, fetched together. The first failure wins, in the
 * order listing, active, reserved, paused, and reaches the screen as an [ExchangesError] so it never sees items errors.
 */
class LoadProposalContext @Inject constructor(
    private val getListingDetail: GetListingDetail,
    private val getMyListings: GetMyListings,
) {
    suspend operator fun invoke(listingId: String): ExchangesOutcome<ProposalContext> = coroutineScope {
        val listing = async { getListingDetail(listingId) }
        val lists = ORDER.map { status -> async { getMyListings(status) } }
        val detail = listing.await()
        val mine = lists.map { it.await() }
        val failure = (listOf(detail) + mine).filterIsInstance<Outcome.Failure<ItemsError>>().firstOrNull()
        when {
            failure != null -> Outcome.Failure(failure.error.toExchangesError())
            detail !is Outcome.Success -> Outcome.Failure(ExchangesError.Unexpected)
            else -> Outcome.Success(
                ProposalContext(detail.value.value, mine.flatMap { (it as Outcome.Success).value.value }),
            )
        }
    }

    private fun ItemsError.toExchangesError(): ExchangesError = when (this) {
        ItemsError.Offline -> ExchangesError.Offline
        ItemsError.Unauthorized -> ExchangesError.Unauthorized
        ItemsError.NotFound -> ExchangesError.NotFound
        ItemsError.Invalid -> ExchangesError.Invalid
        ItemsError.Unexpected -> ExchangesError.Unexpected
    }

    private companion object {
        val ORDER = listOf(ListingStatus.ACTIVE, ListingStatus.RESERVED, ListingStatus.PAUSED)
    }
}
