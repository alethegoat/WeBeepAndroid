package it.polimi.webeep.feature.course.presentation

import android.content.Context
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasProgressBarRangeInfo
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import it.polimi.webeep.R
import it.polimi.webeep.core.common.DataError
import it.polimi.webeep.core.common.RefreshState
import it.polimi.webeep.core.ui.util.lastUpdateText
import it.polimi.webeep.feature.download.domain.model.DownloadSnapshot
import it.polimi.webeep.feature.download.domain.model.DownloadState
import it.polimi.webeep.feature.download.domain.model.DownloadableFile
import it.polimi.webeep.feature.download.domain.model.DownloadedCopy
import it.polimi.webeep.navigation.FilePreviewTarget
import it.polimi.webeep.util.plural
import it.polimi.webeep.util.setAppContent
import it.polimi.webeep.util.string
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** A tall window, so the lazy list composes every row of the sample course. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w400dp-h1600dp")
class CourseDetailScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val actions = mutableListOf<CourseDetailAction>()
    private var backClicks = 0

    private val allFolders = setOf(
        folderRootKey(moduleId = 11),
        folderKey(moduleId = 11, fullPath = "/Week 1"),
        folderKey(moduleId = 11, fullPath = "/Week 2")
    )

    private fun show(state: CourseDetailUiState) {
        composeRule.setAppContent {
            CourseDetailScreen(state = state, onAction = { actions += it }, onBackClick = { backClicks++ })
        }
    }

    private fun showContent(folders: Set<String> = emptySet(), query: String = "") = show(
        previewCourseState(CourseDetailContent.Content(previewList(folders = folders, query = query)), query = query, folders = folders)
    )

    @Test
    fun `sections render with their summaries and materials`() {
        showContent()

        composeRule.onNodeWithText("General").assertIsDisplayed()
        composeRule.onNodeWithText("Welcome to the course").assertIsDisplayed()
        composeRule.onNodeWithText("Syllabus").assertIsDisplayed()
        composeRule.onNodeWithText("Lecture notes").assertIsDisplayed()
        composeRule.onNodeWithText("Exercises").assertIsDisplayed()
        composeRule.onNodeWithText(string(R.string.no_materials_section)).assertIsDisplayed()
    }

    @Test
    fun `clicking a section header toggles that section`() {
        showContent()

        composeRule.onNodeWithText("General").performClick()

        assertEquals(listOf<CourseDetailAction>(CourseDetailAction.ToggleSection(1)), actions)
    }

    @Test
    fun `clicking a folder module toggles its root`() {
        showContent()

        composeRule.onNodeWithText("Lecture notes").performClick()

        assertEquals(listOf<CourseDetailAction>(CourseDetailAction.ToggleFolder(folderRootKey(moduleId = 11))), actions)
    }

    @Test
    fun `clicking a sub-folder toggles it`() {
        showContent(folders = allFolders)

        composeRule.onNodeWithText("Week 1").performClick()

        assertEquals(
            listOf<CourseDetailAction>(CourseDetailAction.ToggleFolder(folderKey(moduleId = 11, fullPath = "/Week 1"))),
            actions
        )
    }

    @Test
    fun `expanded folders show their files`() {
        showContent(folders = allFolders)

        composeRule.onNodeWithText("week1.pdf").assertIsDisplayed()
        composeRule.onNodeWithText("week2.pptx").assertIsDisplayed()
    }

    @Test
    fun `clicking a file row previews it`() {
        showContent(folders = allFolders)

        composeRule.onNodeWithText("week1.pdf").performClick()

        val action = actions.single() as CourseDetailAction.PreviewFile
        assertEquals("week1.pdf", action.file.filename)
    }

    @Test
    fun `clicking a single-file module previews its file`() {
        showContent()

        composeRule.onNodeWithText("Syllabus").performClick()

        val action = actions.single() as CourseDetailAction.PreviewFile
        assertEquals("syllabus.pdf", action.file.filename)
    }

    @Test
    fun `a file not downloaded yet offers to download it`() {
        showContent(folders = allFolders)

        composeRule.onNodeWithContentDescription(string(R.string.cd_download_resource)).performClick()

        val action = actions.single() as CourseDetailAction.DownloadFile
        assertEquals("week1.pdf", action.file.filename)
    }

    @Test
    fun `a downloaded file offers to open it`() {
        showContent()

        composeRule.onNodeWithContentDescription(string(R.string.cd_open_file)).performClick()

        val action = actions.single() as CourseDetailAction.OpenFile
        assertEquals("syllabus.pdf", action.file.filename)
    }

    @Test
    fun `a file being downloaded shows its progress and can be cancelled`() {
        showContent(folders = allFolders)

        composeRule.onNodeWithText("200.0 KB · ${string(R.string.download_status_percent, 45)}").assertIsDisplayed()
        composeRule.onNodeWithContentDescription(string(R.string.cd_downloading))
            .assert(hasProgressBarRangeInfo(ProgressBarRangeInfo(0.45f, 0f..1f)))
            .performClick()

        val action = actions.single() as CourseDetailAction.CancelDownload
        assertEquals("week2.pptx", action.file.filename)
    }

    @Test
    fun `a queued download says so`() {
        show(syllabusState { DownloadSnapshot(active = mapOf(it to DownloadState.Queued)) })

        composeRule.onNodeWithText("200.0 KB · ${string(R.string.download_status_queued)}").assertIsDisplayed()
        composeRule.onNodeWithContentDescription(string(R.string.cd_downloading))
            .assert(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate))
    }

    @Test
    fun `a failed download says so and can be retried`() {
        show(syllabusState { DownloadSnapshot(active = mapOf(it to DownloadState.Failed())) })

        composeRule.onNodeWithText("200.0 KB · ${string(R.string.download_status_failed)}").assertIsDisplayed()
        composeRule.onNodeWithContentDescription(string(R.string.cd_error_retry)).performClick()

        assertEquals("syllabus.pdf", (actions.single() as CourseDetailAction.DownloadFile).file.filename)
    }

    @Test
    fun `a new version can be downloaded`() {
        show(syllabusState { DownloadSnapshot(copies = mapOf(it to DownloadedCopy(it, "older.pdf", 1L, null))) })

        composeRule.onNodeWithText("200.0 KB · ${string(R.string.download_status_update)}").assertIsDisplayed()
        composeRule.onNodeWithContentDescription(string(R.string.cd_update_file)).performClick()

        assertEquals("syllabus.pdf", (actions.single() as CourseDetailAction.DownloadFile).file.filename)
    }

    /** The sample course with the downloads replaced by what [snapshot] says about the syllabus. */
    private fun syllabusState(snapshot: (key: String) -> DownloadSnapshot): CourseDetailUiState {
        val items = previewList()
        val syllabus = items.items.filterIsInstance<CourseListItem.Module>().first().module.files.single()
        return previewCourseState(CourseDetailContent.Content(items)).copy(downloads = snapshot(syllabus.download.key))
    }

    @Test
    fun `typing in the search field sends the query`() {
        showContent()

        composeRule.onNode(hasSetTextAction()).performTextInput("notes")

        assertEquals(listOf<CourseDetailAction>(CourseDetailAction.SearchQueryChange("notes")), actions)
    }

    @Test
    fun `a search without results says so and can be reset`() {
        showContent(query = "thermodynamics")

        composeRule.onNodeWithText(string(R.string.no_materials_found)).assertIsDisplayed()
        composeRule.onNodeWithText(string(R.string.reset_filters)).performClick()

        assertEquals(listOf<CourseDetailAction>(CourseDetailAction.SearchQueryChange("")), actions)
    }

    @Test
    fun `error shows its message and retry works`() {
        show(previewCourseState(CourseDetailContent.Error(R.string.error_data_network)))

        composeRule.onNodeWithText(string(R.string.sync_error_title)).assertIsDisplayed()
        composeRule.onNodeWithText(string(R.string.error_data_network)).assertIsDisplayed()
        composeRule.onNodeWithText(string(R.string.retry)).performClick()

        assertEquals(listOf<CourseDetailAction>(CourseDetailAction.Retry), actions)
    }

    @Test
    fun `a course without sections offers a refresh`() {
        show(previewCourseState(CourseDetailContent.Empty))

        composeRule.onNodeWithText(string(R.string.course_empty_title)).assertIsDisplayed()
        composeRule.onNodeWithText(string(R.string.refresh)).performClick()

        assertEquals(listOf<CourseDetailAction>(CourseDetailAction.Refresh), actions)
    }

    private fun updatedText(updatedAt: Long, offline: Boolean = false) = ApplicationProvider.getApplicationContext<Context>()
        .lastUpdateText(updatedAt, System.currentTimeMillis(), ZoneId.systemDefault(), offline)

    private fun contentState() = previewCourseState(CourseDetailContent.Content(previewList()))

    @Test
    fun `the header says when the course was last updated`() {
        val updatedAt = System.currentTimeMillis()

        show(contentState().copy(lastUpdatedAt = updatedAt))

        composeRule.onNodeWithText(updatedText(updatedAt)).assertIsDisplayed()
    }

    @Test
    fun `a course cached without a time has no label and offline still says so`() {
        show(contentState().copy(isOnline = false))

        composeRule.onNodeWithText(string(R.string.offline_cache_message)).assertIsDisplayed()
    }

    @Test
    fun `offline the notice gives the time and the label is not repeated`() {
        val updatedAt = System.currentTimeMillis()

        show(contentState().copy(isOnline = false, lastUpdatedAt = updatedAt))

        composeRule.onNodeWithText(updatedText(updatedAt, offline = true)).assertIsDisplayed()
        composeRule.onNodeWithText(updatedText(updatedAt)).assertDoesNotExist()
    }

    @Test
    fun `a failed refresh says why above the contents and offers to retry`() {
        show(contentState().copy(refresh = RefreshState.Failed(DataError.Network)))

        composeRule.onNodeWithText(string(R.string.refresh_failed, string(R.string.error_data_network))).assertIsDisplayed()
        composeRule.onNodeWithText("Syllabus").assertExists()
        composeRule.onNodeWithText(string(R.string.retry)).performClick()
        assertEquals(listOf<CourseDetailAction>(CourseDetailAction.Refresh), actions)
    }

    @Test
    fun `pulling the contents down asks for a refresh`() {
        show(contentState())

        pullDown()

        assertEquals(listOf<CourseDetailAction>(CourseDetailAction.Refresh), actions)
    }

    @Test
    fun `an empty course can be pulled too`() {
        show(previewCourseState(CourseDetailContent.Empty))

        pullDown()

        assertEquals(listOf<CourseDetailAction>(CourseDetailAction.Refresh), actions)
    }

    private fun pullDown() {
        composeRule.onRoot().performTouchInput { swipeDown(startY = height / 4f, endY = bottom) }
        composeRule.waitForIdle()
    }

    @Test
    fun `back button calls onBackClick`() {
        showContent()

        composeRule.onNodeWithContentDescription(string(R.string.cd_back)).performClick()

        assertEquals(1, backClicks)
    }

    /** The sample course with its folder open and one more file in it, so that two are pending next to the syllabus. */
    private fun bulkState(snapshot: (files: List<DownloadableFile>) -> DownloadSnapshot = { DownloadSnapshot() }): CourseDetailUiState {
        val items = previewList(folders = allFolders)
        val files = items.items.filterIsInstance<CourseListItem.Module>().first { it.kind == ModuleKind.FOLDER }.downloads
        return previewCourseState(CourseDetailContent.Content(items), folders = allFolders).copy(downloads = snapshot(files))
    }

    @Test
    fun `download all on a section asks for its pending files without toggling it`() {
        show(bulkState())

        composeRule.onNodeWithContentDescription(string(R.string.cd_download_all, "General")).performClick()

        val action = actions.single() as CourseDetailAction.RequestBulkDownload
        assertEquals(listOf("syllabus.pdf", "week1.pdf", "week2.pptx"), action.files.map { it.name })
    }

    @Test
    fun `download all on a folder does not toggle it`() {
        show(bulkState())

        composeRule.onNodeWithContentDescription(string(R.string.cd_download_all, "Lecture notes")).performClick()

        val action = actions.single() as CourseDetailAction.RequestBulkDownload
        assertEquals(listOf("week1.pdf", "week2.pptx"), action.files.map { it.name })
    }

    @Test
    fun `running downloads of a folder can all be stopped`() {
        show(bulkState { files -> DownloadSnapshot(active = files.associate { it.key to DownloadState.Queued }) })

        composeRule.onNodeWithContentDescription(string(R.string.cd_cancel_all_downloads, "Lecture notes")).performClick()

        assertEquals(2, (actions.single() as CourseDetailAction.CancelBulkDownload).files.size)
    }

    @Test
    fun `without two files to act on there is no button`() {
        showContent()

        composeRule.onNodeWithContentDescription(string(R.string.cd_download_all, "General")).assertDoesNotExist()
        composeRule.onNodeWithContentDescription(string(R.string.cd_download_all, "Lecture notes")).assertDoesNotExist()
    }

    private fun prompt(free: Long, unknown: Boolean = false, known: Long = 2_048L) = BulkDownloadPrompt(
        files = listOf("a", "b").map { DownloadableFile.of("https://webeep.polimi.it/webservice/pluginfile.php/1/$it", it) },
        knownBytes = known,
        hasUnknownSizes = unknown,
        freeBytes = free
    )

    private fun showPrompt(prompt: BulkDownloadPrompt) = show(previewCourseState(CourseDetailContent.Empty).copy(bulkDownload = prompt))

    @Test
    fun `the download of many files is confirmed first`() {
        showPrompt(prompt(free = 10_000L))

        composeRule.onNodeWithText(string(R.string.bulk_download_message_about, "2.0 KB")).assertIsDisplayed()
        composeRule.onNodeWithText(string(R.string.file_viewer_download)).performClick()
        composeRule.onNodeWithText(string(R.string.cancel)).performClick()

        assertEquals(listOf(CourseDetailAction.ConfirmBulkDownload, CourseDetailAction.DismissBulkDownload), actions)
    }

    @Test
    fun `unknown sizes are said so`() {
        showPrompt(prompt(free = 10_000L, unknown = true))

        composeRule.onNodeWithText(string(R.string.bulk_download_message_at_least, "2.0 KB")).assertIsDisplayed()
    }

    @Test
    fun `with every size unknown no number is given`() {
        showPrompt(prompt(free = 10_000L, unknown = true, known = 0L))

        composeRule.onNodeWithText(string(R.string.bulk_download_message_unknown)).assertIsDisplayed()
    }

    @Test
    fun `without room the dialog only closes`() {
        showPrompt(prompt(free = 1_024L))

        composeRule.onNodeWithText(string(R.string.bulk_download_no_space_about, "2.0 KB", "1.0 KB")).assertIsDisplayed()
        composeRule.onNodeWithText(string(R.string.file_viewer_download)).assertDoesNotExist()
        composeRule.onNodeWithText(string(R.string.close)).performClick()

        assertEquals(listOf<CourseDetailAction>(CourseDetailAction.DismissBulkDownload), actions)
    }

    @Test
    fun `a download that did not fit says so`() {
        show(syllabusState { DownloadSnapshot(active = mapOf(it to DownloadState.Failed(outOfSpace = true))) })

        composeRule.onNodeWithText("200.0 KB · ${string(R.string.download_status_no_space)}").assertIsDisplayed()
    }

    private fun showActivities(vararg activities: Pair<String, String>) {
        val modules = activities.mapIndexed { index, (type, name) ->
            ModuleUiModel(
                id = 700 + index,
                name = name,
                type = type,
                iconUrl = null,
                description = null,
                url = "https://webeep.polimi.it/mod/$type/view.php?id=${700 + index}",
                files = emptyList()
            )
        }
        val section = SectionUiModel(id = 9, name = "Work", summary = null, modules = modules, isExpanded = true)
        val list = buildCourseListItems(listOf(section), expandedFolders = emptySet(), query = "")
        show(previewCourseState(CourseDetailContent.Content(list)))
    }

    @Test
    fun `an activity says its type under its name and a section of activities speaks of no files`() {
        showActivities("assign" to "First delivery", "choice" to "Pick a date", "a_type_of_tomorrow" to "Something new")

        composeRule.onNodeWithText(string(R.string.activity_assign)).assertIsDisplayed()
        composeRule.onNodeWithText(string(R.string.activity_choice)).assertIsDisplayed()
        composeRule.onNodeWithText(string(R.string.activity_other)).assertIsDisplayed()
        composeRule.onNodeWithText(string(R.string.no_materials_section)).assertDoesNotExist()
        composeRule.onNodeWithText(plural(R.plurals.storage_file_count, 0)).assertDoesNotExist()
    }

    @Test
    fun `tapping an activity asks for its page, and says it opens in WeBeep`() {
        showActivities("forum" to "Questions")
        val row = composeRule.onNode(hasText("Questions") and hasClickAction())

        assertEquals(string(R.string.click_open_in_webeep), row.fetchSemanticsNode().config[SemanticsActions.OnClick].label)
        row.performClick()

        val file = (actions.single() as CourseDetailAction.PreviewFile).file
        assertEquals("https://webeep.polimi.it/mod/forum/view.php?id=700", file.fileUrl)
        assertTrue(previewTargetFor(file, courseId = 1) is FilePreviewTarget.ExternalLink)
    }
}
