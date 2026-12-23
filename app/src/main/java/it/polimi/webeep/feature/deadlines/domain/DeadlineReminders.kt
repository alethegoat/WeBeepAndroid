package it.polimi.webeep.feature.deadlines.domain

/** Wakes the app when a reminder is due. Android decides the exact moment: it can be some minutes late, or more on a dozing device. */
interface DeadlineReminders {

    /**
     * Plans the first reminder [after] a time (epoch milliseconds), from the cached deadlines and the setting, in place of the
     * one planned before. One that is due but has not been shown yet is kept.
     */
    suspend fun plan(after: Long = System.currentTimeMillis())

    /** Forgets every reminder, planned or shown. */
    suspend fun cancelAll()
}
