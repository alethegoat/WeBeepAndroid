package it.polimi.webeep.feature.deadlines.domain

import it.polimi.webeep.feature.deadlines.domain.model.Deadline

/** The notifications about deadlines, on a channel of their own. */
interface DeadlineNotifications {

    /** Shows one notification per deadline, unless notifications are off. */
    fun remind(deadlines: List<Deadline>)

    /** Removes the shown ones. */
    fun cancelAll()
}
