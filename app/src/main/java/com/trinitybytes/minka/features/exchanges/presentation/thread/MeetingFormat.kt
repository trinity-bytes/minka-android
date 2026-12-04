package com.trinitybytes.minka.features.exchanges.presentation.thread

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.trinitybytes.minka.R
import com.trinitybytes.minka.features.exchanges.domain.OpeningHours
import com.trinitybytes.minka.features.exchanges.domain.SafePoint
import com.trinitybytes.minka.features.exchanges.domain.openingHours
import com.trinitybytes.minka.features.exchanges.presentation.components.PeruLocale
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

private val ShortMeeting: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE H:mm", PeruLocale)
private val LongMeeting: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE d MMM, H:mm", PeruLocale)

internal val Hour: DateTimeFormatter = DateTimeFormatter.ofPattern("H:mm", PeruLocale)

internal fun String.clean() = replace(".", "")

internal fun String.capitalized() = replaceFirstChar { it.titlecase(PeruLocale) }

/** "sáb 10:00" (6.10 card). */
fun shortMeeting(at: ZonedDateTime): String = ShortMeeting.format(at).clean()

/** "sáb 5 dic, 10:00" (6.35 button, 6.37 pinned, capitalized there). */
fun longMeeting(at: ZonedDateTime): String = LongMeeting.format(at).clean()

/** "8:00–20:00" back from the parsed hours, or the catalog text. */
internal fun SafePoint.hoursRange(): Pair<String, String>? = (openingHours as? OpeningHours.Daily)?.let {
    Hour.format(it.opens) to Hour.format(it.closes)
}

/** "Parque Kennedy abre de 8:00 a 20:00." (6.35, 6.36). */
@Composable
internal fun openingText(point: SafePoint): String {
    val range = point.hoursRange()
    return when {
        range != null -> stringResource(R.string.when_opens, point.name, range.first, range.second)
        point.openingHours == OpeningHours.AlwaysOpen -> stringResource(R.string.when_opens_always, point.name)
        else -> point.hours
    }
}
