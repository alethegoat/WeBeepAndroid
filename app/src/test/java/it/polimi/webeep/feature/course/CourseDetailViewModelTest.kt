package it.polimi.webeep.feature.course

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import io.mockk.MockKAnnotations
import io.mockk.coEvery
import io.mockk.every
import io.mockk.impl.annotations.MockK
import it.polimi.webeep.R
import it.polimi.webeep.core.common.CachedList
import it.polimi.webeep.core.common.ConnectivityObserver
import it.polimi.webeep.core.common.DataError
import it.polimi.webeep.core.common.RefreshState
import it.polimi.webeep.core.ui.components.GroupPosition
import it.polimi.webeep.core.ui.components.courseArtKey
import it.polimi.webeep.core.ui.util.RefreshProblem
import it.polimi.webeep.feature.course.domain.CourseRepository
import it.polimi.webeep.feature.course.domain.GetCourseContentsUseCase
import it.polimi.webeep.feature.course.domain.model.CourseSummary
import it.polimi.webeep.feature.course.domain.model.FileResource
import it.polimi.webeep.feature.course.domain.model.Module
import it.polimi.webeep.feature.course.domain.model.Section
import it.polimi.webeep.feature.course.presentation.BulkDownloadPrompt
import it.polimi.webeep.feature.course.presentation.CourseDetailAction
import it.polimi.webeep.feature.course.presentation.CourseDetailContent
import it.polimi.webeep.feature.course.presentation.CourseDetailEffect
import it.polimi.webeep.feature.course.presentation.CourseDetailUiState
import it.polimi.webeep.feature.course.presentation.CourseDetailViewModel
import it.polimi.webeep.feature.course.presentation.CourseHeaderUiModel
import it.polimi.webeep.feature.course.presentation.CourseListContent
import it.polimi.webeep.feature.course.presentation.CourseListItem
import it.polimi.webeep.feature.course.presentation.FileUiModel
import it.polimi.webeep.feature.course.presentation.ModuleKind
import it.polimi.webeep.feature.download.domain.model.DownloadSnapshot
import it.polimi.webeep.feature.download.domain.model.DownloadState
import it.polimi.webeep.feature.download.domain.model.DownloadableFile
import it.polimi.webeep.feature.download.domain.model.DownloadedCopy
import it.polimi.webeep.feature.news.domain.model.UnseenFile
import it.polimi.webeep.feature.sync.domain.model.ChangeType
import it.polimi.webeep.feature.sync.domain.model.FileChange
import it.polimi.webeep.navigation.FileViewer
import it.polimi.webeep.util.MainDispatcherRule
import it.polimi.webeep.util.fakes.FakeCourseNewsRepository
import it.polimi.webeep.util.fakes.FakeDownloadRepository
import java.io.File
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
// SavedStateHandle.toRoute builds a Bundle, which needs Robolectric.
@RunWith(RobolectricTestRunner::class)
class CourseDetailViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @MockK
    lateinit var getCourseContentsUseCase: GetCourseContentsUseCase

    @MockK
    lateinit var courseRepository: CourseRepository

    private val downloadRepository = FakeDownloadRepository()
    private val news = FakeCourseNewsRepository()
    private val online = MutableStateFlow(true)
    private val connectivity = object : ConnectivityObserver {
        override val isOnline: Flow<Boolean> = online
    }
    private val lastSync = MutableStateFlow<Long?>(null)
    private lateinit var viewModel: CourseDetailViewModel
    private lateinit var savedStateHandle: SavedStateHandle

    private val sampleSections = listOf(
        Section(
            id = 10,
            name = "General",
            summary = "Summary",
            sectionNumber = 0,
            modules = listOf(
                Module(
                    id = 101,
                    name = "Syllabus",
                    modName = "resource",
                    iconUrl = "icon.png",
                    description = "Course Details",
                    url = "https://webeep.polimi.it",
                    files = listOf(
                        FileResource(
                            filename = "syllabus.pdf",
                            filepath = "/",
                            fileUrl = "https://webeep.polimi.it/webservice/pluginfile.php/123/syllabus.pdf",
                            fileSize = 204800L, // 200 KB
                            mimeType = "application/pdf",
                            timeModified = 1000L
                        )
                    )
                )
            )
        )
    )

    @Before
    fun setup() {
        MockKAnnotations.init(this, relaxUnitFun = true)

        savedStateHandle = SavedStateHandle(mapOf("courseId" to 5))

        coEvery { courseRepository.getCourseSummary(5) } returns CourseSummary("Informatica 1", imageUrl = null)
        every { courseRepository.getLastSync(5) } returns lastSync
        coEvery { getCourseContentsUseCase(5) } returns flowOf(CachedList(sampleSections, RefreshState.Done))
    }

    private fun initViewModel() {
        viewModel = CourseDetailViewModel(
            getCourseContentsUseCase,
            downloadRepository,
            courseRepository,
            news,
            connectivity,
            { "it" },
            savedStateHandle,
            kotlinx.coroutines.test.UnconfinedTestDispatcher(),
            kotlinx.coroutines.test.UnconfinedTestDispatcher()
        )
    }

    @Test
    fun `loadContents emits Loading then Content with the course title`() = runTest {
        initViewModel()

        viewModel.uiState.test {
            val state = awaitState { it.content is CourseDetailContent.Content }
            assertEquals(5, state.courseId)
            assertEquals("Informatica 1", state.header?.title?.name)
            val list = (state.content as CourseDetailContent.Content).list
            assertEquals("General", (list.items.first() as CourseListItem.SectionHeader).name)
        }
    }

    @Test
    fun `the header has the name, the cover key and the photo of the course`() = runTest {
        val name = "052537 - INFORMATICA (ROSSI MARIO) [2026-27]"
        coEvery { courseRepository.getCourseSummary(5) } returns CourseSummary(name, imageUrl = "https://example.com/photo.jpg")
        initViewModel()

        viewModel.uiState.test {
            val header = awaitState { it.header != null }.header!!
            assertEquals("Informatica", header.title?.name)
            // The key the card of the dashboard draws its cover with.
            assertEquals(courseArtKey(name), header.artKey)
            assertEquals("https://example.com/photo.jpg", header.imageUrl)
        }
    }

    @Test
    fun `a course that is not cached still has a header`() = runTest {
        coEvery { courseRepository.getCourseSummary(5) } returns null
        initViewModel()

        viewModel.uiState.test {
            assertEquals(CourseHeaderUiModel(title = null, artKey = "5"), awaitState { it.header != null }.header)
        }
    }

    @Test
    fun `initial state is Loading`() = runTest {
        coEvery { getCourseContentsUseCase(5) } returns MutableSharedFlow()

        initViewModel()

        assertEquals(CourseDetailContent.Loading, viewModel.uiState.value.content)
    }

    @Test
    fun `a course without sections is Empty`() = runTest {
        coEvery { getCourseContentsUseCase(5) } returns flowOf(CachedList(emptyList(), RefreshState.Done))

        initViewModel()

        viewModel.uiState.test {
            assertEquals(CourseDetailContent.Empty, awaitState { it.content == CourseDetailContent.Empty }.content)
        }
    }

    @Test
    fun `loadContents emits Error on failure and Retry loads again`() = runTest {
        coEvery { getCourseContentsUseCase(5) } returns flowOf(CachedList(emptyList(), RefreshState.Failed(DataError.Network)))

        initViewModel()

        viewModel.uiState.test {
            val state = awaitState { it.content is CourseDetailContent.Error }
            assertEquals(R.string.error_data_network, (state.content as CourseDetailContent.Error).messageRes)

            coEvery { getCourseContentsUseCase(5) } returns flowOf(CachedList(sampleSections, RefreshState.Done))
            viewModel.onAction(CourseDetailAction.Retry)
            awaitState { it.content is CourseDetailContent.Content }
        }
    }

    @Test
    fun `toggleSection changes section expanded state`() = runTest {
        initViewModel()

        viewModel.uiState.test {
            val first = awaitState { it.content is CourseDetailContent.Content }
            assertTrue((first.header().isExpanded)) // First section is expanded by default

            viewModel.onAction(CourseDetailAction.ToggleSection(10))

            val second = awaitState { (it.content as? CourseDetailContent.Content)?.header()?.isExpanded == false }
            assertFalse(second.header().isExpanded)
        }
    }

    @Test
    fun `toggleFolder opens and closes a folder and survives in saved state`() = runTest {
        initViewModel()
        backgroundScope.launch { viewModel.uiState.collect {} }
        advanceUntilIdle()

        viewModel.onAction(CourseDetailAction.ToggleFolder("101:"))
        assertEquals(setOf("101:"), viewModel.uiState.value.expandedFolders)
        assertEquals(arrayListOf("101:"), savedStateHandle.get<ArrayList<String>>("expandedFolders"))

        viewModel.onAction(CourseDetailAction.ToggleFolder("101:"))
        assertTrue(viewModel.uiState.value.expandedFolders.isEmpty())
    }

    @Test
    fun `the list flattens the expanded first section into rows`() = runTest {
        initViewModel()

        viewModel.uiState.test {
            val list = (awaitState { it.content is CourseDetailContent.Content }.content as CourseDetailContent.Content).list
            val header = list.items.first() as CourseListItem.SectionHeader
            assertEquals("General", header.name)
            assertEquals("Summary", header.summary)
            val module = list.items[1] as CourseListItem.Module
            assertEquals(ModuleKind.SINGLE_FILE, module.kind)
            assertEquals(GroupPosition.BOTTOM, module.position)
        }
    }

    @Test
    fun `search query filters the rows and survives in saved state`() = runTest {
        initViewModel()

        viewModel.uiState.test {
            awaitState { it.content is CourseDetailContent.Content }

            viewModel.onAction(CourseDetailAction.SearchQueryChange("nothing matches this"))
            assertEquals("nothing matches this", viewModel.searchQuery)
            assertEquals("nothing matches this", savedStateHandle.get<String>("searchQuery"))
            val filtered = awaitState { (it.content as? CourseDetailContent.Content)?.list?.noMatches == true }
            assertEquals("nothing matches this", filtered.searchQuery)
            assertTrue((filtered.content as CourseDetailContent.Content).list.items.isEmpty())
        }
    }

    @Test
    fun `module description HTML is cleaned before reaching the UI`() = runTest {
        val sections = sampleSections.map { section ->
            section.copy(summary = "<p></p>", modules = section.modules.map { it.copy(description = "<b>Read</b> &amp; sign") })
        }
        coEvery { getCourseContentsUseCase(5) } returns flowOf(CachedList(sections, RefreshState.Done))

        initViewModel()

        viewModel.uiState.test {
            val state = awaitState { it.content is CourseDetailContent.Content }
            assertEquals(null, state.header().summary)
            val module = (state.content as CourseDetailContent.Content).list.items[1] as CourseListItem.Module
            assertEquals("Read & sign", module.module.description)
        }
    }

    @Test
    fun `file size formatting is correct`() = runTest {
        initViewModel()

        viewModel.uiState.test {
            awaitState { it.content is CourseDetailContent.Content }
            assertTrue(firstFile().meta, firstFile().meta.startsWith("PDF · 200.0 KB · "))
        }
    }

    @Test
    fun `the download actions reach the repository`() = runTest {
        initViewModel()
        backgroundScope.launch { viewModel.uiState.collect {} }
        advanceUntilIdle()
        val file = firstFile()

        viewModel.onAction(CourseDetailAction.DownloadFile(file))
        viewModel.onAction(CourseDetailAction.CancelDownload(file))
        advanceUntilIdle()

        assertEquals(listOf(file.download), downloadRepository.enqueued)
        assertEquals(listOf(file.download), downloadRepository.cancelled)
        assertEquals(5, file.download.courseId)
        assertEquals(1000L, file.download.timeModified)
    }

    @Test
    fun `a progress change updates the downloads without rebuilding the rows`() = runTest {
        initViewModel()
        backgroundScope.launch { viewModel.uiState.collect {} }
        advanceUntilIdle()
        val rows = viewModel.uiState.value.content
        val file = firstFile().download

        downloadRepository.snapshot.value = DownloadSnapshot(active = mapOf(file.key to DownloadState.Downloading(50)))
        advanceUntilIdle()

        assertEquals(DownloadState.Downloading(50), viewModel.uiState.value.downloads.stateOf(file))
        assertSame(rows, viewModel.uiState.value.content)

        downloadRepository.snapshot.value =
            DownloadSnapshot(copies = mapOf(file.key to DownloadedCopy(file.key, file.localName, 1L, 1000L)))
        advanceUntilIdle()
        assertEquals(DownloadState.Completed, viewModel.uiState.value.downloads.stateOf(file))
    }

    @Test
    fun `OpenFile emits the downloaded copy with its mime type`() = runTest {
        val local = File("syllabus.pdf")
        initViewModel()
        backgroundScope.launch { viewModel.uiState.collect {} }
        advanceUntilIdle()
        downloadRepository.files[firstFile().download.key] = local

        viewModel.effects.test {
            viewModel.onAction(CourseDetailAction.OpenFile(firstFile()))

            assertEquals(CourseDetailEffect.OpenFile(local, "application/pdf", "syllabus.pdf"), awaitItem())
        }
    }

    @Test
    fun `OpenFile emits nothing when the local copy is gone`() = runTest {
        initViewModel()
        backgroundScope.launch { viewModel.uiState.collect {} }
        advanceUntilIdle()

        viewModel.effects.test {
            viewModel.onAction(CourseDetailAction.OpenFile(firstFile()))

            expectNoEvents()
        }
    }

    @Test
    fun `PreviewFile on a pluginfile emits OpenViewer with a token-free route`() = runTest {
        initViewModel()
        backgroundScope.launch { viewModel.uiState.collect {} }
        advanceUntilIdle()
        val file = firstFile().copy(fileUrl = firstFile().fileUrl + "?token=secret")

        viewModel.effects.test {
            viewModel.onAction(CourseDetailAction.PreviewFile(file))

            val effect = awaitItem() as CourseDetailEffect.OpenViewer
            assertEquals(
                FileViewer(firstFile().fileUrl, "syllabus.pdf", "application/pdf", courseId = 5, timeModified = 1000L),
                effect.route
            )
        }
    }

    @Test
    fun `PreviewFile on an external web link emits OpenLink`() = runTest {
        initViewModel()
        backgroundScope.launch { viewModel.uiState.collect {} }
        advanceUntilIdle()
        val link = firstFile().copy(fileUrl = "https://example.com/slides?token=secret", mimeType = "text/html")

        viewModel.effects.test {
            viewModel.onAction(CourseDetailAction.PreviewFile(link))

            assertEquals(CourseDetailEffect.OpenLink("https://example.com/slides"), awaitItem())
        }
    }

    @Test
    fun `a cache refresh keeps the download state`() = runTest {
        val cache = MutableStateFlow(sampleSections)
        coEvery { getCourseContentsUseCase(5) } returns cache.map { CachedList(it, RefreshState.Done) }
        initViewModel()
        backgroundScope.launch { viewModel.uiState.collect {} }
        advanceUntilIdle()
        val key = firstFile().download.key
        downloadRepository.snapshot.value = DownloadSnapshot(active = mapOf(key to DownloadState.Queued))

        // Background sync rewrites the cache with a fresh copy of the same tree.
        cache.value = sampleSections.map { it.copy(name = "General (synced)") }
        advanceUntilIdle()

        assertEquals("General (synced)", viewModel.uiState.value.header().name)
        assertEquals(DownloadState.Queued, viewModel.uiState.value.downloads.stateOf(firstFile().download))
    }

    /** One flow per load, so that a test can answer it when it wants. */
    private val loads = mutableListOf<MutableStateFlow<CachedList<Section>>>()

    private fun TestScope.initWithControlledLoads() {
        every { getCourseContentsUseCase(5) } answers {
            MutableStateFlow(CachedList<Section>(emptyList(), RefreshState.Running)).also(loads::add)
        }
        initViewModel()
        backgroundScope.launch { viewModel.uiState.collect {} }
        advanceUntilIdle()
    }

    private fun TestScope.answer(sections: List<Section>, refresh: RefreshState) {
        loads.last().value = CachedList(sections, refresh)
        advanceUntilIdle()
    }

    private fun content() = viewModel.uiState.value.content

    private fun errorMessage() = (content() as CourseDetailContent.Error).messageRes

    private val failures = listOf(
        DataError.Network to R.string.error_data_network,
        DataError.Server("x") to R.string.error_data_server,
        DataError.Unauthorized to R.string.error_session_expired
    )

    @Test
    fun `cached sections are shown whatever the refresh says`() = runTest {
        initWithControlledLoads()
        val outcomes = listOf(RefreshState.Running, RefreshState.Done, RefreshState.Offline) +
            failures.map { RefreshState.Failed(it.first) }

        outcomes.forEach { outcome ->
            answer(sampleSections, outcome)

            assertTrue(outcome.toString(), content() is CourseDetailContent.Content)
            assertEquals(outcome, viewModel.uiState.value.refresh)
        }
    }

    @Test
    fun `without sections the refresh decides between loading, empty and error`() = runTest {
        initWithControlledLoads()
        assertEquals(CourseDetailContent.Loading, content())

        failures.forEach { (error, message) ->
            answer(emptyList(), RefreshState.Failed(error))
            assertEquals(message, errorMessage())
        }
        answer(emptyList(), RefreshState.Offline)
        assertEquals(R.string.error_data_network, errorMessage())
        answer(emptyList(), RefreshState.Done)
        assertEquals(CourseDetailContent.Empty, content())
    }

    @Test
    fun `a failed refresh of cached sections is said, except for an expired session`() = runTest {
        initWithControlledLoads()

        answer(sampleSections, RefreshState.Failed(DataError.Server("x")))
        assertEquals(RefreshProblem.Failed(R.string.error_data_server), viewModel.uiState.value.refreshProblem)

        answer(sampleSections, RefreshState.Failed(DataError.Unauthorized))
        assertNull(viewModel.uiState.value.refreshProblem)
    }

    @Test
    fun `pulling keeps the sections on screen and the indicator ends on every outcome`() = runTest {
        initWithControlledLoads()
        answer(sampleSections, RefreshState.Done)
        assertFalse(viewModel.uiState.value.isRefreshing)

        val outcomes = listOf(RefreshState.Done, RefreshState.Offline) + failures.map { RefreshState.Failed(it.first) }
        outcomes.forEach { outcome ->
            viewModel.onAction(CourseDetailAction.Refresh)
            advanceUntilIdle()
            assertTrue(viewModel.uiState.value.isRefreshing)
            assertTrue(content() is CourseDetailContent.Content)

            answer(sampleSections, outcome)
            assertFalse(outcome.toString(), viewModel.uiState.value.isRefreshing)
        }
    }

    @Test
    fun `an empty course stays on screen while it is refreshed`() = runTest {
        initWithControlledLoads()
        answer(emptyList(), RefreshState.Done)

        viewModel.onAction(CourseDetailAction.Refresh)
        advanceUntilIdle()

        assertEquals(CourseDetailContent.Empty, content())
        assertTrue(viewModel.uiState.value.isRefreshing)
    }

    @Test
    fun `a refresh during a refresh drops the one in flight`() = runTest {
        initWithControlledLoads()

        viewModel.onAction(CourseDetailAction.Refresh)
        advanceUntilIdle()

        assertEquals(2, loads.size)
        assertEquals(0, loads.first().subscriptionCount.value)
        loads.first().value = CachedList(sampleSections, RefreshState.Done)
        advanceUntilIdle()
        assertEquals(CourseDetailContent.Loading, content())
        assertTrue(viewModel.uiState.value.isRefreshing)
    }

    private fun TestScope.reconnect() {
        online.value = false
        advanceUntilIdle()
        online.value = true
        advanceUntilIdle()
    }

    @Test
    fun `back online what lacked the network is refreshed once`() = runTest {
        listOf(RefreshState.Offline, RefreshState.Failed(DataError.Network)).forEach { outcome ->
            loads.clear()
            initWithControlledLoads()
            answer(sampleSections, outcome)

            reconnect()

            assertEquals(outcome.toString(), 2, loads.size)
            assertTrue(content() is CourseDetailContent.Content)
            assertFalse(viewModel.uiState.value.isRefreshing)
            answer(sampleSections, RefreshState.Done)
            reconnect()
            assertEquals(2, loads.size)
        }
    }

    @Test
    fun `back online nothing happens after other outcomes`() = runTest {
        val outcomes = listOf(
            RefreshState.Running,
            RefreshState.Done,
            RefreshState.Failed(DataError.Server("x")),
            RefreshState.Failed(DataError.Unauthorized)
        )
        outcomes.forEach { outcome ->
            loads.clear()
            initWithControlledLoads()
            answer(sampleSections, outcome)

            reconnect()

            assertEquals(outcome.toString(), 1, loads.size)
        }
    }

    @Test
    fun `going offline is said without loading again`() = runTest {
        initWithControlledLoads()
        answer(sampleSections, RefreshState.Done)

        online.value = false
        advanceUntilIdle()

        assertEquals(RefreshProblem.Offline, viewModel.uiState.value.refreshProblem)
        assertEquals(1, loads.size)
    }

    @Test
    fun `the time of the last update follows the repository`() = runTest {
        initViewModel()
        backgroundScope.launch { viewModel.uiState.collect {} }
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.lastUpdatedAt)

        lastSync.value = 42L
        advanceUntilIdle()

        assertEquals(42L, viewModel.uiState.value.lastUpdatedAt)
    }

    private suspend fun app.cash.turbine.ReceiveTurbine<CourseDetailUiState>.awaitState(
        predicate: (CourseDetailUiState) -> Boolean
    ): CourseDetailUiState {
        var state = awaitItem()
        while (!predicate(state)) state = awaitItem()
        return state
    }

    private fun CourseDetailUiState.list(): CourseListContent = (content as CourseDetailContent.Content).list

    private fun CourseDetailUiState.header() = list().items.first() as CourseListItem.SectionHeader

    private fun CourseDetailContent.header() = (this as CourseDetailContent.Content).list.items.first() as CourseListItem.SectionHeader

    private fun CourseDetailUiState.firstFileOrNull(): FileUiModel? = (content as? CourseDetailContent.Content)
        ?.list?.items?.filterIsInstance<CourseListItem.Module>()?.firstOrNull()?.module?.files?.firstOrNull()

    private fun firstFile(): FileUiModel = viewModel.uiState.value.firstFileOrNull()!!

    private fun pluginFile(name: String) = DownloadableFile.of(
        "https://webeep.polimi.it/webservice/pluginfile.php/9/$name",
        name,
        sizeBytes = 100L
    )

    @Test
    fun `asking to download many shows what it takes`() = runTest {
        downloadRepository.free = 500L
        initViewModel()
        val files = listOf(pluginFile("a"), pluginFile("b"))

        viewModel.uiState.test {
            awaitState { it.content is CourseDetailContent.Content }
            viewModel.onAction(CourseDetailAction.RequestBulkDownload(files))

            val prompt = awaitState { it.bulkDownload != null }.bulkDownload!!
            assertEquals(BulkDownloadPrompt(files, 200L, false, 500L), prompt)
            assertFalse(prompt.notEnoughSpace)
            assertTrue(downloadRepository.enqueued.isEmpty())
        }
    }

    @Test
    fun `without room nothing can be confirmed`() = runTest {
        downloadRepository.free = 150L
        initViewModel()

        viewModel.uiState.test {
            awaitState { it.content is CourseDetailContent.Content }
            viewModel.onAction(CourseDetailAction.RequestBulkDownload(listOf(pluginFile("a"), pluginFile("b"))))
            assertTrue(awaitState { it.bulkDownload != null }.bulkDownload!!.notEnoughSpace)

            viewModel.onAction(CourseDetailAction.ConfirmBulkDownload)
            assertTrue(downloadRepository.enqueued.isEmpty())

            viewModel.onAction(CourseDetailAction.DismissBulkDownload)
            awaitState { it.bulkDownload == null }
        }
    }

    @Test
    fun `confirming enqueues the files still pending`() = runTest {
        initViewModel()
        val a = pluginFile("a")
        val b = pluginFile("b")
        val c = pluginFile("c")

        viewModel.uiState.test {
            awaitState { it.content is CourseDetailContent.Content }
            viewModel.onAction(CourseDetailAction.RequestBulkDownload(listOf(a, b, c)))
            awaitState { it.bulkDownload != null }
            downloadRepository.snapshot.value = DownloadSnapshot(active = mapOf(c.key to DownloadState.Queued))
            awaitState { it.downloads.active.isNotEmpty() }

            viewModel.onAction(CourseDetailAction.ConfirmBulkDownload)

            awaitState { it.bulkDownload == null }
            assertEquals(listOf(a, b), downloadRepository.enqueued)
        }
    }

    @Test
    fun `cancelling many stops them without asking`() = runTest {
        initViewModel()
        val files = listOf(pluginFile("a"), pluginFile("b"))

        viewModel.onAction(CourseDetailAction.CancelBulkDownload(files))

        assertEquals(files, downloadRepository.cancelled)
    }

    private val unseenSyllabus = UnseenFile(7L, FileChange(101, "/", "syllabus.pdf", ChangeType.UPDATED))

    private fun TestScope.shownChange(): ChangeType? {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        val items = (viewModel.uiState.value.content as CourseDetailContent.Content).list.items
        return items.filterIsInstance<CourseListItem.Module>().single().module.files.single().change
    }

    @Test
    fun `a file that is news says so for the whole visit, seen or not`() = runTest {
        news.unseen.value = listOf(unseenSyllabus)
        initViewModel()

        viewModel.onAction(CourseDetailAction.VisibilityChange(isVisible = true))

        assertEquals(listOf(7L), news.seenIds)
        assertEquals(ChangeType.UPDATED, shownChange())
    }

    @Test
    fun `news that arrive while the course is not on screen are not seen`() = runTest {
        initViewModel()
        viewModel.onAction(CourseDetailAction.VisibilityChange(isVisible = true))
        viewModel.onAction(CourseDetailAction.VisibilityChange(isVisible = false))

        news.unseen.value = listOf(unseenSyllabus)
        assertTrue(news.seenIds.isEmpty())

        viewModel.onAction(CourseDetailAction.VisibilityChange(isVisible = true))
        assertEquals(listOf(7L), news.seenIds)
    }

    @Test
    fun `news of a course that could not be loaded are not seen`() = runTest {
        coEvery { getCourseContentsUseCase(5) } returns flowOf(CachedList(emptyList(), RefreshState.Offline))
        news.unseen.value = listOf(unseenSyllabus)
        initViewModel()

        viewModel.onAction(CourseDetailAction.VisibilityChange(isVisible = true))

        assertTrue(news.seenIds.isEmpty())
    }
}
