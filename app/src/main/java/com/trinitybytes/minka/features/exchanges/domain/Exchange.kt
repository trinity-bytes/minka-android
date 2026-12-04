package com.trinitybytes.minka.features.exchanges.domain

import com.trinitybytes.minka.features.items.domain.ListingStatus
import com.trinitybytes.minka.features.items.domain.Reputation
import java.time.Duration
import java.time.Instant

/** How long a proposal waits for an answer before it becomes "Vencida" (D5). */
val PROPOSAL_LIFETIME: Duration = Duration.ofDays(7)

/** Which side of an exchange someone is on: the owner of the requested listing, or who proposed. */
enum class ExchangeRole {
    OWNER,
    PROPOSER,
    ;

    val other: ExchangeRole get() = if (this == OWNER) PROPOSER else OWNER
}

/**
 * The lifecycle of an exchange (flow 06). [PENDING] waits for the owner; accepting moves to [COORDINATING]
 * (listings "Reservada", D4); an accepted meeting makes it [MEETING_FIXED] ("Encuentro fijado"); the first
 * confirmation with the code makes it [CLOSING]; the second one [COMPLETED] ("Finalizado", listings traded).
 * The last four end it without a trade.
 */
enum class ExchangeStatus {
    PENDING,
    COORDINATING,
    MEETING_FIXED,
    CLOSING,
    COMPLETED,

    /** "Rechazada": the owner declined, or accepted another proposal for the same listing (D4). */
    REJECTED,

    /** "Retirada": the proposer withdrew while it was pending. */
    WITHDRAWN,

    /** "Vencida": nobody answered within [PROPOSAL_LIFETIME] (D5). */
    EXPIRED,

    /** "Cancelado": someone cancelled after it was accepted; the listings are "Activa" again. */
    CANCELLED,
    ;

    /** Accepted and not yet completed or cancelled: the listings are reserved. */
    val isCoordinating: Boolean get() = this == COORDINATING || this == MEETING_FIXED || this == CLOSING

    /** Nothing can change any more, except a rating after [COMPLETED]. */
    val isFinal: Boolean get() = this == COMPLETED || this == REJECTED || this == WITHDRAWN ||
        this == EXPIRED || this == CANCELLED
}

/** The status label of a row or thread, which depends on the viewer's side (finding 21). */
enum class ExchangeBadge {
    /** "Nueva": a proposal the owner has not answered. */
    NEW,

    /** "Enviada": the proposer's own pending proposal. */
    SENT,

    /** "En coordinación". */
    COORDINATING,

    /** "Encuentro fijado", also while the close waits for the second confirmation. */
    MEETING_FIXED,

    /** "Finalizado". */
    COMPLETED,

    /** "Rechazada". */
    REJECTED,

    /** "Retirada". */
    WITHDRAWN,

    /** "Vencida". */
    EXPIRED,

    /** "Cancelado". */
    CANCELLED,
}

/** The sections of 6.04 Activos, in display order, plus [HISTORY] for "Historial". */
enum class ExchangeGroup {
    /** "Por calificar": completed and the viewer has not rated yet (finding 18). */
    TO_RATE,

    /** "Por responder": the viewer must answer something. */
    TO_ANSWER,

    /** "En coordinación". */
    COORDINATING,

    /** "Esperando respuesta": the viewer's proposal waits for the owner. */
    WAITING,

    /** Ended exchanges. */
    HISTORY,
}

/** Someone taking part in an exchange, with their reputation (finding 8). */
data class Party(
    val id: String,
    val name: String,
    val reputation: Reputation = Reputation.None,
)

/**
 * A listing in an exchange: the one requested or one offered. [status] is its current status, null when the
 * owner deleted it after proposing.
 */
data class ExchangeListing(
    val id: String,
    val title: String,
    val cover: String,
    val status: ListingStatus?,
    /** Where it is offered; with the counterpart's listings it tells "Cerca de …" in 6.09. */
    val district: String? = null,
)

/** Where the two can meet: the catalog of safe points of 6.09 (finding 20, no map). */
data class SafePoint(
    val id: String,
    val name: String,
    val district: String,
    val address: String,
    /** Opening hours as shown, for example "8:00–20:00". */
    val hours: String,
    /** Why it is safe, for example "Comisaría a 100 m". */
    val note: String? = null,
)

enum class MeetingState {
    PROPOSED,
    ACCEPTED,
    WITHDRAWN,
}

/** A proposed place and time (6.10): only the other side may accept it, only its author may withdraw it. */
data class Meeting(
    val id: String,
    val point: SafePoint,
    val at: Instant,
    val proposedBy: ExchangeRole,
    val state: MeetingState,
)

/** Where an offline close stands on this device (6.15, finding 30); null when nothing waits to be sent. */
enum class LocalCloseState {
    /** "Pendiente de enviar": confirmed offline with a verified code, sent when the connection returns. */
    PENDING_SYNC,

    /** "No pudimos registrar el cierre": the server refused it or three attempts failed. */
    SYNC_FAILED,
}

