package it.polimi.webeep.feature.sync

import android.app.Application
import android.content.Context
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.workDataOf
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import it.polimi.webeep.core.common.MoodleException
import it.polimi.webeep.core.database.dao.DaoTestBase
import it.polimi.webeep.core.datastore.SessionState
import it.polimi.webeep.core.datastore.TokenProvider
import it.polimi.webeep.core.network.MoodleApiService
import it.polimi.webeep.core.network.ServerFunctionsCache
import it.polimi.webeep.core.network.dto.CourseDto
import it.polimi.webeep.core.network.dto.CourseModuleDto
import it.polimi.webeep.core.network.dto.CourseSectionDto
import it.polimi.webeep.core.network.dto.FunctionDto
import it.polimi.webeep.core.network.dto.ModuleContentDto
import it.polimi.webeep.core.network.dto.SiteInfoDto
import it.polimi.webeep.core.network.dto.UpdatedInstanceDto
import it.polimi.webeep.core.network.dto.UpdatesSinceDto
import it.polimi.webeep.feature.course.data.CourseRepositoryImpl
import it.polimi.webeep.feature.dashboard.data.DashboardRepositoryImpl
import it.polimi.webeep.feature.deadlines.domain.RefreshDeadlinesUseCase
import it.polimi.webeep.feature.news.data.CourseNewsRepositoryImpl
import it.polimi.webeep.feature.sync.data.CourseChecker
import it.polimi.webeep.feature.sync.data.SyncStateStore
import it.polimi.webeep.feature.sync.domain.model.SyncState
import it.polimi.webeep.util.fakes.FakeDeadlineReminders
import it.polimi.webeep.util.fakes.FakeDeadlinesRepository
import it.polimi.webeep.util.fakes.FakeSyncNotifications
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Runs the worker over the real repositories, database and store; only Moodle is faked, and it counts what it is asked. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class IncrementalSyncTest : DaoTestBase() {

    /** A course of the fake server: each file is a name and the server's modification time, in seconds. */
    private class RemoteCourse(val id: Int, var endDate: Long = 0L) {
        val files = CopyOnWriteArrayList<Pair<String, Long>>()
    }

    private inner class FakeMoodle : MoodleApiService {
        val remote = mutableListOf<RemoteCourse>()
        val calls = CopyOnWriteArrayList<String>()
        var functions = listOf(UPDATES_SINCE)
        var lightFailure: (() -> Throwable)? = null

        /** Runs after the answer to a light call was decided, before it arrives. */
        var whileAnswering: suspend (Int) -> Unit = {}

        fun count(prefix: String) = calls.count { it.startsWith(prefix) }

        override suspend fun getSiteInfo(wsToken: String?): SiteInfoDto {
            calls += "site"
            return SiteInfoDto(userid = USER, functions = functions.map { FunctionDto(name = it) })
        }

        override suspend fun getEnrolledCourses(wsToken: String?, userId: Int): List<CourseDto> {
            calls += "list"
            return remote.map { CourseDto(id = it.id, fullname = "Course ${it.id}", enddate = it.endDate) }
        }

        override suspend fun getCourseContents(wsToken: String?, courseId: Int): List<CourseSectionDto> {
            calls += "full $courseId"
            val files = course(courseId).files.map { (name, time) ->
                ModuleContentDto(type = "file", filename = name, filepath = "/", filesize = 10L, timemodified = time, fileurl = name)
            }
            val module = CourseModuleDto(id = courseId * 10, modname = "folder", contents = files)
            return listOf(CourseSectionDto(id = courseId * 100, modules = listOf(module)))
        }

        override suspend fun getUpdatesSince(wsToken: String?, courseId: Int, since: Long, filter: List<String>): UpdatesSinceDto {
            calls += "light $courseId"
            lightFailure?.let { throw it() }
            val changed = course(courseId).files.any { it.second > since }
            whileAnswering(courseId)
            return UpdatesSinceDto(instances = if (changed) listOf(UpdatedInstanceDto(id = courseId * 10)) else emptyList())
        }

        override suspend fun getActionEvents(from: Long, to: Long, limit: Int, afterEventId: Long?) = error("unused")

        override suspend fun setFavouriteCourse(courseId: Int, favourite: Boolean) = error("unused")

        private fun course(id: Int) = remote.first { it.id == id }
    }

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val moodle = FakeMoodle()
    private val tokens: TokenProvider = mockk()
    private val session = MutableStateFlow(SessionState.ACTIVE)
    private val notifications = FakeSyncNotifications()
    private lateinit var context: Application
    private lateinit var store: SyncStateStore

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        store = SyncStateStore({ File(tempFolder.root, SyncStateStore.FILE_NAME) }, Dispatchers.IO)
        coEvery { tokens.getToken() } answers { "token".takeIf { session.value == SessionState.ACTIVE } }
        coEvery { tokens.getUserId() } returns USER
        every { tokens.sessionState } returns session
        moodle.remote += RemoteCourse(COURSE).apply { files += "a.pdf" to secondsAgo(10 * DAY) }
    }

    @Test
    fun `the first check downloads the course without asking whether it changed`() = runTest {
        run()

        assertEquals(1, moodle.count("full"))
        assertEquals(0, moodle.count("light"))
    }

    @Test
    fun `an unchanged course costs one light call, moves the times and keeps its snapshot`() = runTest {
        run()
        age(HOUR)
        val before = state()
        val times = times()
        moodle.calls.clear()

        assertEquals(ListenableWorker.Result.success(), run())

        assertEquals(listOf("list", "site", "light $COURSE"), moodle.calls)
        assertTrue(times().first > times.first)
        assertEquals(times.second, times().second)
        assertEquals(before.snapshots, state().snapshots)
        assertTrue(state().lastCheckAt!! > before.lastCheckAt!!)
    }

    @Test
    fun `a changed course is downloaded and its new file notified once`() = runTest {
        run()
        run()
        publish("b.pdf")
        moodle.calls.clear()

        run()

        assertEquals(1, moodle.count("light"))
        assertEquals(1, moodle.count("full"))
        run()
        run()
        assertEquals(listOf("b.pdf"), notified())
    }

    @Test
    fun `a full fetch is due after twelve hours and when the clock moved back`() = runTest {
        run()
        listOf(12 * HOUR, -HOUR).forEach { shift ->
            age(shift)
            moodle.calls.clear()

            run()

            assertEquals("shift $shift", 1, moodle.count("full"))
            assertEquals("shift $shift", 0, moodle.count("light"))
        }
    }

    @Test
    fun `without the server function every course is downloaded`() = runTest {
        moodle.functions = emptyList()
        run()
        moodle.calls.clear()

        run()

        assertEquals(1, moodle.count("full"))
        assertEquals(0, moodle.count("light"))
    }

    @Test
    fun `an error on the light call falls back to the full fetch`() = runTest {
        run()
        moodle.lightFailure = { MoodleException("servererror", "boom") }
        moodle.calls.clear()

        assertEquals(ListenableWorker.Result.success(), run())

        assertEquals(1, moodle.count("full"))
    }

    @Test
    fun `an expired session on the light call stops there`() = runTest {
        run()
        moodle.lightFailure = {
            session.value = SessionState.EXPIRED
            MoodleException("invalidtoken", "Invalid token")
        }
        moodle.calls.clear()

        assertEquals(ListenableWorker.Result.failure(), run())

        assertEquals(0, moodle.count("full"))
        assertEquals(1, notifications.expiredNotifyCount)
    }

    @Test
    fun `a course long over is checked once a week, or when the user asks`() = runTest {
        moodle.remote.single().endDate = secondsAgo(31 * DAY)
        run()
        age(6 * DAY)
        store.update { it.copy(lastCheckAt = 1L) to Unit }
        moodle.calls.clear()

        run()
        assertEquals(0, moodle.count("full") + moodle.count("light"))
        assertTrue("a check with nothing due still counts", state().lastCheckAt!! > 1L)

        age(2 * DAY)
        run()
        assertEquals(1, moodle.count("full"))

        moodle.calls.clear()
        run(manual = true)
        assertEquals(1, moodle.count("light"))
    }

    @Test
    fun `a manual check downloads what was last downloaded over an hour ago`() = runTest {
        run()
        moodle.calls.clear()
        run(manual = true)
        assertEquals(listOf(0, 1), listOf(moodle.count("full"), moodle.count("light")))

        age(HOUR)
        moodle.calls.clear()
        run(manual = true)

        assertEquals(listOf(1, 0), listOf(moodle.count("full"), moodle.count("light")))
    }

    @Test
    fun `opening the app again within thirty minutes requests nothing`() = runTest {
        run(launch = true)
        val checkedAt = state().lastCheckAt
        moodle.calls.clear()

        assertEquals(ListenableWorker.Result.success(), run(launch = true))

        assertEquals(emptyList<String>(), moodle.calls)
        assertEquals(checkedAt, state().lastCheckAt)
        age(HOUR / 2)
        run(launch = true)
        assertEquals(1, moodle.count("light"))
    }

    @Test
    fun `a check stopped half way does not count for the courses it did not reach`() = runTest {
        moodle.remote += RemoteCourse(OTHER)
        run()
        age(HOUR)
        val stopped = CompletableDeferred<Unit>()
        moodle.whileAnswering = { id ->
            if (id == OTHER) {
                stopped.complete(Unit)
                awaitCancellation()
            }
        }
        val first = launch { run(launch = true) }
        stopped.await()
        first.cancelAndJoin()
        moodle.whileAnswering = {}
        moodle.calls.clear()

        run(launch = true)

        assertEquals(1, moodle.count("list"))
        assertEquals(1, moodle.count("light $OTHER"))
    }

    @Test
    fun `a file published while a course is being checked is found by the next check`() = runTest {
        run()
        // The server's clock is half an hour behind the device's.
        moodle.whileAnswering = { moodle.remote.single().files += "b.pdf" to secondsAgo(HOUR / 2) }
        run()
        assertEquals(emptyList<String>(), notified())
        moodle.whileAnswering = {}

        run()

        assertEquals(listOf("b.pdf"), notified())
    }

    @Test
    fun `a file first seen by opening the course is still notified`() = runTest {
        run()
        // Older than what the next light call would ask about once the app has downloaded the course.
        moodle.remote.single().files += "b.pdf" to secondsAgo(2 * HOUR)
        courseRepository().getCourseContents(COURSE)

        run()

        assertEquals(listOf("b.pdf"), notified())
    }

    @Test
    fun `a launch check does not skip a course where the app saw something new`() = runTest {
        run(launch = true)
        publish("b.pdf")
        courseRepository().getCourseContents(COURSE)

        run(launch = true)

        assertEquals(listOf("b.pdf"), notified())
        assertEquals(listOf("b.pdf"), db.courseChangeDao().observeAll().first().map { it.change.filename })
    }

    /**
     * Before the incremental sync a check of 12 unchanged courses made 13 requests: the course list and 12 full downloads. It
     * now makes as many, but the 12 are light calls with no content; the first check of a process may add one site info.
     */
    @Test
    fun `a check of twelve unchanged courses downloads none of them`() = runTest {
        repeat(11) { moodle.remote += RemoteCourse(OTHER + it) }
        run()
        val functions = ServerFunctionsCache({ moodle }, tokens)
        functions.supports(UPDATES_SINCE)
        moodle.calls.clear()

        run(functions = functions)

        assertEquals(13, moodle.calls.size)
        assertEquals(1, moodle.count("list"))
        assertEquals(12, moodle.count("light"))
    }

    private fun courseRepository() =
        CourseRepositoryImpl(moodle, db.courseContentDao(), db.courseDao(), tokens, { "it" }, Dispatchers.Unconfined)

    private suspend fun run(
        manual: Boolean = false,
        launch: Boolean = false,
        functions: ServerFunctionsCache = ServerFunctionsCache({ moodle }, tokens)
    ): ListenableWorker.Result {
        val checker = CourseChecker(courseRepository(), functions)
        val dashboard = DashboardRepositoryImpl(moodle, db.courseDao(), tokens, { "it" }, mockk(), Dispatchers.Unconfined)
        val news = CourseNewsRepositoryImpl(db.courseChangeDao(), Dispatchers.Unconfined)
        return TestListenableWorkerBuilder.from(context, CourseSyncWorker::class.java)
            .setInputData(
                workDataOf(CourseSyncWorker.INPUT_MANUAL_CHECK to manual, CourseSyncWorker.INPUT_LAUNCH_CHECK to launch)
            )
            .setWorkerFactory(object : WorkerFactory() {
                override fun createWorker(
                    appContext: Context,
                    workerClassName: String,
                    workerParameters: WorkerParameters
                ): ListenableWorker = CourseSyncWorker(
                    appContext,
                    workerParameters,
                    checker,
                    dashboard,
                    tokens,
                    store,
                    news,
                    RefreshDeadlinesUseCase(FakeDeadlinesRepository().apply { supported = false }, FakeDeadlineReminders()),
                    notifications
                )
            })
            .build()
            .doWork()
    }

    /** Moves the stored fetch times [millis] into the past, or into the future if negative. */
    private fun age(millis: Long) {
        db.openHelper.writableDatabase.execSQL(
            "UPDATE course_sync_meta SET lastSyncedAt = lastSyncedAt - $millis, lastFullSyncAt = lastFullSyncAt - $millis"
        )
    }

    private suspend fun times(): Pair<Long, Long> = db.courseContentDao().getSyncMeta(COURSE)!!.let { it.lastSyncedAt to it.lastFullSyncAt }

    private fun publish(name: String) {
        moodle.remote.first { it.id == COURSE }.files += name to secondsAgo(0L)
    }

    private fun secondsAgo(millis: Long) = (System.currentTimeMillis() - millis) / 1000

    private suspend fun state(): SyncState = store.read()

    // The fake notifier delivers nothing, so what a check found stays listed, once per file.
    private suspend fun notified(): List<String> = state().undelivered.flatMap { course -> course.changes.map { it.filename } }

    private companion object {
        const val USER = 7
        const val COURSE = 42
        const val OTHER = 43
        const val HOUR = 60 * 60 * 1000L
        const val DAY = 24 * HOUR
        const val UPDATES_SINCE = "core_course_get_updates_since"
    }
}
