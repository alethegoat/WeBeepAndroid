package it.polimi.webeep.feature.sync.domain

import it.polimi.webeep.feature.course.domain.model.FetchTimes

/** How a run treats a course. */
enum class CourseCheck {
    /** Nothing is requested. */
    SKIP,

    /** Ask whether it changed, and download it only if so. */
    LIGHT,

    /** Download the whole course. */
    FULL
}

/**
 * Decides how much a course costs in a run. All times are epoch milliseconds; a time in the future means the device clock
 * moved, and is not trusted.
 *
 * `unreported` is true when the sync has no baseline for the course, or the app has cached something it has not seen: since
 * the server is only asked about what is newer than the last full fetch, only another full fetch would report that.
 */
object CourseCheckPolicy {

    private const val HOUR = 60 * 60 * 1000L
    private const val DAY = 24 * HOUR

    private const val FULL_FETCH_EVERY = 12 * HOUR
    private const val MANUAL_FULL_FETCH_EVERY = HOUR
    private const val ENDED_AFTER = 30 * DAY
    private const val ENDED_CHECK_EVERY = 7 * DAY
    private const val LAUNCH_QUIET = HOUR / 2

    /** Covers small differences between the device's clock and the server's. */
    private const val CLOCK_MARGIN = HOUR

    /**
     * What to do with a course.
     *
     * @param endDate end of the course in epoch milliseconds, 0 when it has none.
     * @param manual the user asked for this check.
     */
    fun decide(times: FetchTimes?, endDate: Long, unreported: Boolean, manual: Boolean, now: Long): CourseCheck {
        if (times == null || unreported) return CourseCheck.FULL
        val longOver = endDate > 0 && now - endDate > ENDED_AFTER
        if (!manual && longOver && isWithin(times.upToDateAt, ENDED_CHECK_EVERY, now)) return CourseCheck.SKIP
        val fullEvery = if (manual) MANUAL_FULL_FETCH_EVERY else FULL_FETCH_EVERY
        return if (times.fullAt > 0 && isWithin(times.fullAt, fullEvery, now)) CourseCheck.LIGHT else CourseCheck.FULL
    }

    /** Whether opening the app has nothing to add for a course: it was checked a moment ago, or is not due at all. */
    fun isFreshAtLaunch(times: FetchTimes?, endDate: Long, unreported: Boolean, now: Long): Boolean =
        decide(times, endDate, unreported, manual = false, now = now) == CourseCheck.SKIP ||
            (times != null && !unreported && times.fullAt > 0 && isWithin(times.upToDateAt, LAUNCH_QUIET, now))

    /** The time to ask the server about, for a [CourseCheck.LIGHT] check. */
    fun changedSince(times: FetchTimes): Long = times.fullAt - CLOCK_MARGIN

    private fun isWithin(time: Long, period: Long, now: Long): Boolean = now - time in 0 until period
}
