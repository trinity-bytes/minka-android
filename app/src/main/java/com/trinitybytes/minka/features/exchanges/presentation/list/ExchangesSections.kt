package com.trinitybytes.minka.features.exchanges.presentation.list

import com.trinitybytes.minka.features.exchanges.domain.Exchange
import com.trinitybytes.minka.features.exchanges.domain.ExchangeGroup
import com.trinitybytes.minka.features.exchanges.domain.ExchangeRole
import java.time.YearMonth
import java.time.ZoneId

/** One group of 6.04 Activos ("Por calificar", "Por responder"…) with its exchanges, most recent first. */
data class ExchangeSection(val group: ExchangeGroup, val exchanges: List<Exchange>)

/** One month of 6.05 Historial. */
data class HistoryMonth(val month: YearMonth, val exchanges: List<Exchange>)

/** A listing the Activos tab is narrowed to (6.27): its received proposals only. */
data class ListingFilter(val listingId: String, val title: String)

/**
 * The Activos groups in display order, without empty ones (6.04). With [filter], only the proposals the viewer
 * received for that listing (6.27).
 */
fun activeSections(exchanges: List<Exchange>, filter: ListingFilter? = null): List<ExchangeSection> {
    val shown = exchanges
        .filter { it.group != ExchangeGroup.HISTORY }
        .filter { filter == null || (it.viewerRole == ExchangeRole.OWNER && it.requested.id == filter.listingId) }
        .sortedByDescending { it.updatedAt }
    return ExchangeGroup.entries
        .filter { it != ExchangeGroup.HISTORY }
        .mapNotNull { group ->
            shown.filter { it.group == group }.takeIf { it.isNotEmpty() }?.let { ExchangeSection(group, it) }
        }
}

/**
 * Every ended exchange by month of its last change, most recent first (6.05); an unrated completed one is
 * also in "Por calificar".
 */
fun historyMonths(exchanges: List<Exchange>, zone: ZoneId): List<HistoryMonth> = exchanges
    .filter { it.status.isFinal }
    .sortedByDescending { it.updatedAt }
    .groupBy { YearMonth.from(it.updatedAt.atZone(zone)) }
    .map { (month, items) -> HistoryMonth(month, items) }

/** A completed exchange the viewer has not rated: its row shows "Calificar" in Activos and Historial (18). */
val Exchange.canRate: Boolean get() = group == ExchangeGroup.TO_RATE
