package it.polimi.webeep.feature.deadlines.domain

import it.polimi.webeep.feature.deadlines.DAY
import it.polimi.webeep.feature.deadlines.HOUR
import it.polimi.webeep.feature.deadlines.deadline
import it.polimi.webeep.feature.settings.domain.model.DeadlineReminder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

private const val NOW = 1_800_000_000_000L

class ReminderPlannerTest {

    private val soon = deadline(1, NOW + 5 * HOUR)
    private val later = deadline(2, NOW + 3 * DAY)
    private val overdue = deadline(3, NOW - HOUR)
    private val all = listOf(overdue, soon, later)

    private fun next(setting: DeadlineReminder, now: Long = NOW) = ReminderPlanner.nextTime(all, setting, now)

    private fun due(setting: DeadlineReminder, plannedAt: Long, now: Long) =
        ReminderPlanner.due(all, setting, plannedAt, now).map { it.eventId }

    @Test
    fun `the next time is the closest one that has not passed`() {
        assertEquals(later.dueAt - DAY, next(DeadlineReminder.ONE_DAY))
        assertEquals(soon.dueAt - 3 * HOUR, next(DeadlineReminder.THREE_HOURS))
        assertEquals(soon.dueAt - 3 * HOUR, next(DeadlineReminder.ONE_DAY_AND_THREE_HOURS))
        assertEquals(later.dueAt - DAY, next(DeadlineReminder.ONE_DAY_AND_THREE_HOURS, now = soon.dueAt - 3 * HOUR))
    }

    @Test
    fun `there is no next time when reminders are off or nothing is left`() {
        assertNull(next(DeadlineReminder.OFF))
        assertNull(next(DeadlineReminder.THREE_HOURS, now = later.dueAt))
        assertNull(ReminderPlanner.nextTime(emptyList(), DeadlineReminder.ONE_DAY, NOW))
    }

    @Test
    fun `a run on time recalls what it was planned for`() {
        val planned = soon.dueAt - 3 * HOUR

        assertEquals(listOf(1L), due(DeadlineReminder.THREE_HOURS, planned, now = planned))
    }

    @Test
    fun `a late run also recalls what became due meanwhile, without what is over`() {
        val planned = soon.dueAt - 3 * HOUR

        assertEquals(listOf(2L), due(DeadlineReminder.ONE_DAY_AND_THREE_HOURS, planned, now = later.dueAt - DAY + HOUR))
        assertEquals(emptyList<Long>(), due(DeadlineReminder.THREE_HOURS, planned, now = soon.dueAt))
    }

    @Test
    fun `a deadline with two reminders due is recalled once`() {
        assertEquals(listOf(2L), due(DeadlineReminder.ONE_DAY_AND_THREE_HOURS, later.dueAt - DAY, now = later.dueAt - 2 * HOUR))
    }

    @Test
    fun `runs one after the other recall everything once`() {
        val setting = DeadlineReminder.ONE_DAY_AND_THREE_HOURS
        val recalled = mutableListOf<Long>()
        var plannedAt = next(setting)
        while (plannedAt != null) {
            val now = plannedAt + 10 * 60_000L
            recalled += due(setting, plannedAt, now)
            plannedAt = next(setting, now)
        }

        assertEquals(listOf(1L, 2L, 2L), recalled)
    }
}
