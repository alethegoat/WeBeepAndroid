package it.polimi.webeep.util.fakes

import it.polimi.webeep.feature.deadlines.domain.DeadlineReminders

/** Records the calls in [events], which can be shared to check their order. */
class FakeDeadlineReminders(private val events: MutableList<String> = mutableListOf()) : DeadlineReminders {
    val plannedAfter = mutableListOf<Long>()
    var cancelCount = 0

    override suspend fun plan(after: Long) {
        plannedAfter += after
        events += "plan"
    }

    override suspend fun cancelAll() {
        cancelCount++
    }
}
