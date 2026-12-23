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

/** "Wed, Dec 30" in the order of the language, with the year when it is not the one of [today]. */
fun Context.shortDateText(day: LocalDate, today: LocalDate): String {
    val locale = textLocale()
    val pattern = DateFormat.getBestDateTimePattern(locale, if (day.year == today.year) "EEEdMMM" else "EEEdMMMy")
    return day.format(DateTimeFormatter.ofPattern(pattern, locale))
}

/** The day it is in [zone] at [epochMillis]. */
fun dayOf(epochMillis: Long, zone: ZoneId): LocalDate = Instant.ofEpochMilli(epochMillis).atZone(zone).toLocalDate()

/** "Due tomorrow at 23:59", or the day when it is further away. */
fun Context.dueText(dueAt: Long, now: Long, zone: ZoneId): String {
    val today = dayOf(now, zone)
    val time = timeText(dueAt, zone)
    return when (val day = dayOf(dueAt, zone)) {
        today -> getString(R.string.deadline_due_today, time)
        today.plusDays(1) -> getString(R.string.deadline_due_tomorrow, time)
        else -> getString(R.string.deadline_due_at, shortDateText(day, today), time)
    }
}
