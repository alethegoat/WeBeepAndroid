package it.polimi.webeep.feature.news.presentation

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import it.polimi.webeep.R
import it.polimi.webeep.feature.course.domain.model.FileResource
import it.polimi.webeep.feature.sync.domain.model.ChangeType
import it.polimi.webeep.util.setAppContent
import it.polimi.webeep.util.string
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w400dp-h800dp")
class NewsScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val today = LocalDate.of(2026, 12, 23)
    private val actions = mutableListOf<NewsAction>()
    private var backClicks = 0

    private fun file(id: Long, change: ChangeType = ChangeType.ADDED, isUnseen: Boolean = true, isInCourse: Boolean = true) = NewsFile(
        id = id,
        courseId = 1,
        filename = "$id.pdf",
        change = change,
        detectedAt = today.atTime(LocalTime.of(14, 32)).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
        isUnseen = isUnseen,
        file = FileResource("$id.pdf", "/", "https://x/$id.pdf", 0L, null, null).takeIf { isInCourse }
    )

    private fun day(date: LocalDate, vararg files: NewsFile) = NewsDay(date, listOf(NewsCourse(1, "Fisica", files.toList())))

    private fun show(vararg days: NewsDay) = show(NewsContent.Days(days.toList()))

    private fun show(content: NewsContent) = composeRule.setAppContent {
        NewsScreen(state = NewsUiState(content), today = today, onAction = { actions += it }, onBackClick = { backClicks++ })
    }

    @Test
    fun `days have a name and each file says what happened to it`() {
        show(day(today, file(1)), day(today.minusDays(1), file(2, ChangeType.UPDATED, isUnseen = false)))

        composeRule.onNodeWithText(string(R.string.day_today)).assertIsDisplayed()
        composeRule.onNodeWithText(string(R.string.day_yesterday)).assertIsDisplayed()
        composeRule.onNodeWithText("1.pdf").assertIsDisplayed()
        composeRule.onNodeWithText(string(R.string.news_added), substring = true).assertIsDisplayed()
        composeRule.onNodeWithText(string(R.string.news_updated), substring = true).assertIsDisplayed()
    }

    @Test
    fun `only files not seen before carry the mark, which screen readers say`() {
        show(day(today, file(1), file(2, isUnseen = false)))

        composeRule.onAllNodes(hasContentDescription(string(R.string.news_unseen))).assertCountEquals(1)
        composeRule.onNodeWithText("1.pdf").assert(hasContentDescription(string(R.string.news_unseen)))
    }

    @Test
    fun `the files on screen are reported as shown, those further down are not`() {
        show(day(today, *Array(60) { file(it + 1L) }))
        composeRule.waitForIdle()

        val shown = actions.filterIsInstance<NewsAction.FilesShown>().flatMap { it.ids }.toSet()
        assertTrue(1L in shown)
        assertTrue(60L !in shown)
    }

    @Test
    fun `tapping a file opens it`() {
        val file = file(1)
        show(day(today, file))

        composeRule.onNodeWithText("1.pdf").performClick()

        assertEquals(NewsAction.OpenFile(file), actions.last())
    }

    @Test
    fun `a file that is gone says so and offers the course`() {
        show(day(today, file(1, isInCourse = false)))

        composeRule.onNodeWithText(string(R.string.news_file_gone), substring = true).assertIsDisplayed()
        val click = composeRule.onNodeWithText("1.pdf").fetchSemanticsNode().config[SemanticsActions.OnClick]
        assertEquals(string(R.string.news_open_course), click.label)
    }

    @Test
    fun `everything can be marked as seen while something is not`() {
        show(day(today, file(1)))

        composeRule.onNodeWithContentDescription(string(R.string.news_mark_all_seen)).performClick()

        assertEquals(NewsAction.MarkAllSeen, actions.last())
    }

    @Test
    fun `there is nothing to mark when everything has been seen`() {
        show(day(today, file(1, isUnseen = false)))

        composeRule.onNodeWithContentDescription(string(R.string.news_mark_all_seen)).assertDoesNotExist()
    }

    @Test
    fun `without news the screen says what will appear here`() {
        show(NewsContent.Empty)

        composeRule.onNodeWithText(string(R.string.news_empty_title)).assertIsDisplayed()
        composeRule.onNodeWithText(string(R.string.news_empty_subtitle)).assertIsDisplayed()
        composeRule.onNodeWithContentDescription(string(R.string.cd_back)).performClick()
        assertEquals(1, backClicks)
    }
}
