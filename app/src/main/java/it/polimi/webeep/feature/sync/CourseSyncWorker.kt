package it.polimi.webeep.feature.sync

import android.content.Context
import android.util.Log
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import it.polimi.webeep.core.common.Resource
import it.polimi.webeep.core.common.resourceOf
import it.polimi.webeep.core.common.runCatchingCancellable
import it.polimi.webeep.core.datastore.SessionState
import it.polimi.webeep.core.datastore.TokenProvider
import it.polimi.webeep.feature.dashboard.domain.DashboardRepository
import it.polimi.webeep.feature.dashboard.domain.model.Course
import it.polimi.webeep.feature.deadlines.domain.RefreshDeadlinesUseCase
import it.polimi.webeep.feature.news.domain.CourseNewsRepository
import it.polimi.webeep.feature.sync.data.CourseChecker
import it.polimi.webeep.feature.sync.domain.CourseSyncOrder
import it.polimi.webeep.feature.sync.domain.FileChangeDetector
import it.polimi.webeep.feature.sync.domain.PendingChanges
import it.polimi.webeep.feature.sync.domain.SyncNotifications
import it.polimi.webeep.feature.sync.domain.SyncStateRepository
import it.polimi.webeep.feature.sync.domain.model.CourseChanges
import it.polimi.webeep.feature.sync.domain.model.FileEntry
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

// The FQN is persisted in WorkManager's queue: moving or renaming this class breaks jobs already enqueued on installed apps.
/**
 * Background sync: refreshes the course list, checks the courses that are due, diffs what had to be downloaded against the
 * stored snapshot and records the changes for [CourseNewsRepository] to list and [SyncNotifications] to deliver.
 * [CourseChecker] decides what each course costs. The deadlines are refreshed at the end of each run.
 *
 * A check marked [INPUT_LAUNCH_CHECK] does nothing when every course was checked a moment ago; one marked
 * [INPUT_MANUAL_CHECK] was asked for by the user.
 *
 * What a run fetched is written once, at its end, also when the run is stopped halfway.
 *
 * Stops with a failure when logged out. Retries, up to five attempts, when the course list cannot be refreshed or
 * no course could be checked; a partial run is picked up by the next one.
 */
