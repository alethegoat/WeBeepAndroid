package it.polimi.webeep.core.ui.util

import android.content.Context
import android.text.format.DateFormat
import it.polimi.webeep.R
import it.polimi.webeep.core.common.UpdateDay
import it.polimi.webeep.core.common.updateDayOf
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Days of the month whose Italian name starts with a vowel, so the article is elided ("l'8", not "il 8"). */
private val ELIDED_DAYS = setOf(1, 8, 11)

/**
 * "Updated at 14:32" for [updatedAt] seen at [now], or the longer sentence of the offline notice. The time follows the
 * device's 12 or 24 hour setting; the month is named in the language of the texts, which is not always the device's.
 */
fun Context.lastUpdateText(updatedAt: Long, now: Long, zone: ZoneId, offline: Boolean): String {
    val locale = Locale.forLanguageTag(getString(R.string.content_language))
    val updated = Instant.ofEpochMilli(updatedAt).atZone(zone)
    val timePattern = if (DateFormat.is24HourFormat(this)) "HH:mm" else "h:mm a"
    val time = updated.format(DateTimeFormatter.ofPattern(timePattern, locale))
    return when (updateDayOf(updatedAt, now, zone)) {
        UpdateDay.TODAY -> getString(if (offline) R.string.offline_updated_today else R.string.updated_today, time)
        UpdateDay.YESTERDAY -> getString(if (offline) R.string.offline_updated_yesterday else R.string.updated_yesterday, time)
        UpdateDay.EARLIER -> getString(if (offline) R.string.offline_updated_on else R.string.updated_on, onDate(updated, locale), time)
    }
}

private fun Context.onDate(updated: ZonedDateTime, locale: Locale): String {
    val date = updated.format(DateTimeFormatter.ofPattern(getString(R.string.updated_date_pattern), locale))
    return getString(if (updated.dayOfMonth in ELIDED_DAYS) R.string.updated_date_elided else R.string.updated_date, date)
}
