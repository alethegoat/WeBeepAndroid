package it.polimi.webeep.feature.search.presentation

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import it.polimi.webeep.feature.course.domain.model.FileResource
import it.polimi.webeep.feature.dashboard.domain.model.Course
import it.polimi.webeep.feature.download.domain.model.DownloadSnapshot
import it.polimi.webeep.feature.download.domain.model.DownloadState
import it.polimi.webeep.feature.download.domain.model.DownloadableFile
import it.polimi.webeep.feature.download.domain.model.DownloadedCopy
import it.polimi.webeep.feature.search.domain.model.SearchEntry
import it.polimi.webeep.feature.search.domain.model.SearchTarget
import it.polimi.webeep.navigation.FileViewer
import it.polimi.webeep.util.MainDispatcherRule
import it.polimi.webeep.util.fakes.FakeDashboardRepository
import it.polimi.webeep.util.fakes.FakeDownloadRepository
import it.polimi.webeep.util.fakes.FakeSearchRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

private const val FILE_URL = "https://webeep.polimi.it/webservice/pluginfile.php/1/a.pdf"
private const val QUIZ_URL = "https://webeep.polimi.it/mod/quiz/view.php?id=7"

@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule(dispatcher)

    private val searchRepository = FakeSearchRepository()
    private val dashboardRepository = FakeDashboardRepository()
    private val downloadRepository = FakeDownloadRepository()
    private val handle = SavedStateHandle()
    private val viewModel by lazy {
        SearchViewModel(searchRepository, dashboardRepository, downloadRepository, handle, dispatcher)
    }

    /** The screen, as long as it is shown. */
    private lateinit var collection: Job

    private val file = FileResource("integrali.pdf", "/", FILE_URL, 1L, "application/pdf", 9L)

    private fun entry(id: String, title: String, target: SearchTarget, alias: String? = null) =
        SearchEntry(id = id, courseId = 1, title = title, alias = alias, place = "Lezioni", target = target)

    private val entries = listOf(
        entry("file", "Integrali", SearchTarget.File(file), alias = "integrali.pdf"),
        entry("folder", "Integrali svolti", SearchTarget.Folder),
        entry("link", "Integrali online", SearchTarget.Link("https://www.example.org/integrali")),
        entry("quiz", "Quiz integrali", SearchTarget.Activity("quiz", QUIZ_URL))
    )

    private fun TestScope.show(loaded: Boolean = true) {
        dashboardRepository.cachedCoursesFlow.value =
            listOf(Course(1, "097683", "097683 - Analisi 1 (Rossi Mario) [2026-27]", null, null, null, false, null, 0L, 0L))
        if (loaded) searchRepository.entries.tryEmit(entries)
        collection = backgroundScope.launch { viewModel.uiState.collect {} }
        runCurrent()
    }

    private fun type(query: String) = viewModel.onAction(SearchAction.QueryChange(query))

    private fun content() = viewModel.uiState.value.content

    private fun found() = content() as SearchContent.Found

    private fun TestScope.search(query: String): SearchContent.Found {
        type(query)
        advanceUntilIdle()
        return found()
    }

    @Test
    fun `nothing is searched before two letters`() = runTest(dispatcher) {
        show()
        type("i")
        advanceUntilIdle()

        assertEquals(SearchContent.Idle, content())
        assertEquals("i", viewModel.query)
    }

    @Test
    fun `results are grouped and say where they are`() = runTest(dispatcher) {
        show()
        val found = search("integrali")

        assertEquals(listOf("file", "folder", "link"), found.materials.rows.map { it.id })
        assertEquals(listOf("quiz"), found.activities.rows.map { it.id })
        assertEquals("Analisi 1 · Lezioni", found.materials.rows[0].details.text)
        assertEquals(listOf(0..8), found.materials.rows[0].title.marks)
        assertEquals("example.org", found.materials.rows[2].browserHost)
        assertNull(found.materials.rows[0].browserHost)
    }

    @Test
    fun `a file found by its other name shows it`() = runTest(dispatcher) {
        show()

        assertEquals("integrali.pdf · Analisi 1 · Lezioni", search("pdf").materials.rows.single().details.text)
    }

    @Test
    fun `a course is found by its code, which is shown`() = runTest(dispatcher) {
        show()
        val row = search("0976").courses.rows.single()

        assertEquals("Analisi 1", row.title.text)
        assertEquals(listOf(0..3), row.details.marks)
    }

    @Test
    fun `it waits for the typing to stop, and the last query wins`() = runTest(dispatcher) {
        show()
        type("quiz")
        advanceTimeBy(100)
        type("svolti")
        advanceTimeBy(100)
        runCurrent()
        assertEquals(SearchContent.Idle, content())

        advanceTimeBy(100)
        runCurrent()
        assertEquals("svolti", found().query)
    }

    @Test
    fun `clearing the field empties the screen at once`() = runTest(dispatcher) {
        show()
        search("quiz")

        type("")
        runCurrent()

        assertEquals(SearchContent.Idle, content())
    }

    @Test
    fun `a query typed before the names are read waits for them`() = runTest(dispatcher) {
        handle["query"] = "quiz"
        show(loaded = false)
        assertEquals(SearchContent.Loading, content())
        assertEquals("quiz", viewModel.query)
        advanceUntilIdle()
        assertEquals(SearchContent.Loading, content())

        searchRepository.entries.tryEmit(entries)
        advanceUntilIdle()

        assertEquals("quiz", found().query)
    }

    @Test
    fun `coming back after a while finds the results still there`() = runTest(dispatcher) {
        show()
        search("integrali")
        collection.cancel()
        advanceTimeBy(60_000)
        // With many files, reading the names again takes longer than the wait after typing.
        searchRepository.entries.resetReplayCache()

        val seen = mutableListOf<SearchContent>()
        backgroundScope.launch { viewModel.uiState.collect { seen += it.content } }
        // Not advanceUntilIdle: it does not wait for the collection above, which is in the background.
        advanceTimeBy(1_000)

        assertEquals(listOf(SearchContent.Found::class), seen.map { it::class }.distinct())
    }

    @Test
    fun `what is typed outlives the process`() = runTest(dispatcher) {
        show()
        type("quiz")

        assertEquals("quiz", handle["query"])
    }

    @Test
    fun `no match is not the same as no query`() = runTest(dispatcher) {
        searchRepository.missingCourses.value = 3
        show()
        type("chimica")
        advanceUntilIdle()

        assertEquals(SearchContent.NoMatches, content())
        assertEquals(3, viewModel.uiState.value.missingCourses)
    }

    @Test
    fun `a file says when it is on the device`() = runTest(dispatcher) {
        show()
        search("integrali")
        val stored = DownloadableFile.of(FILE_URL, "integrali.pdf", 1L, 9L, 1)

        downloadRepository.snapshot.value =
            DownloadSnapshot(copies = mapOf(stored.key to DownloadedCopy(stored.key, stored.localName, 1L, 9L)))
        advanceUntilIdle()

        assertEquals(
            listOf(DownloadState.Completed, DownloadState.NotStarted, DownloadState.NotStarted),
            found().materials.rows.map { it.download }
        )
    }

    @Test
    fun `each kind of result opens in its own way`() = runTest(dispatcher) {
        show()
        val found = search("integrali")

        viewModel.effects.test {
            fun open(row: EntryRow) = viewModel.onAction(SearchAction.OpenEntry(row))
            open(found.materials.rows[0])
            assertEquals(SearchEffect.OpenViewer(FileViewer(FILE_URL, "integrali.pdf", "application/pdf", 1, 9L)), awaitItem())
            open(found.materials.rows[1])
            assertEquals(SearchEffect.OpenCourse(1), awaitItem())
            open(found.materials.rows[2])
            assertEquals(SearchEffect.OpenLink("https://www.example.org/integrali"), awaitItem())
            open(found.activities.rows[0])
            assertEquals(SearchEffect.OpenLink(QUIZ_URL), awaitItem())
        }
    }

    @Test
    fun `tapping a course opens it`() = runTest(dispatcher) {
        show()
        val row = search("analisi").courses.rows.single()

        viewModel.effects.test {
            viewModel.onAction(SearchAction.OpenCourse(row))
            assertEquals(SearchEffect.OpenCourse(1), awaitItem())
        }
    }
}
