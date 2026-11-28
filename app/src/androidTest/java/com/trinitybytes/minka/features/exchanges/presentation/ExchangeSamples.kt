package com.trinitybytes.minka.features.exchanges.presentation

import com.trinitybytes.minka.features.exchanges.domain.Exchange
import com.trinitybytes.minka.features.exchanges.domain.ExchangeListing
import com.trinitybytes.minka.features.exchanges.domain.ExchangeRole
import com.trinitybytes.minka.features.exchanges.domain.ExchangeStatus
import com.trinitybytes.minka.features.exchanges.domain.Party
import com.trinitybytes.minka.features.items.domain.ListingStatus
import java.time.Instant

/** An exchange seen by Ana; by default Lucía M. proposes her Mesa for Ana's Bicicleta. */
fun exchange(
    id: String,
    status: ExchangeStatus = ExchangeStatus.PENDING,
    viewerRole: ExchangeRole = ExchangeRole.OWNER,
    requestedId: String = "bike",
    updatedAt: Instant = Instant.parse("2026-11-26T10:24:00Z"),
    viewerRated: Boolean = false,
    unreadCount: Int = 0,
    counterpart: Party = Party("lucia", "Lucía M."),
): Exchange {
    val ana = Party("ana", "Ana Q.")
    return Exchange(
        id = id,
        requested = ExchangeListing(requestedId, "Bicicleta", "none", ListingStatus.ACTIVE),
        offered = listOf(ExchangeListing("table-$id", "Mesa", "none", ListingStatus.ACTIVE)),
        owner = if (viewerRole == ExchangeRole.OWNER) ana else counterpart,
        proposer = if (viewerRole == ExchangeRole.OWNER) counterpart else ana,
        viewerRole = viewerRole,
        status = status,
        createdAt = updatedAt,
        updatedAt = updatedAt,
        viewerRated = viewerRated,
        unreadCount = unreadCount,
    )
}
