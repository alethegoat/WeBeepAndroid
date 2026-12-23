package it.polimi.webeep.feature.deadlines.presentation

import android.content.Context
import android.content.res.Resources
import it.polimi.webeep.R
import it.polimi.webeep.core.ui.util.dayOf
import it.polimi.webeep.core.ui.util.shortDateText
import it.polimi.webeep.core.ui.util.timeText
import java.time.ZoneId
import java.util.concurrent.TimeUnit

/** When a row is due: only the time in the groups that already say the day. */
internal fun Context.rowDateText(dueAt: Long, period: DeadlinePeriod, now: Long, zone: ZoneId): String {
    val time = timeText(dueAt, zone)
    return if (period == DeadlinePeriod.TODAY || period == DeadlinePeriod.TOMORROW) {
        time
    } else {
        "${shortDateText(dayOf(dueAt, zone), dayOf(now, zone))}, $time"
    }
}

/** "In 3 hours", or null when it is over or more than a day away. The hours are full ones: nobody should count on time they lack. */
internal fun Resources.timeLeftText(dueAt: Long, now: Long): String? {
    val left = dueAt - now
    val hours = TimeUnit.MILLISECONDS.toHours(left).toInt()
    val minutes = TimeUnit.MILLISECONDS.toMinutes(left).toInt()
    return when {
        left <= 0 || hours >= TimeUnit.DAYS.toHours(1) -> null
        hours > 0 -> getQuantityString(R.plurals.deadline_in_hours, hours, hours)
        else -> getQuantityString(R.plurals.deadline_in_minutes, minutes.coerceAtLeast(1), minutes.coerceAtLeast(1))
    }
}
