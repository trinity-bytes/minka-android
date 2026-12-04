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

/** Saturday 5 Dec 2026, 10:30 in Lima: the "now" of the thread samples. */
val SampleZone: java.time.ZoneId = java.time.ZoneId.of("America/Lima")
val SampleNow: java.time.ZonedDateTime = java.time.ZonedDateTime.of(2026, 12, 5, 10, 30, 0, 0, SampleZone)

/** A loaded thread as the ViewModel would present it, with the chat rows built the same way. */
fun threadState(
    exchange: Exchange,
    messages: List<com.trinitybytes.minka.features.exchanges.domain.Message> = emptyList(),
    outgoing: List<com.trinitybytes.minka.features.exchanges.domain.OutgoingMessage> = emptyList(),
    readAt: Instant? = null,
    draft: String = "",
) = com.trinitybytes.minka.features.exchanges.presentation.thread.ThreadUiState(
    loading = false,
    thread = com.trinitybytes.minka.features.exchanges.domain.ExchangeThread(exchange, messages, readAt),
    draft = draft,
    timeline = com.trinitybytes.minka.features.exchanges.presentation.thread.chatTimeline(
        messages, outgoing, exchange.viewerRole, readAt, SampleZone,
    ),
    suggestions = com.trinitybytes.minka.features.exchanges.presentation.thread.chatSuggestions(
        exchange, SampleNow.toLocalDate(), SampleZone, draft,
    ),
    templates = com.trinitybytes.minka.features.exchanges.presentation.thread.chatTemplates(
        exchange, SampleNow.toLocalDate(), SampleZone,
    ),
    contactWarning = com.trinitybytes.minka.features.exchanges.domain.ContactData.detect(draft),
    now = SampleNow,
)
