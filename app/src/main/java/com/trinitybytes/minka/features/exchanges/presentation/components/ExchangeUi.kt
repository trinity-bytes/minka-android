package com.trinitybytes.minka.features.exchanges.presentation.components

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.trinitybytes.minka.R
import com.trinitybytes.minka.core.designsystem.component.MinkaBadgeTone
import com.trinitybytes.minka.features.exchanges.domain.Exchange
import com.trinitybytes.minka.features.exchanges.domain.ExchangeBadge
import com.trinitybytes.minka.features.exchanges.domain.ExchangeListing
import com.trinitybytes.minka.features.exchanges.domain.ExchangeRole
import com.trinitybytes.minka.features.exchanges.domain.ExchangeStatus
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/** Peruvian Spanish: CLDR gives "setiembre" and "set." (finding 38). */
val PeruLocale: Locale = Locale.forLanguageTag("es-PE")

/** The label of a status badge, one vocabulary in the list, the thread and 6.03 (finding 21). */
@get:StringRes
val ExchangeBadge.labelRes: Int get() = when (this) {
    ExchangeBadge.NEW -> R.string.exchange_badge_new
    ExchangeBadge.SENT -> R.string.exchange_badge_sent
    ExchangeBadge.COORDINATING -> R.string.exchange_badge_coordinating
    ExchangeBadge.MEETING_FIXED -> R.string.exchange_badge_meeting_fixed
    ExchangeBadge.COMPLETED -> R.string.exchange_badge_completed
    ExchangeBadge.REJECTED -> R.string.exchange_badge_rejected
    ExchangeBadge.WITHDRAWN -> R.string.exchange_badge_withdrawn
    ExchangeBadge.EXPIRED -> R.string.exchange_badge_expired
    ExchangeBadge.CANCELLED -> R.string.exchange_badge_cancelled
}

/**
 * Finding 21 tones: "Nueva" amber; "Encuentro fijado" and "Finalizado" brand; "Rechazada" and "Cancelado"
 * error; the rest neutral ("Vencida" and "Retirada" are neutral in 6.05 and 6.32).
 */
val ExchangeBadge.tone: MinkaBadgeTone get() = when (this) {
    ExchangeBadge.NEW -> MinkaBadgeTone.Amber
    ExchangeBadge.MEETING_FIXED, ExchangeBadge.COMPLETED -> MinkaBadgeTone.Brand
    ExchangeBadge.REJECTED, ExchangeBadge.CANCELLED -> MinkaBadgeTone.Error
    ExchangeBadge.SENT, ExchangeBadge.COORDINATING, ExchangeBadge.WITHDRAWN, ExchangeBadge.EXPIRED ->
        MinkaBadgeTone.Neutral
}

/** The four steps of the Exchange stepper (Figma `516:332`). */
enum class ExchangeStep(@StringRes val labelRes: Int) {
    PROPOSAL(R.string.exchange_step_proposal),
    COORDINATION(R.string.exchange_step_coordination),
    CLOSING(R.string.exchange_step_closing),
    RATING(R.string.exchange_step_rating),
}

/** Where an exchange stands on the stepper: [current] is the step in progress; [allDone] is Step=Completado. */
data class StepperState(val current: ExchangeStep, val allDone: Boolean = false)

/** Pending and its endings stay on Propuesta; accepted ones walk the steps; rated completed ones are all done. */
fun Exchange.stepperState(): StepperState = when (status) {
    ExchangeStatus.PENDING, ExchangeStatus.REJECTED, ExchangeStatus.WITHDRAWN, ExchangeStatus.EXPIRED ->
        StepperState(ExchangeStep.PROPOSAL)
    ExchangeStatus.COORDINATING, ExchangeStatus.MEETING_FIXED, ExchangeStatus.CANCELLED ->
        StepperState(ExchangeStep.COORDINATION)
    ExchangeStatus.CLOSING -> StepperState(ExchangeStep.CLOSING)
    ExchangeStatus.COMPLETED -> if (viewerRated) {
        StepperState(ExchangeStep.RATING, allDone = true)
    } else {
        StepperState(ExchangeStep.RATING)
    }
}

