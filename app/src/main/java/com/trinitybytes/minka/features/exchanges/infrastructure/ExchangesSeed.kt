package com.trinitybytes.minka.features.exchanges.infrastructure

import com.trinitybytes.minka.features.exchanges.domain.ClosingCodes
import com.trinitybytes.minka.features.exchanges.domain.ClosingTokens
import com.trinitybytes.minka.features.exchanges.domain.ExchangeRole
import com.trinitybytes.minka.features.exchanges.domain.ExchangeRole.OWNER
import com.trinitybytes.minka.features.exchanges.domain.ExchangeRole.PROPOSER
import com.trinitybytes.minka.features.exchanges.domain.ExchangeStatus
import com.trinitybytes.minka.features.exchanges.domain.MeetingState
import com.trinitybytes.minka.features.exchanges.domain.SystemEvent
import com.trinitybytes.minka.features.items.infrastructure.Ana
import com.trinitybytes.minka.features.items.infrastructure.Carlos
import com.trinitybytes.minka.features.items.infrastructure.Diego
import com.trinitybytes.minka.features.items.infrastructure.Lucia
import com.trinitybytes.minka.features.items.infrastructure.Maria
import com.trinitybytes.minka.features.items.infrastructure.Neighbor
import com.trinitybytes.minka.features.items.infrastructure.Rosa
import com.trinitybytes.minka.features.items.infrastructure.seedListings
import kotlin.random.Random

private const val HOUR = 3_600_000L
private const val DAY = 24 * HOUR

/** The safe points catalog of 6.09 (finding 20): public, staffed places near the seeded districts. */
internal val SAFE_POINTS = listOf(
    SafePointDto(
        "point-kennedy", "Parque Kennedy", "Miraflores", "Av. José Larco cdra. 1", "6:00–22:00",
        "Serenazgo en el parque",
    ),
    SafePointDto(
        "point-larcomar", "Centro comercial Larcomar", "Miraflores", "Malecón de la Reserva 610", "10:00–22:00",
        "Seguridad privada",
    ),
    SafePointDto(
        "point-comisaria-miraflores", "Comisaría de Miraflores", "Miraflores", "Calle Juan Fanning 450",
        "Abierta 24 h", "Comisaría",
    ),
    SafePointDto(
        "point-olivar", "Parque El Olivar", "San Isidro", "Av. La República s/n", "6:00–20:00",
        "Comisaría a 100 m",
    ),
    SafePointDto(
        "point-municipal-barranco", "Parque Municipal de Barranco", "Barranco", "Av. Pedro de Osma 102",
        "6:00–22:00", "Serenazgo en el parque",
    ),
    SafePointDto(
        "point-jockey", "Jockey Plaza", "Santiago de Surco", "Av. Javier Prado Este 4200", "10:00–22:00",
        "Seguridad privada",
    ),
)

/**
 * The exchanges every fresh install starts with: at least one for the demo account `user-ana` in every state of
 * flow 06, with the seeded neighbors and listings of the items seed. The listings' statuses there agree with
 * these exchanges (reserved while coordinating, traded once completed). Dates count back from [now].
 */
