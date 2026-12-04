package com.trinitybytes.minka.features.exchanges.domain

import com.trinitybytes.minka.features.items.domain.Listing
import com.trinitybytes.minka.features.items.domain.ListingStatus

/** What 6.01 needs: the listing asked for and the viewer's own listings, active ones first. */
data class ProposalContext(val listing: Listing, val mine: List<Listing>)

/** Only an active listing can be offered; reserved and paused ones show disabled with their status (28). */
val Listing.isOfferable: Boolean get() = status == ListingStatus.ACTIVE
