package it.polimi.webeep.feature.course.domain.model

/**
 * Device times, in epoch milliseconds, of the cached content of a course.
 *
 * @property upToDateAt when it was last known to be current: a fetch, or a check that found nothing new.
 * @property fullAt when the whole content was last fetched; 0 when unknown.
 */
data class FetchTimes(val upToDateAt: Long, val fullAt: Long)
