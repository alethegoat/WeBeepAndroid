package it.polimi.webeep.feature.deadlines.data

import android.app.Application
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import it.polimi.webeep.core.common.DataError
import it.polimi.webeep.core.common.Resource
import it.polimi.webeep.core.database.dao.DaoTestBase
import it.polimi.webeep.core.network.MoodleApiService
import it.polimi.webeep.core.network.ServerFunctions
import it.polimi.webeep.core.network.dto.ActionEventDto
import it.polimi.webeep.core.network.dto.ActionEventsDto
import it.polimi.webeep.core.network.dto.EventCourseDto
import it.polimi.webeep.feature.deadlines.domain.model.Deadline
import it.polimi.webeep.util.fakes.FakeTokenProvider
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private const val DUE = 1_800_000_000L

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class DeadlinesRepositoryImplTest : DaoTestBase() {

    private val api: MoodleApiService = mockk()
    private val serverFunctions: ServerFunctions = mockk()
    private val tokens = FakeTokenProvider().apply { token = "token" }
    private val repository by lazy {
        DeadlinesRepositoryImpl(api, db.deadlineDao(), tokens, { "it" }, serverFunctions, Dispatchers.Unconfined)
    }

    private fun event(id: Long? = 1, dueAt: Long? = DUE, type: String? = "due") = ActionEventDto(
        id = id,
        name = "Homework $id is due",
        activityName = "Homework $id",
        eventType = type,
        moduleName = "assign",
        timeSort = dueAt,
        url = "https://webeep.polimi.it/mod/assign/view.php?id=$id",
        course = EventCourseDto(5, "Analisi")
    )

    private fun answer(vararg events: ActionEventDto) {
        coEvery { api.getActionEvents(any(), any(), any(), any()) } returns ActionEventsDto(events.toList())
    }

    private suspend fun refreshed(vararg events: ActionEventDto): List<Deadline> {
        answer(*events)
        assertTrue(repository.refresh() is Resource.Success)
        return repository.observeDeadlines().first()
    }

    @Test
    fun `an event becomes a deadline with its activity, course and page`() = runTest {
        assertEquals(
            listOf(
                Deadline(
                    eventId = 1,
                    courseId = 5,
                    courseName = "Analisi",
                    name = "Homework 1",
                    modName = "assign",
                    dueAt = DUE * 1000,
                    url = "https://webeep.polimi.it/mod/assign/view.php?id=1"
                )
            ),
            refreshed(event())
        )
        assertTrue(System.currentTimeMillis() - repository.observeLastSync().first()!! < 60_000)
    }

    @Test
    fun `an answer with fields missing keeps what can be shown`() = runTest {
        val bare = ActionEventDto(id = 2, name = "Quiz 1 closes", timeSort = DUE)

        val deadline = refreshed(event(id = null), event(id = 3, dueAt = null), bare).single()

        assertEquals("Quiz 1 closes", deadline.name)
        assertEquals("", deadline.modName)
        assertEquals("", deadline.courseName)
        assertNull(deadline.url)
    }

    @Test
    fun `an opening is no deadline, and what else can happen is said in full`() = runTest {
        val deadlines = refreshed(event(1, type = "open"), event(2, type = "gradingdue"), event(3, type = "close"))

        assertEquals(listOf("Homework 2 is due", "Homework 3"), deadlines.map { it.name })
    }

    @Test
    fun `names come in the language of the app and without entities`() = runTest {
        val name = "{mlang it}Prova &amp; relazione{mlang}{mlang en}Test{mlang}"

        assertEquals("Prova & relazione", refreshed(event().copy(activityName = name)).single().name)
    }

    @Test
    fun `the page loses its token, and one outside WeBeep is not kept`() = runTest {
        val deadlines = refreshed(
            event(1).copy(url = "https://webeep.polimi.it/mod/quiz/view.php?id=1&token=secret"),
            event(2).copy(url = "https://example.org/mod/quiz/view.php?id=2"),
            event(3).copy(url = "javascript:alert(1)")
        )

        assertEquals(listOf("https://webeep.polimi.it/mod/quiz/view.php?id=1", null, null), deadlines.map { it.url })
    }

    @Test
    fun `the list is the server's, soonest first, and what is done leaves it`() = runTest {
        assertEquals(listOf(2L, 1L), refreshed(event(1, DUE + 10), event(2, DUE)).map { it.eventId })

        assertEquals(listOf(1L), refreshed(event(1, DUE + 10)).map { it.eventId })
    }

    @Test
    fun `it asks from two weeks ago to half a year ahead`() = runTest {
        refreshed()

        val now = System.currentTimeMillis() / 1000
        coVerify(exactly = 1) {
            api.getActionEvents(
                match { it in now - TimeUnit.DAYS.toSeconds(14) - 60..now - TimeUnit.DAYS.toSeconds(14) },
                match { it in now + TimeUnit.DAYS.toSeconds(180) - 60..now + TimeUnit.DAYS.toSeconds(180) },
                50,
                null
            )
        }
    }

    @Test
    fun `a full page is followed by the next one`() = runTest {
        val first = List(50) { event(it + 1L, DUE + it) }
        coEvery { api.getActionEvents(any(), any(), 50, null) } returns ActionEventsDto(first)
        // The last of a page can come again when the list changes in between.
        coEvery { api.getActionEvents(any(), any(), 50, 50) } returns ActionEventsDto(listOf(first.last(), event(51, DUE + 60)))

        repository.refresh()

        assertEquals((1L..51L).toList(), repository.observeDeadlines().first().map { it.eventId })
    }

    @Test
    fun `an endless list stops after some pages`() = runTest {
        answer(*Array(50) { event(it + 1L) })

        repository.refresh()

        coVerify(exactly = 4) { api.getActionEvents(any(), any(), any(), any()) }
    }

    @Test
    fun `a failure keeps the cached list`() = runTest {
        refreshed(event())
        coEvery { api.getActionEvents(any(), any(), any(), any()) } throws IOException("offline")

        assertEquals(DataError.Network, (repository.refresh() as Resource.Error).error)

        assertEquals(1, repository.observeDeadlines().first().size)
    }

    @Test
    fun `without a session nothing is asked`() = runTest {
        tokens.token = null

        assertEquals(DataError.Unauthorized, (repository.refresh() as Resource.Error).error)

        coVerify(exactly = 0) { api.getActionEvents(any(), any(), any(), any()) }
    }

    @Test
    fun `the answer to a session that ended meanwhile is thrown away`() = runTest {
        coEvery { api.getActionEvents(any(), any(), any(), any()) } answers {
            tokens.token = "of somebody else"
            ActionEventsDto(listOf(event()))
        }

        assertTrue(repository.refresh() is Resource.Error)

        assertEquals(emptyList<Deadline>(), repository.observeDeadlines().first())
    }

    @Test
    fun `the support of the server is asked for by name`() = runTest {
        coEvery { serverFunctions.supports("core_calendar_get_action_events_by_timesort") } returns true

        assertTrue(repository.isSupported())
    }
}
