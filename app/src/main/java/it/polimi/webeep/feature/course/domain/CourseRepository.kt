package it.polimi.webeep.feature.course.domain

import it.polimi.webeep.core.common.Resource
import it.polimi.webeep.feature.course.domain.model.CourseSummary
import it.polimi.webeep.feature.course.domain.model.FetchTimes
import it.polimi.webeep.feature.course.domain.model.Section
import kotlinx.coroutines.flow.Flow

/** Course sections, modules and files, from Moodle and from the local cache. */
interface CourseRepository {
    /** Fetches [courseId] from Moodle and replaces the cached copy; fails with [Resource.Error] when logged out, offline or rejected. */
    suspend fun getCourseContents(courseId: Int): Resource<List<Section>>

    /** Cached sections of [courseId], re-emitted whenever the cache changes; empty when nothing was fetched yet. */
    fun getCachedCourseContents(courseId: Int): Flow<List<Section>>

    /**
     * When the cached content of [courseId] was last known to be current, in epoch milliseconds; `null` when it was never
     * fetched, or was fetched by a version of the app that did not record it.
     */
    fun getLastSync(courseId: Int): Flow<Long?>

    /** The times of the cached content of [courseId], or `null` as for [getLastSync]. */
    suspend fun getFetchTimes(courseId: Int): FetchTimes?

    /**
     * Asks Moodle, without downloading the course, whether files or activity settings of [courseId] changed after [since]
     * (epoch milliseconds). Not every change can be seen this way, so `false` does not replace a full fetch for good.
     */
    suspend fun hasChangedSince(courseId: Int, since: Long): Resource<Boolean>

    /** Records that the cached content of [courseId] was still current at [checkedAt]. */
    suspend fun markUpToDate(courseId: Int, checkedAt: Long)

    /** Cached name and photo of [courseId], or `null` if the course is not cached. */
    suspend fun getCourseSummary(courseId: Int): CourseSummary?
}
