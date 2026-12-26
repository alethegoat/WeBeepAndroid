package it.polimi.webeep.feature.sync

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.TestListenableWorkerBuilder
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import it.polimi.webeep.R
import it.polimi.webeep.core.common.DataError
import it.polimi.webeep.core.common.Resource
import it.polimi.webeep.core.datastore.SessionState
import it.polimi.webeep.core.datastore.TokenProvider
import it.polimi.webeep.core.network.ServerFunctions
import it.polimi.webeep.feature.course.domain.CourseRepository
import it.polimi.webeep.feature.course.domain.model.FileResource
import it.polimi.webeep.feature.course.domain.model.Module
import it.polimi.webeep.feature.course.domain.model.Section
import it.polimi.webeep.feature.dashboard.domain.DashboardRepository
import it.polimi.webeep.feature.dashboard.domain.model.Course
import it.polimi.webeep.feature.deadlines.domain.RefreshDeadlinesUseCase
import it.polimi.webeep.feature.sync.data.AndroidNotificationAccess
import it.polimi.webeep.feature.sync.data.CourseChecker
import it.polimi.webeep.feature.sync.data.SyncNotifier
import it.polimi.webeep.feature.sync.data.SyncStateStore
import it.polimi.webeep.feature.sync.domain.FileChangeDetector
import it.polimi.webeep.feature.sync.domain.SyncNotifications
import it.polimi.webeep.feature.sync.domain.SyncStateRepository
import it.polimi.webeep.feature.sync.domain.model.ChangeType
import it.polimi.webeep.feature.sync.domain.model.SyncState
import it.polimi.webeep.util.fakes.FakeCourseNewsRepository
import it.polimi.webeep.util.fakes.FakeDeadlineReminders
import it.polimi.webeep.util.fakes.FakeDeadlinesRepository
import it.polimi.webeep.util.fakes.FakeSyncNotifications
import it.polimi.webeep.util.fakes.FakeSyncStateRepository
import java.io.File
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * Runs the real worker, detector, store and notifier end to end; only the network and the
 * database are faked.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class CourseSyncWorkerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var context: Application
    private lateinit var courseRepository: CourseRepository
    private lateinit var store: SyncStateStore
    private var cachedContents: List<Section> = emptyList()
    private var remoteContents: List<Section> = emptyList()

    private val dashboardRepository: DashboardRepository = mockk()
    private val news = FakeCourseNewsRepository()
    private val deadlines = FakeDeadlinesRepository()
    private val reminders = FakeDeadlineReminders()
    private val tokenProvider: TokenProvider = mockk()
    private val sessionState = MutableStateFlow(SessionState.ACTIVE)

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        store = SyncStateStore({ File(tempFolder.root, SyncStateStore.FILE_NAME) }, Dispatchers.IO)
        courseRepository = mockk()
        every { courseRepository.getCachedCourseContents(COURSE_ID) } answers { flowOf(cachedContents) }
        // No fetch times: every course is downloaded, which is what these tests are about.
        coEvery { courseRepository.getFetchTimes(any()) } returns null
        coEvery { courseRepository.getCourseContents(COURSE_ID) } answers { Resource.Success(remoteContents) }
        every { dashboardRepository.getCoursesFromCache() } returns flowOf(listOf(course()))
        coEvery { dashboardRepository.syncCourses() } returns Resource.Success(emptyList())
        coEvery { tokenProvider.getToken() } returns "token"
        every { tokenProvider.sessionState } returns sessionState
        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
    }

    @Test
    fun `first sync is silent, a later new file is notified`() = runTest {
        remoteContents = contents(file("a.pdf", time = 100))
        assertEquals(ListenableWorker.Result.success(), runWorker())
        assertTrue(postedNotifications().isEmpty())

        remoteContents = contents(file("a.pdf", time = 100), file("b.pdf", time = 200))
        runWorker()

        val lines = courseNotificationLines()
        assertEquals(1, lines.size)
        assertTrue(lines.single().contains("b.pdf"))
        assertNotNull(store.update { it to it.lastCheckAt })
    }

    @Test
    fun `updated file is notified`() = runTest {
        remoteContents = contents(file("a.pdf", time = 100))
        runWorker()

        remoteContents = contents(file("a.pdf", time = 300))
        runWorker()

        assertTrue(courseNotificationLines().single().contains("a.pdf"))
    }

    @Test
    fun `file already seen in the app is still notified`() = runTest {
        remoteContents = contents(file("a.pdf", time = 100))
        runWorker()

        // The course screen refreshed the cache before the background sync ran.
        remoteContents = contents(file("a.pdf", time = 100), file("b.pdf", time = 200))
        cachedContents = remoteContents
        runWorker()

        assertTrue(courseNotificationLines().single().contains("b.pdf"))
    }

    @Test
    fun `changes found while notifications are blocked are delivered later`() = runTest {
        remoteContents = contents(file("a.pdf", time = 100))
        runWorker()

        shadowOf(context).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        remoteContents = contents(file("a.pdf", time = 100), file("b.pdf", time = 200))
        runWorker()
        assertTrue(postedNotifications().isEmpty())

        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        runWorker()

        assertTrue(courseNotificationLines().single().contains("b.pdf"))
    }

    @Test
    fun `a session that expires during the run fails it and tells the user once`() = runTest {
        coEvery { dashboardRepository.syncCourses() } answers {
            sessionState.value = SessionState.EXPIRED
            Resource.Error(DataError.Unauthorized)
        }

        assertEquals(ListenableWorker.Result.failure(), runWorker())

        assertEquals(listOf(expiredTitle()), postedTitles())
    }

    @Test
    fun `the deadlines are refreshed once per run, and a failure does not fail the check`() = runTest {
        assertEquals(ListenableWorker.Result.success(), runWorker())
        assertEquals(1, deadlines.refreshCount)
        assertTrue(reminders.plannedAfter.isEmpty())

        deadlines.onRefresh = { error("Unexpected") }
        assertEquals(ListenableWorker.Result.success(), runWorker())

        deadlines.onRefresh = { Resource.Success(emptyList()) }
        runWorker()
        assertEquals(3, deadlines.refreshCount)
        assertEquals(1, reminders.plannedAfter.size)
    }

    @Test
    fun `a server without deadlines is not asked for them`() = runTest {
        deadlines.supported = false

        runWorker()

        assertEquals(0, deadlines.refreshCount)
    }

    @Test
    fun `a run that starts without a token says nothing`() = runTest {
        sessionState.value = SessionState.EXPIRED
        coEvery { tokenProvider.getToken() } returns null

        assertEquals(ListenableWorker.Result.failure(), runWorker())

        assertTrue(postedNotifications().isEmpty())
    }

    @Test
    fun `a logout during the run does not report an expired session`() = runTest {
        coEvery { dashboardRepository.syncCourses() } answers {
            sessionState.value = SessionState.LOGGED_OUT
            Resource.Error(DataError.Unauthorized)
        }

        runWorker()

        assertTrue(expiredTitle() !in postedTitles())
    }

    @Test
    fun `a course list that cannot be refreshed stops the run and tries again`() = runTest {
        remoteContents = contents(file("a.pdf", time = 100))
        runWorker()
        val before = store.update { it to it }
        coEvery { dashboardRepository.syncCourses() } returns Resource.Error(DataError.Network)
        remoteContents = contents(file("a.pdf", time = 100), file("b.pdf", time = 200))

        assertEquals(ListenableWorker.Result.retry(), runWorker())

        coVerify(exactly = 1) { courseRepository.getCourseContents(COURSE_ID) }
        assertEquals(before, store.update { it to it })
    }

    @Test
    fun `changes left by an earlier run are delivered even if the list refresh fails`() = runTest {
        remoteContents = contents(file("a.pdf", time = 100))
        runWorker()
        shadowOf(context).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        remoteContents = contents(file("a.pdf", time = 100), file("b.pdf", time = 200))
        runWorker()
        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        coEvery { dashboardRepository.syncCourses() } returns Resource.Error(DataError.Network)

        runWorker()

        assertTrue(courseNotificationLines().single().contains("b.pdf"))
    }

    @Test
    fun `retries stop at the fifth attempt`() = runTest {
        coEvery { dashboardRepository.syncCourses() } returns Resource.Error(DataError.Network)

        assertEquals(ListenableWorker.Result.retry(), runWorker(runAttemptCount = 3))
        assertEquals(ListenableWorker.Result.failure(), runWorker(runAttemptCount = 4))
    }

    @Test
    fun `the cap also applies when no course can be fetched`() = runTest {
        coEvery { courseRepository.getCourseContents(COURSE_ID) } returns Resource.Error(DataError.Network)

        assertEquals(ListenableWorker.Result.retry(), runWorker())
        assertEquals(ListenableWorker.Result.failure(), runWorker(runAttemptCount = 4))
    }

    @Test
    fun `the cap also applies to an unexpected failure`() = runTest {
        coEvery { dashboardRepository.syncCourses() } throws IllegalStateException("boom")

        assertEquals(ListenableWorker.Result.retry(), runWorker())
        assertEquals(ListenableWorker.Result.failure(), runWorker(runAttemptCount = 4))
    }

    @Test
    fun `a run writes the state once, however many courses it has`() = runTest {
        val state = FakeSyncStateRepository()
        givenTwoCourses()
        coEvery { courseRepository.getCourseContents(any()) } returns Resource.Success(contents(file("a.pdf", time = 100)))

        worker(state = state, notifications = FakeSyncNotifications()).doWork()

        assertEquals(1, state.updateCount)
        assertEquals(setOf(COURSE_ID, OTHER_COURSE_ID), state.state.snapshots.keys)
    }

    @Test
    fun `a stopped run records what it fetched and keeps the other snapshots`() = runTest {
        val state = FakeSyncStateRepository()
        val old = snapshotOf(file("a.pdf", time = 100))
        state.state = SyncState(snapshots = mapOf(COURSE_ID to old, OTHER_COURSE_ID to old), lastCheckAt = 1L)
        givenTwoCourses()
        coEvery { courseRepository.getCourseContents(COURSE_ID) } returns
            Resource.Success(contents(file("a.pdf", time = 100), file("b.pdf", time = 200)))
        coEvery { courseRepository.getCourseContents(OTHER_COURSE_ID) } coAnswers { awaitCancellation() }
        var result: ListenableWorker.Result? = null
        val run = launch { result = worker(state = state, notifications = FakeSyncNotifications()).doWork() }
        runCurrent()

        run.cancelAndJoin()

        assertNull(result)
        assertEquals(1, state.updateCount)
        assertEquals(listOf("a.pdf", "b.pdf"), state.state.snapshots.getValue(COURSE_ID).map { it.filename })
        assertEquals(old, state.state.snapshots.getValue(OTHER_COURSE_ID))
        assertEquals(listOf("b.pdf"), state.state.undelivered.single().changes.map { it.filename })
        assertTrue(state.state.lastCheckAt!! > 1L)
    }

    @Test
    fun `a run stopped before fetching anything does not count as a check`() = runTest {
        val state = FakeSyncStateRepository()
        state.state = SyncState(snapshots = mapOf(COURSE_ID to snapshotOf(file("a.pdf", time = 100))), lastCheckAt = 1L)
        val before = state.state
        coEvery { courseRepository.getCourseContents(COURSE_ID) } coAnswers { awaitCancellation() }
        val run = launch { worker(state = state, notifications = FakeSyncNotifications()).doWork() }
        runCurrent()

        run.cancelAndJoin()

        assertEquals(before, state.state)
    }

    @Test
    fun `a run stopped by a logout leaves nothing behind`() = runTest {
        val state = FakeSyncStateRepository()
        givenTwoCourses()
        coEvery { courseRepository.getCourseContents(COURSE_ID) } returns Resource.Success(contents(file("a.pdf", time = 100)))
        coEvery { courseRepository.getCourseContents(OTHER_COURSE_ID) } coAnswers { awaitCancellation() }
        val run = launch { worker(state = state, notifications = FakeSyncNotifications()).doWork() }
        runCurrent()

        sessionState.value = SessionState.LOGGED_OUT
        state.clear()
        run.cancelAndJoin()

        assertEquals(SyncState(), state.state)
        assertTrue(news.recorded.isEmpty())
    }

    @Test
    fun `a run stopped by another user signing in leaves nothing behind`() = runTest {
        val state = FakeSyncStateRepository()
        givenTwoCourses()
        sessionState.value = SessionState.EXPIRED
        coEvery { courseRepository.getCourseContents(COURSE_ID) } returns Resource.Success(contents(file("a.pdf", time = 100)))
        coEvery { courseRepository.getCourseContents(OTHER_COURSE_ID) } coAnswers { awaitCancellation() }
        val run = launch { worker(state = state, notifications = FakeSyncNotifications()).doWork() }
        runCurrent()

        // AuthRepositoryImpl.saveAuthData for user B: wipe, then the new session. LOGGED_OUT is never passed through.
        state.clear()
        sessionState.value = SessionState.ACTIVE
        run.cancelAndJoin()

        assertEquals(SyncState(), state.state)
        assertTrue(news.recorded.isEmpty())
    }

    @Test
    fun `two runs that overlap work one after the other`() = runTest {
        val state = FakeSyncStateRepository()
        state.state = SyncState(
            snapshots = mapOf(
                COURSE_ID to snapshotOf(file("a.pdf", time = 100)),
                OTHER_COURSE_ID to snapshotOf(file("x.pdf", time = 100))
            )
        )
        givenTwoCourses()
        // The teacher adds b.pdf after the slow run has read the first course.
        var published = false
        val release = CompletableDeferred<Unit>()
        var otherCalls = 0
        coEvery { courseRepository.getCourseContents(COURSE_ID) } coAnswers {
            val files = listOfNotNull(file("a.pdf", time = 100), file("b.pdf", time = 200).takeIf { published })
            Resource.Success(contents(*files.toTypedArray()))
        }
        coEvery { courseRepository.getCourseContents(OTHER_COURSE_ID) } coAnswers {
            if (++otherCalls == 1) release.await()
            Resource.Success(contents(file("x.pdf", time = 100), file("y.pdf", time = 200)))
        }

        val slow = launch { worker(state = state, notifications = FakeSyncNotifications()).doWork() }
        runCurrent()
        published = true
        val manual = launch { worker(state = state, notifications = FakeSyncNotifications()).doWork() }
        runCurrent()
        assertEquals("The second run waits for the first", 1, otherCalls)
        release.complete(Unit)
        slow.join()
        manual.join()

        assertEquals(snapshotOf(file("a.pdf", time = 100), file("b.pdf", time = 200)), state.state.snapshots[COURSE_ID])

        val undelivered = state.state.undelivered.associate { course -> course.courseId to course.changes.map { it.filename } }
        assertEquals(mapOf(COURSE_ID to listOf("b.pdf"), OTHER_COURSE_ID to listOf("y.pdf")), undelivered)
    }

    @Test
    fun `the first look at a course is not news, a later change is`() = runTest {
        remoteContents = contents(file("a.pdf", time = 100))
        runWorker()
        assertTrue(recordedNews().isEmpty())

        remoteContents = contents(file("a.pdf", time = 300), file("b.pdf", time = 200))
        runWorker()

        assertEquals(mapOf("a.pdf" to ChangeType.UPDATED, "b.pdf" to ChangeType.ADDED), recordedNews())
    }

    @Test
    fun `the news are recorded before the snapshots that hide them`() = runTest {
        val state = FakeSyncStateRepository()
        state.state = SyncState(snapshots = mapOf(COURSE_ID to snapshotOf(file("a.pdf", time = 100))))
        remoteContents = contents(file("a.pdf", time = 100), file("b.pdf", time = 200))
        var updatesBefore = -1
        news.onRecord = { updatesBefore = state.updateCount }

        worker(state = state, notifications = FakeSyncNotifications()).doWork()

        assertEquals(0, updatesBefore)
        assertEquals(mapOf("b.pdf" to ChangeType.ADDED), recordedNews())
    }

    @Test
    fun `news that cannot be written do not cost the notifications`() = runTest {
        remoteContents = contents(file("a.pdf", time = 100))
        runWorker()
        news.onRecord = { throw IllegalStateException("disk full") }

        remoteContents = contents(file("a.pdf", time = 100), file("b.pdf", time = 200))

        assertEquals(ListenableWorker.Result.success(), runWorker())
        assertTrue(courseNotificationLines().single().contains("b.pdf"))
    }

    private fun recordedNews() = news.recorded.flatten().flatMap { it.changes }.associate { it.filename to it.type }

    private fun givenTwoCourses() {
        every { dashboardRepository.getCoursesFromCache() } returns flowOf(listOf(course(), course(OTHER_COURSE_ID)))
        every { courseRepository.getCachedCourseContents(OTHER_COURSE_ID) } returns flowOf(emptyList())
    }

    private fun snapshotOf(vararg files: FileResource) = FileChangeDetector.snapshot(contents(*files))

    private fun expiredTitle() = context.getString(R.string.session_expired_notification_title)

    private fun postedTitles() = postedNotifications().map { it.extras.getString(Notification.EXTRA_TITLE) }

    private suspend fun runWorker(runAttemptCount: Int = 0): ListenableWorker.Result = worker(runAttemptCount).doWork()

    private fun worker(
        runAttemptCount: Int = 0,
        state: SyncStateRepository = store,
        notifications: SyncNotifications = SyncNotifier(context, store, AndroidNotificationAccess(context)) { false }
    ): CourseSyncWorker = TestListenableWorkerBuilder.from(context, CourseSyncWorker::class.java)
        .setRunAttemptCount(runAttemptCount)
        .setWorkerFactory(object : WorkerFactory() {
            override fun createWorker(appContext: Context, workerClassName: String, workerParameters: WorkerParameters): ListenableWorker =
                CourseSyncWorker(
                    appContext,
                    workerParameters,
                    checker(),
                    dashboardRepository,
                    tokenProvider,
                    state,
                    news,
                    RefreshDeadlinesUseCase(deadlines, reminders),
                    notifications
                )
        })
        .build()

    private fun checker() = CourseChecker(courseRepository, mockk<ServerFunctions>())

    private fun postedNotifications(): List<Notification> {
        val manager = context.getSystemService(NotificationManager::class.java)
        return shadowOf(manager).allNotifications
    }

    private fun courseNotificationLines(): List<String> {
        val manager = context.getSystemService(NotificationManager::class.java)
        val notification = shadowOf(manager).getNotification(COURSE_ID)
        assertNotNull("No notification posted for the course", notification)
        return notification.extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
            .orEmpty()
            .map { it.toString() }
    }

    private fun course(id: Int = COURSE_ID) = Course(
        id = id,
        shortname = "AN1",
        fullname = "Analisi 1",
        summary = null,
        courseImage = null,
        progress = null,
        isFavourite = false,
        category = null,
        startDate = 0L,
        endDate = 0L
    )

    private fun contents(vararg files: FileResource) = listOf(
        Section(
            id = 1,
            name = "Materiale",
            summary = null,
            sectionNumber = 0,
            modules = listOf(
                Module(
                    id = 10,
                    name = "Slides",
                    modName = "folder",
                    iconUrl = null,
                    description = null,
                    url = null,
                    files = files.toList()
                )
            )
        )
    )

    private fun file(name: String, time: Long) = FileResource(
        filename = name,
        filepath = "/",
        fileUrl = "https://webeep.polimi.it/webservice/pluginfile.php/5/mod_folder/content/1/$name",
        fileSize = 1_000L,
        mimeType = "application/pdf",
        timeModified = time
    )

    private companion object {
        const val COURSE_ID = 42
        const val OTHER_COURSE_ID = 43
    }
}
