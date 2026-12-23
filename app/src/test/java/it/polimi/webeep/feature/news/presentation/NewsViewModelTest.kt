package it.polimi.webeep.feature.news.presentation

import app.cash.turbine.test
import it.polimi.webeep.feature.course.domain.model.FileResource
import it.polimi.webeep.feature.news.domain.model.NewsItem
import it.polimi.webeep.feature.sync.domain.model.ChangeType
import it.polimi.webeep.navigation.FileViewer
import it.polimi.webeep.util.MainDispatcherRule
import it.polimi.webeep.util.fakes.FakeCourseNewsRepository
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

private const val FILE_URL = "https://webeep.polimi.it/webservice/pluginfile.php/1/a.pdf"

@OptIn(ExperimentalCoroutinesApi::class)
class NewsViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repository = FakeCourseNewsRepository()
    private val viewModel by lazy { NewsViewModel(repository, UnconfinedTestDispatcher()) }
    private val today = LocalDate.of(2026, 12, 23)

    private fun item(id: Long, day: LocalDate = today, courseId: Int = 1, isSeen: Boolean = false, url: String? = FILE_URL) = NewsItem(
        id = id,
        courseId = courseId,
        courseName = "05251$courseId - Corso $courseId (Rossi Mario) [2026-27]",
        filename = "$id.pdf",
        type = ChangeType.ADDED,
        detectedAt = day.atTime(LocalTime.NOON).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
        isSeen = isSeen,
        file = url?.let { FileResource("$id.pdf", "/", it, 1L, "application/pdf", 9L) }
    )

    /** Keeps the state collected, as the screen does. */
    private fun TestScope.show(vararg items: NewsItem) {
        repository.news.value = items.toList()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
    }

    private fun days() = (viewModel.uiState.value.content as NewsContent.Days).days

    private fun rows() = days().flatMap { it.courses }.flatMap { it.files }

    private fun unseen() = rows().filter { it.isUnseen }.map { it.id }

    @Test
    fun `without news the list is empty, not loading`() = runTest {
        show()

        assertEquals(NewsContent.Empty, viewModel.uiState.value.content)
        assertFalse(viewModel.uiState.value.hasUnseen)
    }

    @Test
    fun `news are grouped by day and course, in the order they come`() = runTest {
        show(item(1), item(2, courseId = 2), item(3), item(4, day = today.minusDays(1)))

        assertEquals(listOf(today, today.minusDays(1)), days().map { it.date })
        assertEquals(
            listOf("Corso 1" to listOf(1L, 3L), "Corso 2" to listOf(2L)),
            days()[0].courses.map { c ->
                c.title to
                    c.files.map { it.id }
            }
        )
        assertEquals(listOf(4L), days()[1].courses.single().files.map { it.id })
    }

    @Test
    fun `a row that was shown is seen but keeps its mark for the visit`() = runTest {
        show(item(1), item(2), item(3, isSeen = true))

        viewModel.onAction(NewsAction.FilesShown(setOf(1L, 3L)))

        assertEquals(listOf(1L), repository.seenIds)
        assertEquals(listOf(1L, 2L), unseen())
    }

    @Test
    fun `a row shown again is not written twice`() = runTest {
        show(item(1))

        repeat(2) { viewModel.onAction(NewsAction.FilesShown(setOf(1L))) }

        assertEquals(listOf(1L), repository.seenIds)
    }

    @Test
    fun `marking all clears every mark, on screen or not`() = runTest {
        show(item(1), item(2))
        viewModel.onAction(NewsAction.FilesShown(setOf(1L)))

        viewModel.onAction(NewsAction.MarkAllSeen)

        assertTrue(unseen().isEmpty())
        assertFalse(viewModel.uiState.value.hasUnseen)
        assertTrue(repository.news.value.all { it.isSeen })
    }

    @Test
    fun `opening a file clears its mark and leads to the viewer`() = runTest {
        show(item(1), item(2))

        viewModel.effects.test {
            viewModel.onAction(NewsAction.OpenFile(rows().first()))

            val route = FileViewer(FILE_URL, "1.pdf", "application/pdf", courseId = 1, timeModified = 9L)
            assertEquals(NewsEffect.OpenViewer(route), awaitItem())
        }
        assertEquals(listOf(2L), unseen())
    }

    @Test
    fun `a web link opens outside the app, without the token`() = runTest {
        show(item(1, url = "https://example.com/x?token=secret"))

        viewModel.onAction(NewsAction.OpenFile(rows().single()))

        assertEquals(NewsEffect.OpenLink("https://example.com/x"), viewModel.effects.first())
    }

    @Test
    fun `a file that is gone leads to its course`() = runTest {
        show(item(1, courseId = 2, url = null))

        viewModel.onAction(NewsAction.OpenFile(rows().single()))

        assertEquals(NewsEffect.OpenCourse(2), viewModel.effects.first())
    }
}