@Suppress("LongMethod")
internal fun seedExchanges(now: Long, random: Random): List<StoredExchange> {
    val seed = SeedFactory(now, random)
    return listOf(
        // Nueva (owner): two proposals for the same bike, so accepting one shows D4's automatic decline.
        seed.exchange("ex-seed-new-lucia", "seed-ana-bike", listOf("seed-table"), Ana, Lucia, 1 * DAY) {
            event(SystemEvent.PROPOSED, PROPOSER, it)
            text(PROPOSER, "¡Hola Ana! Me encanta tu bicicleta. ¿Te interesa mi mesa?", it + 1)
        },
        seed.exchange("ex-seed-new-carlos", "seed-ana-bike", listOf("seed-urban-bike"), Ana, Carlos, 2 * DAY) {
            event(SystemEvent.PROPOSED, PROPOSER, it)
        },
        // Enviada (proposer), one day before it turns "Vencida".
        seed.exchange("ex-seed-sent", "seed-stories", listOf("seed-ana-bike"), Rosa, Ana, 6 * DAY) {
            event(SystemEvent.PROPOSED, PROPOSER, it)
            text(PROPOSER, "Hola Rosa, ¿te animas a cambiar tus cuentos por mi bicicleta?", it + 1)
        },
        // En coordinación (proposer): accepted, no meeting yet.
        seed.exchange(
            "ex-seed-coordinating", "seed-lucia-lamp", listOf("seed-ana-books"), Lucia, Ana, 3 * DAY,
            ExchangeStatus.COORDINATING,
        ) {
            event(SystemEvent.PROPOSED, PROPOSER, it)
            event(SystemEvent.ACCEPTED, OWNER, it + DAY)
            text(OWNER, "¡Trato hecho! ¿Dónde te queda mejor encontrarnos?", it + DAY + 1)
        },
        // En coordinación with a meeting Carlos proposed: Ana has to answer.
        seed.exchange(
            "ex-seed-meeting-proposed", "seed-ana-plant", listOf("seed-carlos-tools"), Ana, Carlos, 4 * DAY,
            ExchangeStatus.COORDINATING,
        ) {
            event(SystemEvent.PROPOSED, PROPOSER, it)
            event(SystemEvent.ACCEPTED, OWNER, it + DAY)
            meeting = StoredMeeting("$id-meet1", "point-kennedy", now + DAY + 4 * HOUR, PROPOSER, MeetingState.PROPOSED)
            event(SystemEvent.MEETING_PROPOSED, PROPOSER, it + 2 * DAY)
        },
        // Encuentro fijado (proposer).
        seed.exchange(
            "ex-seed-meeting-fixed", "seed-diego-helmet", listOf("seed-ana-lamp"), Diego, Ana, 5 * DAY,
            ExchangeStatus.MEETING_FIXED,
        ) {
            event(SystemEvent.PROPOSED, PROPOSER, it)
            event(SystemEvent.ACCEPTED, OWNER, it + DAY)
            meeting = StoredMeeting("$id-meet1", "point-olivar", now + 2 * DAY, OWNER, MeetingState.ACCEPTED)
            event(SystemEvent.MEETING_PROPOSED, OWNER, it + 2 * DAY)
            event(SystemEvent.MEETING_ACCEPTED, PROPOSER, it + 2 * DAY + HOUR)
        },
        // Cierre: Lucía already confirmed with the code, Ana still has to.
        seed.exchange(
            "ex-seed-closing", "seed-ana-chair", listOf("seed-lucia-vase"), Ana, Lucia, 6 * DAY,
            ExchangeStatus.CLOSING,
        ) {
            event(SystemEvent.PROPOSED, PROPOSER, it)
            event(SystemEvent.ACCEPTED, OWNER, it + DAY)
            meeting = StoredMeeting("$id-meet1", "point-larcomar", now - 2 * HOUR, OWNER, MeetingState.ACCEPTED)
            event(SystemEvent.MEETING_ACCEPTED, PROPOSER, it + 2 * DAY)
            confirmedBy.add(PROPOSER)
            event(SystemEvent.CLOSE_CONFIRMED, PROPOSER, now - HOUR)
        },
        // Finalizado, "Por calificar": Rosa rated, Ana did not (Rosa's review waits, D9).
        seed.exchange(
            "ex-seed-to-rate", "seed-ana-jacket", listOf("seed-rosa-cookbook"), Ana, Rosa, 9 * DAY,
            ExchangeStatus.COMPLETED,
        ) {
            event(SystemEvent.PROPOSED, PROPOSER, it)
            event(SystemEvent.ACCEPTED, OWNER, it + DAY)
            completeAt(now - DAY)
        },
        // Finalizado and rated by both (Historial).
        seed.exchange(
            "ex-seed-completed", "seed-maria-plant", listOf("seed-ana-radio"), Maria, Ana, 30 * DAY,
            ExchangeStatus.COMPLETED,
        ) {
            event(SystemEvent.PROPOSED, PROPOSER, it)
            event(SystemEvent.ACCEPTED, OWNER, it + DAY)
            completeAt(now - 20 * DAY)
        },
        seed.exchange(
            "ex-seed-rejected", "seed-mtb", listOf("seed-ana-bike"), Diego, Ana, 10 * DAY, ExchangeStatus.REJECTED,
        ) {
            event(SystemEvent.PROPOSED, PROPOSER, it)
            event(SystemEvent.REJECTED, OWNER, it + DAY)
        },
        seed.exchange(
            "ex-seed-withdrawn", "seed-guitar", listOf("seed-ana-bike"), Carlos, Ana, 11 * DAY,
            ExchangeStatus.WITHDRAWN,
        ) {
            event(SystemEvent.PROPOSED, PROPOSER, it)
            event(SystemEvent.WITHDRAWN, PROPOSER, it + HOUR)
        },
        seed.exchange(
            "ex-seed-expired", "seed-novels", listOf("seed-ana-bike"), Rosa, Ana, 12 * DAY, ExchangeStatus.EXPIRED,
        ) {
            event(SystemEvent.PROPOSED, PROPOSER, it)
            event(SystemEvent.EXPIRED, null, it + 7 * DAY)
        },
        seed.exchange(
            "ex-seed-cancelled", "seed-beginner-guitar", listOf("seed-ana-bike"), Maria, Ana, 15 * DAY,
            ExchangeStatus.CANCELLED,
        ) {
            event(SystemEvent.PROPOSED, PROPOSER, it)
            event(SystemEvent.ACCEPTED, OWNER, it + DAY)
            event(SystemEvent.CANCELLED, OWNER, it + 2 * DAY)
        },
    )
}

