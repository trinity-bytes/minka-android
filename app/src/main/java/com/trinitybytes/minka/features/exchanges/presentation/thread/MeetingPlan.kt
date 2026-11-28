package com.trinitybytes.minka.features.exchanges.presentation.thread

import com.trinitybytes.minka.features.exchanges.domain.OpeningHours
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/** The hour slots of the 6.35 button group; "Otra hora" opens the time picker for any other (6.36). */
val MeetingHourSlots: List<LocalTime> = listOf(9, 10, 11, 16).map { LocalTime.of(it, 0) }

/**
 * The day chips of 6.35 (finding 27): "Hoy", "Mañana", then the next Saturday and Sunday that are not already
 * among them.
 */
fun meetingDays(today: LocalDate): List<LocalDate> {
    val tomorrow = today.plusDays(1)
    val weekend = generateSequence(tomorrow.plusDays(1)) { it.plusDays(1) }
        .filter { it.dayOfWeek == DayOfWeek.SATURDAY || it.dayOfWeek == DayOfWeek.SUNDAY }
        .take(2)
    return listOf(today, tomorrow) + weekend
}

/** A meeting on [day] at [time] is offered when the point is open then and it is still ahead of [now]. */
fun isMeetingTimeAvailable(day: LocalDate, time: LocalTime, hours: OpeningHours, now: ZonedDateTime): Boolean =
    hours.isOpenAt(time) && ZonedDateTime.of(day, time, now.zone).isAfter(now)

/** The planner (6.09 → 6.35): first the point, then when. */
enum class PlannerStep {
    POINT,
    TIME,
}

/** What the person chose so far in the meeting planner. */
data class MeetingPlanner(
    val step: PlannerStep,
    val pointId: String? = null,
    /** "Cerca de …" instead of "Sugeridos" (finding 20). */
    val nearOnly: Boolean = false,
    val day: LocalDate? = null,
    val time: LocalTime? = null,
    val sending: Boolean = false,
)

/** When the meeting would happen, in [zone]; null until a day and a time are chosen. */
fun MeetingPlanner.at(zone: ZoneId) = if (day != null && time != null) ZonedDateTime.of(day, time, zone) else null
