package com.trinitybytes.minka.navigation

import androidx.compose.runtime.saveable.Saver

/**
 * A request from outside the shell to open the detail of [listingId] (5.10 "Ver publicación"), with the
 * number that makes it new: the shell handles each [id] once, also after recreation.
 */
data class OpenListingEvent(val id: Int, val listingId: String)

internal val OpenListingEventSaver = Saver<OpenListingEvent?, String>(
    save = { event -> event?.let { "${it.id}:${it.listingId}" } ?: "" },
    restore = { saved ->
        if (saved.isEmpty()) null else OpenListingEvent(saved.substringBefore(':').toInt(), saved.substringAfter(':'))
    },
)
