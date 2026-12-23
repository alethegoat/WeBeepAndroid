package it.polimi.webeep.feature.deadlines.domain

/** Keys shared by the reminders and the screen that handles their tap. */
object DeadlineExtras {
    /** Boolean intent extra that opens the list of deadlines. Already-posted notifications carry it, so the value must not change. */
    const val OPEN_DEADLINES = "EXTRA_OPEN_DEADLINES"
}