/** One exchange as the signed-in viewer sees it. */
data class Exchange(
    val id: String,
    val requested: ExchangeListing,
    val offered: List<ExchangeListing>,
    val owner: Party,
    val proposer: Party,
    val viewerRole: ExchangeRole,
    val status: ExchangeStatus,
    val createdAt: Instant,
    val updatedAt: Instant,
    val meeting: Meeting? = null,
    /** Who already confirmed the close with the code (D1). */
    val confirmedBy: Set<ExchangeRole> = emptySet(),
    val viewerRated: Boolean = false,
    val counterpartRated: Boolean = false,
    val completedAt: Instant? = null,
    val blockedByViewer: Boolean = false,
    val blockedByCounterpart: Boolean = false,
    val lastMessage: Message? = null,
    val localClose: LocalCloseState? = null,
    /** The counterpart's messages since the viewer last opened the thread (the count on a 6.04 row). */
    val unreadCount: Int = 0,
) {
    val counterpart: Party get() = if (viewerRole == ExchangeRole.OWNER) proposer else owner

    /** When a pending proposal turns "Vencida" (D5). */
    val expiresAt: Instant get() = createdAt.plus(PROPOSAL_LIFETIME)

    val isBlocked: Boolean get() = blockedByViewer || blockedByCounterpart

    /** The district of the counterpart's listings, for the "Cerca de …" safe points (6.09); null if unknown. */
    val counterpartDistrict: String?
        get() = (if (viewerRole == ExchangeRole.OWNER) offered else listOf(requested))
            .firstNotNullOfOrNull { it.district?.takeIf(String::isNotBlank) }

    /** The thread shows no composer: the exchange ended or one of the two blocked the other (D8). */
    val isReadOnly: Boolean get() = isBlocked || status.isFinal

    val badge: ExchangeBadge get() = when (status) {
        ExchangeStatus.PENDING -> if (viewerRole == ExchangeRole.OWNER) ExchangeBadge.NEW else ExchangeBadge.SENT
        ExchangeStatus.COORDINATING -> ExchangeBadge.COORDINATING
        ExchangeStatus.MEETING_FIXED, ExchangeStatus.CLOSING -> ExchangeBadge.MEETING_FIXED
        ExchangeStatus.COMPLETED -> ExchangeBadge.COMPLETED
        ExchangeStatus.REJECTED -> ExchangeBadge.REJECTED
        ExchangeStatus.WITHDRAWN -> ExchangeBadge.WITHDRAWN
        ExchangeStatus.EXPIRED -> ExchangeBadge.EXPIRED
        ExchangeStatus.CANCELLED -> ExchangeBadge.CANCELLED
    }

    /** Whether the viewer has to do something: what the navigation badge counts (D7). */
    val needsAction: Boolean get() = !isBlocked && when (status) {
        ExchangeStatus.PENDING -> viewerRole == ExchangeRole.OWNER
        ExchangeStatus.COORDINATING -> meeting?.state == MeetingState.PROPOSED && meeting.proposedBy != viewerRole
        ExchangeStatus.CLOSING -> viewerRole !in confirmedBy
        ExchangeStatus.COMPLETED -> !viewerRated
        else -> false
    }

    /** 6.07: the owner answers a pending proposal with "Rechazar" or "Aceptar". */
    val canAnswer: Boolean get() = viewerRole == ExchangeRole.OWNER && status == ExchangeStatus.PENDING && !isBlocked

    /** 6.31: the proposer may withdraw the proposal while it is pending. */
    val canWithdraw: Boolean get() = viewerRole == ExchangeRole.PROPOSER && status == ExchangeStatus.PENDING && !isBlocked

    /** 6.39: "Cancelar intercambio" once accepted and until it completes (finding 13). */
    val canCancel: Boolean get() = status.isCoordinating

    /** 6.10: the counterpart's meeting proposal, which the viewer may accept or change. */
    val canAnswerMeeting: Boolean
        get() = hasProposedMeeting && meeting?.proposedBy != viewerRole

    /** 6.34: the viewer's own meeting proposal, waiting for the counterpart. */
    val isMeetingWaiting: Boolean
        get() = hasProposedMeeting && meeting?.proposedBy == viewerRole

    private val hasProposedMeeting: Boolean
        get() = status == ExchangeStatus.COORDINATING && !isBlocked && meeting?.state == MeetingState.PROPOSED

    /** 6.37: the accepted meeting is pinned and "Cerrar el intercambio" is the primary action. */
    val isMeetingFixed: Boolean get() = canClose && !isBlocked

    /** The close (6.12–6.15) can run: the meeting is fixed or the first confirmation is in. */
    val canClose: Boolean get() = status == ExchangeStatus.MEETING_FIXED || status == ExchangeStatus.CLOSING

    val group: ExchangeGroup get() = when {
        status == ExchangeStatus.COMPLETED && !viewerRated && !isBlocked -> ExchangeGroup.TO_RATE
        status.isFinal -> ExchangeGroup.HISTORY
        needsAction -> ExchangeGroup.TO_ANSWER
        status == ExchangeStatus.PENDING -> ExchangeGroup.WAITING
        else -> ExchangeGroup.COORDINATING
    }
}

/** The exchanges that need the viewer, for the badge on the Intercambios destination (D7). */
fun List<Exchange>.needsActionCount(): Int = count { it.needsAction }

/** One exchange with its conversation (the single thread screen of finding 15). */
data class ExchangeThread(
    val exchange: Exchange,
    /** Oldest first. */
    val messages: List<Message>,
    /** When the counterpart last opened the thread, for "Leído" (finding 5); null if never. */
    val counterpartReadAt: Instant? = null,
)
