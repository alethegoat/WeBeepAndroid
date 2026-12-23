package it.polimi.webeep.feature.sync

import android.content.Context
import android.util.Log
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import it.polimi.webeep.core.common.Resource
import it.polimi.webeep.core.common.getOrThrow
import it.polimi.webeep.core.common.resourceOf
import it.polimi.webeep.core.datastore.SessionState
import it.polimi.webeep.core.datastore.TokenProvider
import it.polimi.webeep.feature.course.domain.CourseRepository
import it.polimi.webeep.feature.dashboard.domain.DashboardRepository
import it.polimi.webeep.feature.dashboard.domain.model.Course
import it.polimi.webeep.feature.sync.domain.CourseSyncOrder
import it.polimi.webeep.feature.sync.domain.FileChangeDetector
import it.polimi.webeep.feature.sync.domain.PendingChanges
import it.polimi.webeep.feature.sync.domain.SyncNotifications
import it.polimi.webeep.feature.sync.domain.SyncStateRepository
import it.polimi.webeep.feature.sync.domain.model.CourseChanges
import it.polimi.webeep.feature.sync.domain.model.FileEntry
import java.util.Queue
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

// The FQN is persisted in WorkManager's queue: moving or renaming this class breaks jobs already enqueued on installed apps.
/**
 * Background sync: refreshes the course list and every course's content, diffs it against the stored snapshot and
 * records the changes for [SyncNotifications] to deliver.
 *
 * What a run fetched is written once, at its end, also when the run is stopped halfway.
 *
 * Stops with a failure when logged out. Retries, up to [MAX_ATTEMPTS] attempts, when the course list cannot be refreshed or
 * no course could be synced; a partial run is picked up by the next one.
 */