@HiltWorker
class CourseSyncWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val courseChecker: CourseChecker,
    private val dashboardRepository: DashboardRepository,
    private val tokenProvider: TokenProvider,
    private val syncState: SyncStateRepository,
    private val courseNews: CourseNewsRepository,
    private val refreshDeadlines: RefreshDeadlinesUseCase,
    private val notifications: SyncNotifications
) : CoroutineWorker(appContext, workerParams) {

    /** A course as this run fetched it; [fallback] stands in for courses synced before snapshots existed. */
    private class FetchedCourse(val id: Int, val name: String, val fallback: List<FileEntry>?, val snapshot: List<FileEntry>)

    /** What the courses of this run came to. */
    private class Tally {
        val fetched = ConcurrentLinkedQueue<FetchedCourse>()
        val unchanged = AtomicInteger()
        val skipped = AtomicInteger()
        val hasErrors = AtomicBoolean(false)

        val checkedAny: Boolean get() = fetched.isNotEmpty() || unchanged.get() > 0
    }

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
        val clearsAtStart = syncState.clearCount
        // Changes found by a run that was stopped before notifying.
        notifications.deliverPending()

        if (inputData.getBoolean(INPUT_LAUNCH_CHECK, false) && everythingIsFresh()) {
            Log.d(TAG, "Courses checked a moment ago. Nothing to do.")
            return Result.success()
        }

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

        val tally = Tally()
        try {
            checkCourses(courses, tally)
        } finally {
            // A stopped run keeps what it already fetched.
            withContext(NonCancellable) { recordRun(courses, tally, clearsAtStart) }
        }
        notifications.deliverPending()
        updateDeadlines()

        // Avoid retry loops: partial success is enough since the next
        // periodic run will pick up the rest. Retry only when nothing synced.
        return if (tally.hasErrors.get() && !tally.checkedAny) retryOrFail() else Result.success()
    }

    // Last, and only logged: the deadlines neither hold back the news nor make the check fail.
    private suspend fun updateDeadlines() {
        val failure = runCatchingCancellable { refreshDeadlines.ifSupported() }.fold({ (it as? Resource.Error)?.throwable }, { it })
        if (failure != null) Log.e(TAG, "Deadlines not refreshed type=${failure::class.simpleName}")
    }

    private suspend fun cachedCourses(): List<Course> {
        val cached = dashboardRepository.getCoursesFromCache().firstOrNull().orEmpty()
        return cached.sortedWith(CourseSyncOrder.currentFirst(System.currentTimeMillis() / MILLIS_PER_SECOND))
    }

    // Without a cached course this is the first check, which has everything to do.
    private suspend fun everythingIsFresh(): Boolean {
        val courses = cachedCourses()
        val snapshots = syncState.read().snapshots
        return courses.isNotEmpty() && courses.all { courseChecker.isFreshAtLaunch(it, snapshots[it.id]) }
    }

    private suspend fun checkCourses(courses: List<Course>, tally: Tally) {
        val snapshots = syncState.read().snapshots
        val manual = inputData.getBoolean(INPUT_MANUAL_CHECK, false)
        val semaphore = Semaphore(MAX_CONCURRENT_COURSE_SYNCS)
        supervisorScope {
            courses.map { course ->
                async { semaphore.withPermit { checkCourse(course, snapshots[course.id], manual, tally) } }
            }.awaitAll()
        }
    }

    private suspend fun checkCourse(course: Course, known: List<FileEntry>?, manual: Boolean, tally: Tally) {
        val outcome = resourceOf {
            when (val result = courseChecker.check(course, known, manual)) {
                is CourseChecker.Outcome.Fetched ->
                    tally.fetched += FetchedCourse(course.id, course.fullname, result.fallback, result.snapshot)
                CourseChecker.Outcome.Unchanged -> tally.unchanged.incrementAndGet()
                CourseChecker.Outcome.Skipped -> tally.skipped.incrementAndGet()
            }
        }
        if (outcome is Resource.Error) {
            Log.e(TAG, "Sync error course=${course.id} type=${outcome.throwable?.let { it::class.simpleName }}")
            tally.hasErrors.set(true)
        }
    }

    /**
     * Stores the new snapshots together with the changes to notify, forgets the courses the user left and stamps the check
     * time if any course was fetched or found unchanged, or if none was due. Changes are detected against the state as it is
     * now, not as it was when the run started.
     *
     * The news come first: a run killed between the two finds the same changes again, and recording them twice is harmless.
     * The other way round they would be lost, because the new snapshots hide them.
     */
    private suspend fun recordRun(courses: List<Course>, tally: Tally, clearsAtStart: Int) {
        val fetched = tally.fetched.toList()
        val enrolledIds = courses.map { it.id }.toSet()
        val checkedAt = System.currentTimeMillis()
        // With every course over there may be nothing to ask for days, and that is a check too.
        val checked = tally.checkedAny || tally.skipped.get() == courses.size
        // Only this worker, one run at a time, and a logout change the snapshots: they are still these in the update below.
        val known = syncState.read().snapshots
        val changes = fetched.map { course ->
            CourseChanges(course.id, course.name, FileChangeDetector.detect(known[course.id] ?: course.fallback, course.snapshot))
        }
        if (!isDataGone(clearsAtStart)) recordNews(changes, checkedAt)
        syncState.update { state ->
            if (isDataGone(clearsAtStart)) return@update state to Unit

            state.copy(
                snapshots = (state.snapshots + fetched.associate { it.id to it.snapshot }).filterKeys { it in enrolledIds },
                undelivered = changes.fold(state.undelivered, PendingChanges::append),
                lastCheckAt = if (checked) checkedAt else state.lastCheckAt
            ) to Unit
        }
    }

    // A logout, or another user signing in, stops this run, which still records: what it fetched must not come back after the
    // wipe. The session alone does not tell, because a user switch never goes through LOGGED_OUT.
    private fun isDataGone(clearsAtStart: Int): Boolean =
        tokenProvider.sessionState.value == SessionState.LOGGED_OUT || syncState.clearCount != clearsAtStart

    // The list of the news must not cost the notifications: if it cannot be written, these still go out.
    private suspend fun recordNews(changes: List<CourseChanges>, checkedAt: Long) {
        val outcome = resourceOf { courseNews.record(changes, checkedAt) }
        if (outcome is Resource.Error) Log.e(TAG, "News not recorded type=${outcome.throwable?.let { it::class.simpleName }}")
    }

    /** Keys of the input data; work already queued stores them, so their values must not change. */
    companion object {
        /** Set on the one-off check the app enqueues by itself, when it starts or the user signs in. */
        const val INPUT_LAUNCH_CHECK = "launch_check"

        /** Set on a check the user asked for. */
        const val INPUT_MANUAL_CHECK = "manual_check"

        private const val TAG = "CourseSyncWorker"
        private const val MAX_CONCURRENT_COURSE_SYNCS = 2
        private const val MILLIS_PER_SECOND = 1000L
        private const val MAX_ATTEMPTS = 5

        /**
         * The periodic and the one-off work can overlap. One at a time: a slow run would otherwise store contents older than
         * those of the other, and the next one would report the same file again.
         */
        private val runLock = Mutex()
    }
}
