package it.polimi.webeep.feature.sync.data

import it.polimi.webeep.core.common.DataError
import it.polimi.webeep.core.common.Resource
import it.polimi.webeep.core.common.getOrThrow
import it.polimi.webeep.core.network.ServerFunctions
import it.polimi.webeep.feature.course.domain.CourseRepository
import it.polimi.webeep.feature.course.domain.model.FetchTimes
import it.polimi.webeep.feature.dashboard.domain.model.Course
import it.polimi.webeep.feature.sync.domain.CourseCheck
import it.polimi.webeep.feature.sync.domain.CourseCheckPolicy
import it.polimi.webeep.feature.sync.domain.FileChangeDetector
import it.polimi.webeep.feature.sync.domain.model.FileEntry
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/** Checks one course for the background sync, downloading it only when it may have changed. */
class CourseChecker @Inject constructor(private val courseRepository: CourseRepository, private val serverFunctions: ServerFunctions) {
    /** What a check learnt about a course. */
    sealed interface Outcome {
        /** Nothing was due. */
        data object Skipped : Outcome

        /** The server has nothing new: the sync's snapshot stays as it is. */
        data object Unchanged : Outcome

        /** The course was downloaded; [fallback] stands in for courses synced before snapshots existed. */
        data class Fetched(val fallback: List<FileEntry>?, val snapshot: List<FileEntry>) : Outcome
    }

    private data class Cached(val times: FetchTimes?, val files: List<FileEntry>?, val unreported: Boolean)

    /** Whether a check at app launch would have nothing to do for [course]; no request is made. */
    suspend fun isFreshAtLaunch(course: Course, known: List<FileEntry>?): Boolean {
        val cached = read(course.id, known)
        return CourseCheckPolicy.isFreshAtLaunch(cached.times, course.endMillis(), cached.unreported, System.currentTimeMillis())
    }

    /**
     * Checks [course] against [known], the sync's snapshot of it. Failures are thrown; an expired session is one, and no
     * download is attempted after it.
     */
    suspend fun check(course: Course, known: List<FileEntry>?, manual: Boolean): Outcome {
        // Read before the fetch, which overwrites the cache.
        val cached = read(course.id, known)
        val startedAt = System.currentTimeMillis()
        val decision = CourseCheckPolicy.decide(cached.times, course.endMillis(), cached.unreported, manual, startedAt)
        if (decision == CourseCheck.SKIP) return Outcome.Skipped
        if (decision == CourseCheck.LIGHT && cached.times != null && !hasChanged(course.id, cached.times)) {
            courseRepository.markUpToDate(course.id, startedAt)
            return Outcome.Unchanged
        }
        val current = courseRepository.getCourseContents(course.id).getOrThrow()
        return Outcome.Fetched(fallback = cached.files, snapshot = FileChangeDetector.snapshot(current))
    }

    // Anything that leaves the question open counts as changed.
    private suspend fun hasChanged(courseId: Int, times: FetchTimes): Boolean {
        if (!serverFunctions.supports(UPDATES_SINCE)) return true
        return when (val answer = courseRepository.hasChangedSince(courseId, CourseCheckPolicy.changedSince(times))) {
            is Resource.Success -> answer.data
            is Resource.Error -> {
                if (answer.error == DataError.Unauthorized) answer.getOrThrow()
                true
            }
        }
    }

    private suspend fun read(courseId: Int, known: List<FileEntry>?): Cached {
        // Times before contents: a refresh in between then shows up as content the sync has not seen.
        val times = courseRepository.getFetchTimes(courseId)
        val sections = courseRepository.getCachedCourseContents(courseId).first()
        val files = sections.takeIf { it.isNotEmpty() }?.let(FileChangeDetector::snapshot)
        val unreported = known == null || (files != null && files.toSet() != known.toSet())
        return Cached(times, files, unreported)
    }

    private fun Course.endMillis(): Long = endDate * MILLIS_PER_SECOND

    private companion object {
        const val UPDATES_SINCE = "core_course_get_updates_since"
        const val MILLIS_PER_SECOND = 1000L
    }
}
