package it.polimi.webeep.feature.deadlines.presentation

import androidx.annotation.StringRes
import it.polimi.webeep.R
import it.polimi.webeep.core.ui.util.dayOf
import java.time.ZoneId

/** How far a deadline is, from the most urgent; [titleRes] is the heading of its group. */
enum class DeadlinePeriod(@StringRes val titleRes: Int) {
    OVERDUE(R.string.deadlines_overdue),
    TODAY(R.string.day_today),
    TOMORROW(R.string.deadlines_tomorrow),
    NEXT_DAYS(R.string.deadlines_next_days),
    LATER(R.string.deadlines_later)
}

/** The [deadlines] of a period, soonest first. */
data class DeadlineGroup(val period: DeadlinePeriod, val deadlines: List<DeadlineUiModel>)

private const val NEXT_DAYS = 7L

/** Groups by calendar day in [zone], as people count: at 23:00 what is due an hour and a half later is due tomorrow. */
fun groupDeadlines(deadlines: List<DeadlineUiModel>, now: Long, zone: ZoneId): List<DeadlineGroup> {
    val byPeriod = deadlines.sortedBy { it.dueAt }.groupBy { periodOf(it.dueAt, now, zone) }
    return DeadlinePeriod.entries.mapNotNull { period -> byPeriod[period]?.let { DeadlineGroup(period, it) } }
}

private fun periodOf(dueAt: Long, now: Long, zone: ZoneId): DeadlinePeriod {
    val today = dayOf(now, zone)
    val day = dayOf(dueAt, zone)
    return when {
        dueAt <= now -> DeadlinePeriod.OVERDUE
        day == today -> DeadlinePeriod.TODAY
        day == today.plusDays(1) -> DeadlinePeriod.TOMORROW
        day <= today.plusDays(NEXT_DAYS) -> DeadlinePeriod.NEXT_DAYS
        else -> DeadlinePeriod.LATER
    }
}
