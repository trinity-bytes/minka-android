package com.trinitybytes.minka.features.exchanges.application

import com.trinitybytes.minka.core.domain.Outcome
import com.trinitybytes.minka.features.exchanges.domain.ExchangesError
import com.trinitybytes.minka.features.exchanges.domain.isOfferable
import com.trinitybytes.minka.features.exchanges.presentation.propose.ProposeItems
import com.trinitybytes.minka.features.items.application.GetListingDetail
import com.trinitybytes.minka.features.items.application.GetMyListings
import com.trinitybytes.minka.features.items.domain.ItemsError
import com.trinitybytes.minka.features.items.domain.ListingStatus
import com.trinitybytes.minka.features.profile.presentation.listing
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LoadProposalContextTest {
    private val items = ProposeItems()
    private val loadContext = LoadProposalContext(GetListingDetail(items), GetMyListings(items))

    @Test fun `the listing asked for comes with the viewer's listings, active then reserved then paused`() = runTest {
        items.mine += listing("lamp", ListingStatus.PAUSED)
        items.mine += listing("drill", ListingStatus.RESERVED)
        items.mine += listing("cookbook")
        val context = (loadContext("bike") as Outcome.Success).value
        assertEquals("bike", context.listing.id)
        assertEquals(listOf("cookbook", "drill", "lamp"), context.mine.map { it.id })
        assertEquals(listOf(true, false, false), context.mine.map { it.isOfferable })
    }

    @Test fun `only an active listing can be offered`() {
        assertTrue(listing("a", ListingStatus.ACTIVE).isOfferable)
        ListingStatus.entries.filter { it != ListingStatus.ACTIVE }.forEach {
            assertFalse(it.name, listing("a", it).isOfferable)
        }
    }

    @Test fun `a failure reaches the caller as an exchanges error`() = runTest {
        val expected = mapOf(
            ItemsError.Offline to ExchangesError.Offline,
            ItemsError.Unauthorized to ExchangesError.Unauthorized,
            ItemsError.NotFound to ExchangesError.NotFound,
            ItemsError.Invalid to ExchangesError.Invalid,
            ItemsError.Unexpected to ExchangesError.Unexpected,
        )
        expected.forEach { (itemsError, exchangesError) ->
            items.failure = itemsError
            assertEquals(Outcome.Failure(exchangesError), loadContext("bike"))
        }
    }
}
