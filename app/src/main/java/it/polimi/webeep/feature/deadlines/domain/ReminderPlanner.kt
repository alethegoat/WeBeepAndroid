package it.polimi.webeep.feature.deadlines.domain

import it.polimi.webeep.feature.deadlines.domain.model.Deadline
import it.polimi.webeep.feature.settings.domain.model.DeadlineReminder

/** When the user is reminded of what. All times are in epoch milliseconds. */
object ReminderPlanner {

    /** The first time after [now] at which something has to be recalled, or null. */
    fun nextTime(deadlines: List<Deadline>, setting: DeadlineReminder, now: Long): Long? =
        deadlines.flatMap { deadline -> setting.leadMillis.map { deadline.dueAt - it } }.filter { it > now }.minOrNull()

    /**
     * What has to be recalled by a run planned for [plannedAt] that starts at [now]: also what became due while Android held
     * the run back, but nothing that is over by now. A deadline is there once, however many of its reminders are due.
     */
    fun due(deadlines: List<Deadline>, setting: DeadlineReminder, plannedAt: Long, now: Long): List<Deadline> =
        deadlines.filter { deadline ->
            deadline.dueAt > now && setting.leadMillis.any { deadline.dueAt - it in plannedAt..now }
        }
}
