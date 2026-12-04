package com.trinitybytes.minka.features.exchanges.domain

import java.time.LocalTime

/** When a safe point is open (6.09, 6.35): a meeting outside them is not offered (finding 27). */
sealed interface OpeningHours {
    fun isOpenAt(time: LocalTime): Boolean

    /** "Abierta 24 h". */
    data object AlwaysOpen : OpeningHours {
        override fun isOpenAt(time: LocalTime) = true
    }

    /** From [opens] until [closes]; a meeting must start before closing time. */
    data class Daily(val opens: LocalTime, val closes: LocalTime) : OpeningHours {
        override fun isOpenAt(time: LocalTime) = !time.isBefore(opens) && time.isBefore(closes)
    }

    /** Hours the app cannot read: nothing is disabled. */
    data object Unknown : OpeningHours {
        override fun isOpenAt(time: LocalTime) = true
    }

    companion object {
        private val range = Regex("""(\d{1,2}):(\d{2})\s*[–-]\s*(\d{1,2}):(\d{2})""")
        private val allDay = Regex("""24\s*h""", RegexOption.IGNORE_CASE)

        /** Reads the catalog's text, for example "8:00–20:00" or "Abierta 24 h". */
        fun parse(text: String): OpeningHours {
            if (allDay.containsMatchIn(text)) return AlwaysOpen
            val match = range.find(text) ?: return Unknown
            val (openHour, openMinute, closeHour, closeMinute) = match.destructured
            return runCatching {
                Daily(
                    LocalTime.of(openHour.toInt(), openMinute.toInt()),
                    LocalTime.of(closeHour.toInt(), closeMinute.toInt()),
                )
            }.getOrDefault(Unknown)
        }
    }
}

val SafePoint.openingHours: OpeningHours get() = OpeningHours.parse(hours)
