package it.polimi.webeep.feature.settings.domain.model

import java.util.concurrent.TimeUnit

private const val SHORT_NOTICE_HOURS = 3L

/**
 * How long before a deadline the user is reminded of it. Persisted by [name]: renaming a constant would reset users' choice.
 *
 * @property leadMillis one entry per reminder.
 */
enum class DeadlineReminder(val leadMillis: List<Long>) {
    OFF(emptyList()),
    ONE_DAY(listOf(TimeUnit.DAYS.toMillis(1))),
    THREE_HOURS(listOf(TimeUnit.HOURS.toMillis(SHORT_NOTICE_HOURS))),
    ONE_DAY_AND_THREE_HOURS(listOf(TimeUnit.DAYS.toMillis(1), TimeUnit.HOURS.toMillis(SHORT_NOTICE_HOURS)));

    /** Holder of [DEFAULT]. */
    companion object {
        /** Reminder used until the user picks one. */
        val DEFAULT = ONE_DAY
    }
}
