package com.trinitybytes.minka.navigation

import androidx.compose.runtime.saveable.Saver

/**
 * A request from outside the shell to open the detail of [listingId] (5.10 "Ver publicación"). The holder
 * keeps it until the shell reports it handled and then drops it, so it is opened once.
 */
data class OpenListingEvent(val listingId: String)

internal val OpenListingEventSaver = Saver<OpenListingEvent?, String>(
    save = { event -> event?.listingId ?: "" },
    restore = { saved -> if (saved.isEmpty()) null else OpenListingEvent(saved) },
)