/**
 * The reviews behind the seeded reputations: Lucía, Carlos and María reach the three reviews an average needs
 * (D9); Rosa has one ("Sin reseñas aún"); Diego none. The two of `ex-seed-completed` are revealed (both rated);
 * Rosa's review of Ana in `ex-seed-to-rate` stays hidden until Ana rates or seven days pass.
 */
internal fun seedReviews(now: Long): List<StoredReview> {
    fun review(exchange: String, author: Neighbor, subject: Neighbor, stars: Int, comment: String?, daysAgo: Long) =
        StoredReview(
            exchangeId = exchange,
            authorId = author.id,
            authorName = author.name,
            subjectId = subject.id,
            stars = stars,
            comment = comment,
            tags = if (stars >= 4) listOf("Puntual", "Amable") else emptyList(),
            createdAt = now - daysAgo * DAY,
            completedAt = now - daysAgo * DAY,
        )
    return listOf(
        review("ex-old-1", Carlos, Lucia, 5, "Muy puntual y amable.", 60),
        review("ex-old-2", Rosa, Lucia, 5, "Todo tal cual las fotos.", 50),
        review("ex-old-3", Diego, Lucia, 4, null, 40),
        review("ex-old-4", Maria, Lucia, 5, "¡Excelente intercambio!", 35),
        review("ex-old-5", Rosa, Lucia, 5, null, 30),
        review("ex-old-6", Lucia, Carlos, 4, "Llegó a tiempo.", 45),
        review("ex-old-7", Maria, Carlos, 5, null, 42),
        review("ex-old-8", Diego, Carlos, 4, null, 38),
        review("ex-old-9", Lucia, Maria, 5, "Muy amable.", 33),
        review("ex-old-10", Carlos, Maria, 4, null, 28),
        review("ex-old-11", Diego, Rosa, 5, null, 25),
        review("ex-seed-completed", Maria, Ana, 5, "Ana fue muy puntual.", 19),
        review("ex-seed-completed", Ana, Maria, 5, "Las suculentas están preciosas.", 19),
        review("ex-seed-to-rate", Rosa, Ana, 5, "¡Gracias por la casaca!", 1).copy(completedAt = now - DAY),
        review("ex-old-2", Lucia, Rosa, 4, null, 50),
    )
}

/** Completed exchanges per person, for "23 intercambios" (D11) next to the average. */
internal fun seedExchangeCounts(): Map<String, Int> = mapOf(
    Lucia.id to 23,
    Carlos.id to 7,
    Maria.id to 5,
    Rosa.id to 3,
    Diego.id to 1,
    Ana.id to 2,
)

private class SeedFactory(private val now: Long, private val random: Random) {
    private val listings = seedListings(now).associateBy { it.id }

    @Suppress("LongParameterList")
    fun exchange(
        id: String,
        listingId: String,
        offeredIds: List<String>,
        owner: Neighbor,
        proposer: Neighbor,
        age: Long,
        status: ExchangeStatus = ExchangeStatus.PENDING,
        history: StoredExchange.(Long) -> Unit,
    ): StoredExchange {
        val createdAt = now - age
        val code = ClosingCodes.generate(random)
        return StoredExchange(
            id = id,
            listing = ref(listingId),
            offered = offeredIds.map(::ref),
            ownerId = owner.id,
            ownerName = owner.name,
            proposerId = proposer.id,
            proposerName = proposer.name,
            status = status,
            createdAt = createdAt,
            updatedAt = createdAt,
            code = code,
            key = ClosingTokens.newKey(random),
        ).apply { history(createdAt) }
    }

    private fun ref(id: String): StoredListingRef {
        val listing = listings.getValue(id)
        return StoredListingRef(id, listing.draft.title, listing.draft.photos.first())
    }
}

private fun StoredExchange.completeAt(at: Long) {
    confirmedBy.addAll(ExchangeRole.entries)
    event(SystemEvent.CLOSE_CONFIRMED, PROPOSER, at - HOUR)
    event(SystemEvent.CLOSE_CONFIRMED, OWNER, at)
    event(SystemEvent.COMPLETED, null, at)
    completedAt = at
}