/** What the viewer gives in this exchange: their listing as owner, their offered listings as proposer. */
val Exchange.viewerGives: List<ExchangeListing>
    get() = if (viewerRole == ExchangeRole.OWNER) listOf(requested) else offered

/** What the viewer gets. */
val Exchange.viewerGets: List<ExchangeListing>
    get() = if (viewerRole == ExchangeRole.OWNER) offered else listOf(requested)

/** One listing's title, or "2 objetos" for several. */
@Composable
fun sideTitle(side: List<ExchangeListing>): String = sideTitleOf(side.map { it.title })

/** [sideTitle] from titles alone. */
@Composable
fun sideTitleOf(titles: List<String>): String =
    titles.singleOrNull() ?: pluralStringResource(R.plurals.exchanges_objects, titles.size, titles.size)

/** "Bicicleta ⇄ 2 libros": what the viewer gives, then what they get (6.04, thread subtitle). */
@Composable
fun tradeTitle(exchange: Exchange): String =
    stringResource(R.string.exchanges_trade, sideTitle(exchange.viewerGives), sideTitle(exchange.viewerGets))

/** "Guitarra criolla" reads "guitarra criolla" inside a sentence; a leading acronym ("TV LED") stays. */
fun inSentence(title: String): String {
    if (title.length > 1 && title[1].isUpperCase()) return title
    return title.replaceFirstChar { it.lowercase(PeruLocale) }
}

/** The trailing time of a row: today's time, "Ayer", a weekday this week, or a date. */
sealed interface RowTime {
    data class Clock(val text: String) : RowTime

    data object Yesterday : RowTime

    data class Weekday(val text: String) : RowTime

    data class Date(val text: String) : RowTime
}

private const val DAYS_PER_WEEK = 7L

/** When [at] happened, seen at [now] in [zone], as the 6.04 rows show it ("10:24", "Ayer", "Lun", "21 set."). */
fun rowTime(at: Instant, now: Instant, zone: ZoneId): RowTime {
    val day = at.atZone(zone).toLocalDate()
    val today = now.atZone(zone).toLocalDate()
    return when {
        !day.isBefore(today) -> RowTime.Clock(DateTimeFormatter.ofPattern("H:mm", PeruLocale).format(at.atZone(zone)))
        day == today.minusDays(1) -> RowTime.Yesterday
        day.isAfter(today.minusDays(DAYS_PER_WEEK)) -> RowTime.Weekday(
            day.dayOfWeek.getDisplayName(TextStyle.SHORT, PeruLocale).trimEnd('.').capitalized(),
        )
        else -> RowTime.Date(shortDate(day))
    }
}

/** "21 set." */
fun shortDate(day: LocalDate): String {
    val month = day.month.getDisplayName(TextStyle.SHORT, PeruLocale).trimEnd('.')
    return "${day.dayOfMonth} $month."
}

/** "Setiembre": the history section of a month (6.05). */
fun monthTitle(day: LocalDate): String = day.month.getDisplayName(TextStyle.FULL_STANDALONE, PeruLocale).capitalized()

private fun String.capitalized(): String = replaceFirstChar { it.titlecase(PeruLocale) }

@Composable
fun RowTime.text(): String = when (this) {
    is RowTime.Clock -> text
    RowTime.Yesterday -> stringResource(R.string.exchanges_yesterday)
    is RowTime.Weekday -> text
    is RowTime.Date -> text
}

/** "Lucía" from "Lucía M.": how the copy names the counterpart in sentences (6.29, 6.40, 7.05). */
fun firstName(name: String): String = name.trim().substringBefore(' ').ifEmpty { name }
