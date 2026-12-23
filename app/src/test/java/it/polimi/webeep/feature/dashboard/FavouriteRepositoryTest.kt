package it.polimi.webeep.feature.dashboard

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import it.polimi.webeep.core.common.DataError
import it.polimi.webeep.core.common.MoodleException
import it.polimi.webeep.core.common.Resource
import it.polimi.webeep.core.database.dao.DaoTestBase
import it.polimi.webeep.core.network.MoodleApiService
import it.polimi.webeep.core.network.ServerFunctions
import it.polimi.webeep.core.network.dto.CourseDto
import it.polimi.webeep.feature.dashboard.data.DashboardRepositoryImpl
import it.polimi.webeep.util.fakes.FakeTokenProvider
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Favourites against a real database: what matters is what the cache holds while calls are on their way. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class FavouriteRepositoryTest : DaoTestBase() {

    private val api: MoodleApiService = mockk()
    private val serverFunctions: ServerFunctions = mockk()
    private val tokens = FakeTokenProvider().apply {
        token = "token"
        userId = 1
    }
    private lateinit var repository: DashboardRepositoryImpl

    @Before
    fun setUp() = runTest {
        db.courseDao().insertCourse(course(5))
        // The database runs its queries on its own threads: the dispatcher of the repository only maps.
        repository = DashboardRepositoryImpl(api, db.courseDao(), tokens, { "it" }, serverFunctions, Dispatchers.Unconfined)
    }

    private suspend fun cached() = db.courseDao().getCourseById(5)!!.isFavourite

    private fun answer(favourite: Boolean): CompletableDeferred<Unit> {
        val answer = CompletableDeferred<Unit>()
        coEvery { api.setFavouriteCourse(5, favourite) } coAnswers { answer.await() }
        return answer
    }

    private fun dto(favourite: Boolean) = CourseDto(id = 5, shortname = "C5", fullname = "Renamed", isfavourite = favourite)

    /** Starts the call and waits until it is at the server, its change already written. */
    private suspend fun TestScope.send(favourite: Boolean): Deferred<Resource<Unit>> {
        val call = async(UnconfinedTestDispatcher(testScheduler)) { repository.setFavourite(5, favourite) }
        waitUntil { cached() == favourite }
        return call
    }

    // Room answers on its own threads, which the test clock knows nothing about.
    private suspend fun waitUntil(condition: suspend () -> Boolean) {
        val end = System.currentTimeMillis() + 5_000
        while (!condition()) {
            check(System.currentTimeMillis() < end) { "Timed out" }
            Thread.sleep(5)
            kotlinx.coroutines.yield()
        }
    }

    @Test
    fun `the support of the server is asked for by name`() = runTest {
        coEvery { serverFunctions.supports("core_course_set_favourite_courses") } returns true

        assertTrue(repository.canSetFavourite())
    }

    @Test
    fun `the cache changes before the server answers and stays when it accepts`() = runTest {
        val server = answer(true)

        val call = send(true)
        assertTrue(call.isActive)
        server.complete(Unit)

        assertEquals(Resource.Success(Unit), call.await())
        assertEquals(true, cached())
    }

    @Test
    fun `a refused change is undone`() = runTest {
        val server = answer(true)
        val call = send(true)

        server.completeExceptionally(IOException("offline"))

        assertEquals(DataError.Network, (call.await() as Resource.Error).error)
        assertEquals(false, cached())
    }

    @Test
    fun `two refused changes go back to what the server holds`() = runTest {
        val first = answer(true)
        val second = answer(false)
        val on = send(true)
        val off = send(false)

        first.completeExceptionally(IOException())
        on.await()
        second.completeExceptionally(IOException())
        off.await()

        assertEquals(false, cached())
    }

    @Test
    fun `changes reach the server one at a time and the last one stays`() = runTest {
        val first = answer(true)
        coEvery { api.setFavouriteCourse(5, false) } returns Unit
        val on = send(true)
        val off = send(false)

        coVerify(exactly = 0) { api.setFavouriteCourse(5, false) }
        first.complete(Unit)
        on.await()
        off.await()

        coVerify(exactly = 1) { api.setFavouriteCourse(5, false) }
        assertEquals(false, cached())
    }

    @Test
    fun `a refused last change goes back to the accepted one`() = runTest {
        val first = answer(true)
        coEvery { api.setFavouriteCourse(5, false) } throws IOException()
        val on = send(true)
        val off = send(false)

        first.complete(Unit)
        on.await()
        off.await()

        assertEquals(true, cached())
    }

    @Test
    fun `a list asked for before the change does not undo it`() = runTest {
        val list = CompletableDeferred<List<CourseDto>>()
        coEvery { api.getEnrolledCourses(userId = 1) } coAnswers { list.await() }
        coEvery { api.setFavouriteCourse(5, true) } returns Unit
        val sync = async(UnconfinedTestDispatcher(testScheduler)) { repository.syncCourses() }

        assertEquals(Resource.Success(Unit), repository.setFavourite(5, true))
        list.complete(listOf(dto(favourite = false)))

        val courses = (sync.await() as Resource.Success).data
        assertEquals(listOf(true), courses.map { it.isFavourite })
        assertEquals(true, cached())
        assertEquals("Renamed", db.courseDao().getCourseById(5)!!.fullname)
    }

    @Test
    fun `a list that arrives while the change is on its way does not undo it`() = runTest {
        coEvery { api.getEnrolledCourses(userId = 1) } returns listOf(dto(favourite = false))
        val server = answer(true)
        val call = send(true)

        repository.syncCourses()
        assertEquals(true, cached())

        server.complete(Unit)
        call.await()
    }

    @Test
    fun `a list asked for after the change has the last word`() = runTest {
        coEvery { api.setFavouriteCourse(5, true) } returns Unit
        repository.setFavourite(5, true)
        // Removed on the website since.
        coEvery { api.getEnrolledCourses(userId = 1) } returns listOf(dto(favourite = false))

        repository.syncCourses()

        assertEquals(false, cached())
    }

    @Test
    fun `without a session nothing changes`() = runTest {
        tokens.token = null

        val result = repository.setFavourite(5, true)

        assertEquals(DataError.Unauthorized, (result as Resource.Error).error)
        assertEquals(false, cached())
    }

    @Test
    fun `a change waiting when the account changes is not sent`() = runTest {
        val first = answer(true)
        coEvery { api.setFavouriteCourse(5, false) } returns Unit
        val on = send(true)
        val off = send(false)

        tokens.token = "other"
        first.complete(Unit)
        on.await()

        assertTrue(off.await() is Resource.Error)
        coVerify(exactly = 0) { api.setFavouriteCourse(5, false) }
    }

    @Test
    fun `a change refused because the session is over is undone`() = runTest {
        val server = answer(true)
        val call = send(true)

        // The token goes before the answer reaches the repository; the user, who still owns the cache, stays.
        tokens.token = null
        server.completeExceptionally(MoodleException("invalidtoken", "Invalid token"))

        assertEquals(DataError.Unauthorized, (call.await() as Resource.Error).error)
        assertEquals(false, cached())
    }

    @Test
    fun `a change refused after another user signed in leaves their courses alone`() = runTest {
        val server = answer(true)
        val call = send(true)

        tokens.token = "other"
        tokens.userId = 2
        server.completeExceptionally(IOException())

        assertTrue(call.await() is Resource.Error)
        assertEquals(true, cached())
    }

    @Test
    fun `changes are sent even if the screen that asked for them is gone`() = runTest {
        val first = answer(true)
        coEvery { api.setFavouriteCourse(5, false) } returns Unit
        val on = send(true)
        val off = send(false)

        // The waiting one first, or the end of the other would let it go before it is cancelled.
        off.cancel()
        on.cancel()
        first.complete(Unit)
        on.join()
        off.join()

        coVerify(exactly = 1) { api.setFavouriteCourse(5, false) }
        assertEquals(false, cached())
    }
}
