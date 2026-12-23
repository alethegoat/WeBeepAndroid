package it.polimi.webeep.core.common

import java.time.Instant
import java.time.ZoneId

/** How a past moment is called: by its time alone, as "yesterday", or with its date. */
enum class UpdateDay { TODAY, YESTERDAY, EARLIER }

/**
 * Compares calendar days in [zone] rather than elapsed hours: a few minutes across midnight are "yesterday", and
 * the 23 and 25 hour days of daylight saving time still count as one day.
 */
fun updateDayOf(updatedAtMillis: Long, nowMillis: Long, zone: ZoneId): UpdateDay {
    val updated = Instant.ofEpochMilli(updatedAtMillis).atZone(zone).toLocalDate()
    val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
    return when (updated) {
        today -> UpdateDay.TODAY
        today.minusDays(1) -> UpdateDay.YESTERDAY
        else -> UpdateDay.EARLIER
    }
}
