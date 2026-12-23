package it.polimi.webeep.feature.search.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.test.ext.junit.runners.AndroidJUnit4
import it.polimi.webeep.R
import it.polimi.webeep.feature.course.domain.model.FileResource
import it.polimi.webeep.feature.download.domain.model.DownloadState
import it.polimi.webeep.feature.search.domain.model.SearchTarget
import it.polimi.webeep.util.plural
import it.polimi.webeep.util.setAppContent
import it.polimi.webeep.util.string
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w400dp-h800dp")
class SearchScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val actions = mutableListOf<SearchAction>()
    private var backClicks = 0

    private val file = SearchTarget.File(FileResource("a.pdf", "/", "https://webeep.polimi.it/pluginfile.php/a.pdf", 0L, null, null))
    private val quiz = SearchTarget.Activity("quiz", "https://webeep.polimi.it/mod/quiz/view.php?id=1")

    private fun entry(
        title: String,
        target: SearchTarget = file,
        host: String? = null,
        download: DownloadState = DownloadState.NotStarted
    ) = EntryRow(title, 1, MarkedText(title), MarkedText("Analisi · Lezioni"), target, host, download)

    private fun found(vararg rows: EntryRow, query: String = "a", moreCount: Int = 0) =
        SearchContent.Found(query, materials = SearchGroup(rows.toList(), moreCount))

    private fun show(content: SearchContent, query: String = "ab", missingCourses: Int = 0) =
        composeRule.setAppContent { Screen(SearchUiState(query, content, missingCourses)) }

    @Composable
    private fun Screen(state: SearchUiState) = SearchScreen(state, onAction = { actions += it }, onBackClick = { backClicks++ })

    private fun clickLabel(label: String) =
        SemanticsMatcher("has click label $label") { it.config.getOrNull(SemanticsActions.OnClick)?.label == label }

    @Test
    fun `an empty search is ready to be typed in`() {
        show(SearchContent.Idle, query = "")

        composeRule.onNode(hasSetTextAction()).assertIsFocused().performTextInput("ab")

        composeRule.onNodeWithText(string(R.string.search_idle_subtitle)).assertIsDisplayed()
        assertEquals(listOf<SearchAction>(SearchAction.QueryChange("ab")), actions)
    }

    @Test
    fun `a query from the dashboard shows its results without the keyboard`() {
        show(found(entry("a.pdf")))

        composeRule.onNode(hasSetTextAction()).assertIsNotFocused()
    }

    @Test
    fun `each group has its title, and a tap sends the row`() {
        val course = CourseRow(1, MarkedText("Fisica"), MarkedText("052000"))
        val exam = entry("Quiz 1", quiz)
        show(SearchContent.Found("a", SearchGroup(listOf(course)), SearchGroup(listOf(entry("a.pdf"))), SearchGroup(listOf(exam))))

        listOf(R.string.search_group_courses, R.string.search_group_materials, R.string.search_group_activities).forEach {
            composeRule.onNodeWithText(string(it)).assertIsDisplayed()
        }
        composeRule.onNodeWithText("Fisica").performClick()
        composeRule.onNodeWithText("Quiz 1").performClick()

        assertEquals(listOf(SearchAction.OpenCourse(course), SearchAction.OpenEntry(exam)), actions)
    }

    @Test
    fun `rows say what a tap does and what is on the device`() {
        show(
            found(
                entry("a.pdf", download = DownloadState.Completed),
                entry("Esami", SearchTarget.Folder),
                entry("Sito", SearchTarget.Link("https://example.org"), host = "example.org"),
                entry("Quiz 1", quiz)
            )
        )

        composeRule.onNodeWithContentDescription(string(R.string.file_viewer_downloaded)).assertIsDisplayed()
        composeRule.onNodeWithText("Esami").assert(clickLabel(string(R.string.news_open_course)))
        composeRule.onNodeWithText("Sito").assert(clickLabel(string(R.string.click_open_in_browser)))
        composeRule.onNodeWithText("Quiz 1").assert(clickLabel(string(R.string.click_open_in_webeep)))
        composeRule.onNodeWithText("example.org · Analisi · Lezioni").assertIsDisplayed()
        composeRule.onNodeWithText("${string(R.string.activity_quiz)} · Analisi · Lezioni").assertIsDisplayed()
    }

    @Test
    fun `what was found is in bold, also after the type of an activity`() {
        val row = EntryRow("q", 1, MarkedText("Quiz 1", listOf(0..1)), MarkedText("Analisi", listOf(3..6)), quiz)
        show(found(row))

        fun boldIn(text: String): List<String> {
            val node = composeRule.onNode(hasText(text), useUnmergedTree = true).fetchSemanticsNode()
            val shown: AnnotatedString = node.config[SemanticsProperties.Text].single()
            return shown.spanStyles.filter { it.item.fontWeight == FontWeight.Bold }.map { shown.text.substring(it.start, it.end) }
        }
        assertEquals(listOf("Qu"), boldIn("Quiz 1"))
        assertEquals(listOf("lisi"), boldIn("${string(R.string.activity_quiz)} · Analisi"))
    }

    @Test
    fun `it says how many results and courses are missing`() {
        show(found(entry("a.pdf"), moreCount = 12), missingCourses = 2)

        composeRule.onNodeWithText(plural(R.plurals.search_more, 12)).assertIsDisplayed()
        composeRule.onNodeWithText(plural(R.plurals.search_missing_courses, 2)).assertIsDisplayed()
    }

    @Test
    fun `with no match the courses not downloaded are a possible reason`() {
        show(SearchContent.NoMatches, missingCourses = 1)

        composeRule.onNodeWithText(string(R.string.search_none_title)).assertIsDisplayed()
        composeRule.onNodeWithText(plural(R.plurals.search_missing_courses, 1), substring = true).assertIsDisplayed()
    }

    @Test
    fun `a new query starts from the top`() {
        val rows = Array(60) { entry("$it.pdf") }
        var state by mutableStateOf(SearchUiState("ab", found(*rows, query = "ab")))
        composeRule.setAppContent { Screen(state) }
        composeRule.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("50.pdf"))

        state = SearchUiState("abc", found(*rows, query = "abc"))

        composeRule.onNodeWithText("0.pdf").assertIsDisplayed()
    }

    @Test
    fun `back leaves the screen`() {
        show(SearchContent.Loading)

        composeRule.onNodeWithContentDescription(string(R.string.cd_back)).performClick()

        assertEquals(1, backClicks)
    }
}
