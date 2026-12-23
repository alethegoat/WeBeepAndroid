package it.polimi.webeep.core.ui.util

import android.content.Context
import android.text.format.DateFormat
import it.polimi.webeep.R
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** The language of the app's texts, which is not always the device's: dates are written in it too. */
internal fun Context.textLocale(): Locale = Locale.forLanguageTag(getString(R.string.content_language))

/** "14:32", or "2:32 PM" where the device uses the 12 hour clock. */
fun Context.timeText(epochMillis: Long, zone: ZoneId): String {
    val pattern = if (DateFormat.is24HourFormat(this)) "HH:mm" else "h:mm a"
    return Instant.ofEpochMilli(epochMillis).atZone(zone).format(DateTimeFormatter.ofPattern(pattern, textLocale()))
}

/** "Today", "Yesterday" or "12 December", with the year when it is not the one of [today]. */
fun Context.dayText(day: LocalDate, today: LocalDate): String = when (day) {
    today -> getString(R.string.day_today)
    today.minusDays(1) -> getString(R.string.day_yesterday)
    else -> {
        val locale = textLocale()
        val pattern = DateFormat.getBestDateTimePattern(locale, if (day.year == today.year) "dMMMM" else "dMMMMy")
        day.format(DateTimeFormatter.ofPattern(pattern, locale))
    }
}
