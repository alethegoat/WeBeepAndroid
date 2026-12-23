package it.polimi.webeep.util.fakes

import it.polimi.webeep.feature.deadlines.domain.DeadlineNotifications
import it.polimi.webeep.feature.deadlines.domain.model.Deadline

class FakeDeadlineNotifications : DeadlineNotifications {
    val reminded = mutableListOf<List<Deadline>>()
    var cancelCount = 0

    override fun remind(deadlines: List<Deadline>) {
        reminded += deadlines
    }

    override fun cancelAll() {
        cancelCount++
    }
}
