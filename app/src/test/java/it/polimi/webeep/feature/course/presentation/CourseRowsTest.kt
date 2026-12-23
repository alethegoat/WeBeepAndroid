package it.polimi.webeep.feature.course.presentation

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import it.polimi.webeep.R
import it.polimi.webeep.core.ui.components.RowLabels
import it.polimi.webeep.core.ui.util.LocalReduceMotion
import it.polimi.webeep.feature.course.domain.model.FileResource
import it.polimi.webeep.feature.course.domain.model.Module
import it.polimi.webeep.feature.course.domain.model.Section
import it.polimi.webeep.feature.course.presentation.components.OPENS_BROWSER_TAG
import it.polimi.webeep.feature.course.presentation.components.fileMeta
import it.polimi.webeep.feature.download.domain.model.DownloadSnapshot
import it.polimi.webeep.feature.download.domain.model.DownloadState
import it.polimi.webeep.feature.download.domain.model.DownloadedCopy
import it.polimi.webeep.feature.sync.domain.model.ChangeType
import it.polimi.webeep.util.assertTextNotCut
import it.polimi.webeep.util.plural
import it.polimi.webeep.util.setAppContent
import it.polimi.webeep.util.setAppContentAtFontScale
import it.polimi.webeep.util.string
import java.time.ZoneOffset
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val FILE_URL = "https://webeep.polimi.it/webservice/pluginfile.php/1/slides.pdf"

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w400dp-h1600dp")
class CourseRowsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun file(name: String, path: String = "/", url: String = FILE_URL) = FileResource(
        filename = name,
        filepath = path,
        fileUrl = url,
        fileSize = 2_048L,
        mimeType = null,
        timeModified = null
    )

    private fun module(id: Int, name: String, type: String, url: String? = null, files: List<FileResource> = emptyList()) =
        Module(id = id, name = name, modName = type, iconUrl = null, description = null, url = url, files = files)

    private val sections = listOf(
        Section(
            id = 1,
            name = "Week one",
            summary = "What we start with",
            sectionNumber = 1,
            modules = listOf(
                module(10, "Slides", "resource", files = listOf(file("slides.pdf"))),
                module(11, "Material", "folder", files = listOf(file("a.pdf", "/Extra/", "$FILE_URL?a"))),
                module(12, "Course site", "url", url = "https://www.example.com/course"),
                module(13, "Handout", "url", url = "https://webeep.polimi.it/webservice/pluginfile.php/1/handout.pdf")
            )
        ),
        Section(id = 2, name = "Links only", summary = null, sectionNumber = 2, modules = listOf(module(20, "Forum", "lti")))
    )

    private val actions = mutableListOf<CourseDetailAction>()

    private fun state(
        sectionsOpen: Boolean = true,
        folders: Set<String> = emptySet(),
        changes: Map<CourseFileId, ChangeType> = emptyMap()
    ): CourseDetailUiState {
        val context = FileTextContext(now = 0L, zone = ZoneOffset.UTC, locale = Locale.US)
        val models = sections.map { it.toUiModel(isExpanded = sectionsOpen, courseId = 1, context = context) }
        val content = CourseDetailContent.Content(buildCourseListItems(models.withChanges(changes), folders, query = ""))
        return previewCourseState(content, folders = folders).copy(downloads = DownloadSnapshot())
    }

    private fun show(state: CourseDetailUiState) = composeRule.setAppContent {
        CourseDetailScreen(state = state, onAction = { actions += it }, onBackClick = {})
    }

    private fun config(text: String) = composeRule.onNodeWithText(text).fetchSemanticsNode().config

    private fun clickLabel(text: String) = config(text)[SemanticsActions.OnClick].label

    private fun assertExpandable(text: String, expanded: Boolean) {
        val state = if (expanded) R.string.state_expanded else R.string.state_collapsed
        val label = if (expanded) R.string.click_collapse else R.string.click_expand
        assertEquals(string(state), config(text)[SemanticsProperties.StateDescription])
        assertEquals(string(label), clickLabel(text))
    }

    @Test
    fun `sections and folders say that they are closed and what a tap does`() {
        var state by mutableStateOf(state(sectionsOpen = false))
        composeRule.setAppContent { CourseDetailScreen(state = state, onAction = {}, onBackClick = {}) }

        assertExpandable("Week one", expanded = false)

        state = state()
        composeRule.waitForIdle()
        assertExpandable("Week one", expanded = true)
        assertExpandable("Material", expanded = false)

        state = state(folders = setOf(folderRootKey(11)))
        composeRule.waitForIdle()
        assertExpandable("Material", expanded = true)
        assertExpandable("Extra", expanded = false)

        state = state(folders = setOf(folderRootKey(11), folderKey(11, "/Extra")))
        composeRule.waitForIdle()
        assertExpandable("Extra", expanded = true)
    }

    @Test
    fun `the chevrons are decorative`() {
        show(state(folders = setOf(folderRootKey(11))))

        composeRule.onAllNodes(hasContentDescription("Expand", substring = true, ignoreCase = true), useUnmergedTree = true)
            .assertCountEquals(0)
    }

    @Test
    fun `a section says how many files it has, and nothing without files`() {
        show(state())

        // The slides and the file in the folder; the two links do not count.
        composeRule.onNodeWithText(plural(R.plurals.storage_file_count, 2), useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText(plural(R.plurals.storage_file_count, 0), useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun `a link that leaves the app is marked and names its site`() {
        show(state())

        composeRule.onNodeWithText("example.com", useUnmergedTree = true).assertIsDisplayed()
        assertEquals(string(R.string.click_open_in_browser), clickLabel("Course site"))
        // Only that one: the link that opens in the app has neither.
        composeRule.onNodeWithTag(OPENS_BROWSER_TAG, useUnmergedTree = true).assertIsDisplayed()
        assertNull(clickLabel("Handout"))
        assertNull(clickLabel("Slides"))
    }

    /** The sample course with the syllabus in the state [snapshot] describes. */
    private fun syllabus(snapshot: (key: String) -> DownloadSnapshot): CourseDetailUiState {
        val items = previewList()
        val key = items.items.filterIsInstance<CourseListItem.Module>().first().module.files.single().download.key
        return previewCourseState(CourseDetailContent.Content(items)).copy(downloads = snapshot(key))
    }

    private fun downloading() = syllabus { DownloadSnapshot(active = mapOf(it to DownloadState.Downloading(45))) }

    private fun completed() = syllabus { DownloadSnapshot(copies = mapOf(it to DownloadedCopy(it, localName(), 1L, null))) }

    private fun localName() = previewList().items.filterIsInstance<CourseListItem.Module>().first().module.files.single().download.localName

    private fun fontFeatures(text: String): String? {
        val layouts = mutableListOf<TextLayoutResult>()
        composeRule.onNodeWithText(text, useUnmergedTree = true).fetchSemanticsNode()
            .config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        return layouts.single().layoutInput.style.fontFeatureSettings
    }

    private fun checkWidth() = composeRule.onNodeWithContentDescription(string(R.string.cd_open_file), useUnmergedTree = true)
        .fetchSemanticsNode().boundsInRoot.width

    @Test
    fun `the figures are tabular only while the download runs`() {
        var state by mutableStateOf(downloading())
        composeRule.setAppContent { CourseDetailScreen(state = state, onAction = {}, onBackClick = {}) }

        assertEquals("tnum", fontFeatures("200.0 KB · ${string(R.string.download_status_percent, 45)}"))

        state = completed()
        composeRule.waitForIdle()
        assertNull(fontFeatures("200.0 KB"))
    }

    @Test
    fun `a file already on the device has its check at once`() {
        composeRule.mainClock.autoAdvance = false
        show(completed())
        composeRule.mainClock.advanceTimeByFrame()

        assertEquals(24f, checkWidth(), 0.5f)
    }

    @Test
    fun `the check grows in when the download ends on screen`() {
        var state by mutableStateOf(downloading())
        composeRule.setAppContent { CourseDetailScreen(state = state, onAction = {}, onBackClick = {}) }
        composeRule.waitForIdle()
        composeRule.mainClock.autoAdvance = false

        composeRule.runOnUiThread {
            state = completed()
            // With the clock stopped nothing else tells the composition that the state changed.
            Snapshot.sendApplyNotifications()
        }
        repeat(3) { composeRule.mainClock.advanceTimeByFrame() }
        assertTrue(checkWidth().toString(), checkWidth() < 23f)

        composeRule.mainClock.advanceTimeBy(300)
        assertEquals(24f, checkWidth(), 0.5f)
    }

    @Test
    fun `with reduced motion the check does not grow`() {
        var state by mutableStateOf(downloading())
        composeRule.setAppContent {
            CompositionLocalProvider(LocalReduceMotion provides true) {
                CourseDetailScreen(state = state, onAction = {}, onBackClick = {})
            }
        }
        composeRule.waitForIdle()
        composeRule.mainClock.autoAdvance = false

        composeRule.runOnUiThread {
            state = completed()
            Snapshot.sendApplyNotifications()
        }
        repeat(3) { composeRule.mainClock.advanceTimeByFrame() }

        assertEquals(24f, checkWidth(), 0.5f)
    }

    @Test
    @Config(qualifiers = "w320dp-h1600dp")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `with a font twice as large the state of a download is not cut`() {
        val file = previewList().items.filterIsInstance<CourseListItem.Module>().first().module.files.single()
        val meta = "PDF · 200.0 KB · Dec 12, 2026"
        composeRule.setAppContentAtFontScale(2f) {
            RowLabels(title = file.filename, meta = fileMeta(meta, DownloadState.UpdateAvailable), modifier = Modifier.width(180.dp))
        }

        composeRule.onNodeWithText("$meta · ${string(R.string.download_status_update)}").assertTextNotCut()
    }

    @Test
    fun `news are named on the file and counted on what contains it`() {
        val changes = mapOf(
            CourseFileId(10, "/", "slides.pdf") to ChangeType.UPDATED,
            CourseFileId(11, "/Extra/", "a.pdf") to ChangeType.ADDED,
            // Same name, another module: not this file.
            CourseFileId(99, "/", "slides.pdf") to ChangeType.ADDED
        )
        show(state(folders = setOf(folderRootKey(11), folderKey(11, "/Extra")), changes = changes))

        fun lead(text: String) = composeRule.onNodeWithText(text).fetchSemanticsNode().config[SemanticsProperties.Text][1].text
        assertTrue(lead("Slides").startsWith(string(R.string.news_updated)))
        assertTrue(lead("a.pdf").startsWith(string(R.string.news_added)))
        assertEquals(plural(R.plurals.news_count, 1), lead("Material"))
        assertEquals(plural(R.plurals.news_count, 1), lead("Extra"))
        composeRule.onNodeWithText("${plural(R.plurals.news_count, 2)} · ", substring = true).assertIsDisplayed()
    }
}
