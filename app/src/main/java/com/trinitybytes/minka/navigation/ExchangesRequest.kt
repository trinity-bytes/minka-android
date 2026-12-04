package com.trinitybytes.minka.navigation

import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** What another screen asks the Intercambios list to do when it switches to it. */
@Serializable
sealed interface ExchangesRequest {
    /** 6.27: Activos filtered by one of the viewer's listings, from 4.03 "Ver las N propuestas". */
    @Serializable
    data class FilterByListing(val listingId: String, val listingTitle: String) : ExchangesRequest

    /** 6.26: the owner declined in 6.07; the list sends it once the undo snackbar is gone. */
    @Serializable
    data class Reject(val exchangeId: String, val counterpartName: String) : ExchangesRequest

    /** 6.47: the rating was sent; the closed thread of [exchangeId] shows "Calificación enviada". */
    @Serializable
    data class Rated(val exchangeId: String) : ExchangesRequest
}

/** A request with the number that makes it new: the list handles each [id] once, also after recreation. */
@Serializable
data class ExchangesRequestEvent(val id: Int, val request: ExchangesRequest)

/** The latest request for the Intercambios list; null until a screen sends one. */
val LocalExchangesRequest = staticCompositionLocalOf<ExchangesRequestEvent?> { null }

internal val ExchangesRequestSaver = Saver<ExchangesRequestEvent?, String>(
    save = { event -> event?.let { Json.encodeToString(ExchangesRequestEvent.serializer(), it) } ?: "" },
    restore = { saved ->
        if (saved.isEmpty()) null else Json.decodeFromString(ExchangesRequestEvent.serializer(), saved)
    },
)