@HiltWorker
class CourseSyncWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val courseRepository: CourseRepository,
    private val dashboardRepository: DashboardRepository,
    private val tokenProvider: TokenProvider,
    private val syncState: SyncStateRepository,
    private val notifications: SyncNotifications
) : CoroutineWorker(appContext, workerParams) {

    /** A course as this run fetched it; [fallback] stands in for courses synced before snapshots existed. */
    private class FetchedCourse(val id: Int, val name: String, val fallback: List<FileEntry>?, val snapshot: List<FileEntry>)

    override suspend fun doWork(): Result {
        Log.d(TAG, "Worker started")
        tokenProvider.getToken() ?: run {
            Log.d(TAG, "No token. Stopping worker.")
            return Result.failure()
        }

        val outcome = resourceOf { runLock.withLock { syncAllCourses() } }
        // Retrying cannot help without a new login. Later runs find no token above, so this is said once.
        if (tokenProvider.sessionState.value == SessionState.EXPIRED) {
            notifications.notifySessionExpired()
            return Result.failure()
        }

        return when (outcome) {
            is Resource.Success -> outcome.data
            is Resource.Error -> {
                Log.e(TAG, "Fatal worker error type=${outcome.throwable?.let { it::class.simpleName }}")
                retryOrFail()
            }
        }
    }

    // Capped: a one-off check that keeps failing would otherwise look queued for hours. For the periodic work a failure
    // only ends the current period.
    private fun retryOrFail(): Result = if (runAttemptCount + 1 < MAX_ATTEMPTS) Result.retry() else Result.failure()

    // Unexpected failures bubble up to doWork, which turns them into a retry.
    private suspend fun syncAllCourses(): Result {
        // Changes found by a run that was stopped before notifying.
        notifications.deliverPending()

        // Going on with the old list would miss new courses and still look like a successful check.
        val refreshed = dashboardRepository.syncCourses()
        if (refreshed is Resource.Error) {
            Log.e(TAG, "Course list refresh failed type=${refreshed.throwable?.let { it::class.simpleName }}")
            return retryOrFail()
        }

        val courses = cachedCourses()
        if (courses.isEmpty()) {
            Log.d(TAG, "No local courses. Stopping worker.")
            return Result.success()
        }

        val fetched = ConcurrentLinkedQueue<FetchedCourse>()
        val hasErrors = AtomicBoolean(false)
        try {
            fetchCourses(courses, fetched, hasErrors)
        } finally {
            // A stopped run keeps what it already fetched.
            withContext(NonCancellable) { recordRun(courses, fetched.toList()) }
        }
        notifications.deliverPending()

        // Avoid retry loops: partial success is enough since the next
        // periodic run will pick up the rest. Retry only when nothing synced.
        return if (hasErrors.get() && fetched.isEmpty()) retryOrFail() else Result.success()
    }

    private suspend fun cachedCourses(): List<Course> {
        val cached = dashboardRepository.getCoursesFromCache().firstOrNull().orEmpty()
        return cached.sortedWith(CourseSyncOrder.currentFirst(System.currentTimeMillis() / MILLIS_PER_SECOND))
    }

    private suspend fun fetchCourses(courses: List<Course>, fetched: Queue<FetchedCourse>, hasErrors: AtomicBoolean) {
        val semaphore = Semaphore(MAX_CONCURRENT_COURSE_SYNCS)
        supervisorScope {
            courses.map { course ->
                async { semaphore.withPermit { fetchCourse(course, fetched, hasErrors) } }
            }.awaitAll()
        }
    }

    private suspend fun fetchCourse(course: Course, fetched: Queue<FetchedCourse>, hasErrors: AtomicBoolean) {
        val outcome = resourceOf {
            // Read before the fetch, which overwrites the cache.
            val cached = courseRepository.getCachedCourseContents(course.id).first()
            val current = courseRepository.getCourseContents(course.id).getOrThrow()
            fetched += FetchedCourse(
                id = course.id,
                name = course.fullname,
                fallback = cached.takeIf { it.isNotEmpty() }?.let(FileChangeDetector::snapshot),
                snapshot = FileChangeDetector.snapshot(current)
            )
        }
        if (outcome is Resource.Error) {
            Log.e(TAG, "Sync error course=${course.id} type=${outcome.throwable?.let { it::class.simpleName }}")
            hasErrors.set(true)
        }
    }

    /**
     * Stores the new snapshots together with the changes to notify, forgets the courses the user left and stamps the check
     * time if anything was fetched. Changes are detected against the state as it is now, not as it was when the run started.
     */
    private suspend fun recordRun(courses: List<Course>, fetched: List<FetchedCourse>) {
        val enrolledIds = courses.map { it.id }.toSet()
        val checkedAt = System.currentTimeMillis()
        syncState.update { state ->
            // Logging out stops this run, which still gets here: what it fetched must not come back after the wipe.
            if (tokenProvider.sessionState.value == SessionState.LOGGED_OUT) return@update state to Unit

            val snapshots = state.snapshots.toMutableMap()
            var undelivered = state.undelivered
            fetched.forEach { course ->
                val baseline = state.snapshots[course.id] ?: course.fallback
                val changes = CourseChanges(course.id, course.name, FileChangeDetector.detect(baseline, course.snapshot))
                snapshots[course.id] = course.snapshot
                undelivered = PendingChanges.append(undelivered, changes)
            }
            state.copy(
                snapshots = snapshots.filterKeys { it in enrolledIds },
                undelivered = undelivered,
                lastCheckAt = if (fetched.isNotEmpty()) checkedAt else state.lastCheckAt
            ) to Unit
        }
    }

    private companion object {
        const val TAG = "CourseSyncWorker"
        const val MAX_CONCURRENT_COURSE_SYNCS = 2
        const val MILLIS_PER_SECOND = 1000L
        const val MAX_ATTEMPTS = 5

        /**
         * The periodic and the one-off work can overlap. One at a time: a slow run would otherwise store contents older than
         * those of the other, and the next one would report the same file again.
         */
        val runLock = Mutex()
    }
}
