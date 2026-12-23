package it.polimi.webeep.feature.dashboard.presentation

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import it.polimi.webeep.R
import it.polimi.webeep.core.common.DataError
import it.polimi.webeep.core.common.RefreshState
import it.polimi.webeep.core.ui.util.lastUpdateText
import it.polimi.webeep.util.assertTextNotCut
import it.polimi.webeep.util.plural
import it.polimi.webeep.util.setAppContent
import it.polimi.webeep.util.setAppContentAtFontScale
import it.polimi.webeep.util.string
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
class DashboardScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val actions = mutableListOf<DashboardAction>()
    private val openedCourses = mutableListOf<Int>()
    private var settingsClicks = 0
    private var newsClicks = 0
    private var deadlinesClicks = 0
    private val searches = mutableListOf<String>()

    private fun show(state: DashboardUiState, chosenCourseId: Int? = null) {
        composeRule.setAppContent {
            DashboardScreen(
                state = state,
                onAction = { actions += it },
                onCourseClick = { openedCourses += it },
                onNewsClick = { newsClicks++ },
                onDeadlinesClick = { deadlinesClicks++ },
                onSearchClick = { searches += it },
                onSettingsClick = { settingsClicks++ },
                chosenCourseId = chosenCourseId
            )
        }
    }

    @Test
    fun `only the course open beside the list is marked`() {
        show(previewContentState(previewCourses), chosenCourseId = 2)

        val name = hasText("Mathematical Analysis 1")
        composeRule.onNode(name and hasClickAction()).assertIsSelected()
        composeRule.onNode(hasText("Technologies for Information Systems") and hasClickAction())
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Selected))
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun `a course opens from the keyboard`() {
        show(previewContentState(previewCourses))
        val card = composeRule.onNode(hasText("Mathematical Analysis 1") and hasClickAction())

        card.requestFocus()
        card.assertIsFocused().performKeyInput { pressKey(Key.Enter) }

        assertEquals(listOf(2), openedCourses)
    }

    @Test
    fun `loading shows the skeleton and no courses`() {
        show(DashboardUiState())

        composeRule.onNodeWithTag(TestTags.COURSE_SKELETON).assertIsDisplayed()
        composeRule.onNodeWithText(string(R.string.search_courses_placeholder)).assertDoesNotExist()
    }

    @Test
    fun `content shows the course titles and the greeting`() {
        show(previewContentState(previewCourses))

        composeRule.onNodeWithText("Technologies for Information Systems").assertIsDisplayed()
        composeRule.onNodeWithText("Mathematical Analysis 1").assertExists()
        composeRule.onNodeWithText("Alessio Rossi").assertIsDisplayed()
    }

    @Test
    fun `typing in the search field sends the query`() {
        show(previewContentState(previewCourses))

        composeRule.onNode(hasSetTextAction()).performTextInput("math")

        assertEquals(listOf<DashboardAction>(DashboardAction.SearchQueryChange("math")), actions)
    }

    @Test
    fun `the search in every course opens beside the field, with what is typed`() {
        var state by mutableStateOf(previewContentState(previewCourses))
        composeRule.setAppContent {
            DashboardScreen(
                state = state,
                onAction = {},
                onCourseClick = {},
                onNewsClick = {},
                onDeadlinesClick = {},
                onSearchClick = { searches += it },
                onSettingsClick = {}
            )
        }
        composeRule.onNodeWithText(string(R.string.search_everywhere, ""), substring = true).assertDoesNotExist()
        composeRule.onNodeWithContentDescription(string(R.string.search_all_title)).performClick()

        state = state.copy(searchQuery = "quiz ")
        composeRule.onNodeWithText(string(R.string.search_everywhere, "quiz")).performClick()

        assertEquals(listOf("", "quiz"), searches)
    }

    @Test
    fun `one letter does not offer the search in every course`() {
        show(previewContentState(previewCourses).copy(searchQuery = "q"))

        composeRule.onNodeWithText(string(R.string.search_everywhere, "q")).assertDoesNotExist()
    }

    @Test
    fun `with no course found the search in every course is still offered`() {
        val state = previewContentState(previewCourses)
        val content = (state.content as DashboardContent.Success).copy(visibleCourses = emptyList())
        show(state.copy(searchQuery = "quiz", content = content))

        composeRule.onNodeWithText(string(R.string.no_courses_found)).assertIsDisplayed()
        composeRule.onNodeWithText(string(R.string.search_everywhere, "quiz")).performClick()

        assertEquals(listOf("quiz"), searches)
    }

    @Test
    fun `choosing a filter sends it`() {
        show(previewContentState(previewCourses))

        composeRule.onNodeWithText(string(R.string.filter_past)).performClick()

        assertEquals(listOf<DashboardAction>(DashboardAction.FilterChange(CourseFilter.PAST)), actions)
    }

    @Test
    fun `choosing the filter already selected sends nothing`() {
        show(previewContentState(previewCourses))

        composeRule.onNodeWithText(string(R.string.filter_active)).performClick()

        assertEquals(emptyList<DashboardAction>(), actions)
    }

    @Test
    fun `no courses at all offers a refresh`() {
        show(previewContentState(emptyList()))

        composeRule.onNodeWithText(string(R.string.no_courses_found)).assertIsDisplayed()
        composeRule.onNodeWithText(string(R.string.no_courses_enrolled)).assertIsDisplayed()
        composeRule.onNodeWithText(string(R.string.refresh)).performClick()

        assertEquals(listOf<DashboardAction>(DashboardAction.Refresh), actions)
    }

    @Test
    fun `filters hiding every course offer to reset them`() {
        val state = DashboardUiState(
            content = DashboardContent.Success(courses = previewCourses, visibleCourses = emptyList()),
            searchQuery = "zzz"
        )
        show(state)

        composeRule.onNodeWithText(string(R.string.try_changing_filters)).assertIsDisplayed()
        composeRule.onNodeWithText(string(R.string.reset_filters)).performScrollTo().performClick()

        assertEquals(listOf<DashboardAction>(DashboardAction.ResetFilters), actions)
    }

    @Test
    fun `error shows its message and retry works`() {
        show(DashboardUiState(content = DashboardContent.Error(R.string.error_data_network)))

        composeRule.onNodeWithText(string(R.string.dashboard_error_title)).assertIsDisplayed()
        composeRule.onNodeWithText(string(R.string.error_data_network)).assertIsDisplayed()
        composeRule.onNodeWithText(string(R.string.retry)).performClick()

        assertEquals(listOf<DashboardAction>(DashboardAction.Retry), actions)
    }

    @Test
    fun `offline with cached courses shows the cache banner`() {
        show(previewContentState(previewCourses, isOnline = false))

        composeRule.onNodeWithText(string(R.string.offline_cache_message)).assertIsDisplayed()
    }

    @Test
    fun `offline without cache says there is no connection`() {
        show(previewContentState(emptyList(), isOnline = false))

        composeRule.onNodeWithText(string(R.string.offline_no_connection_message)).assertIsDisplayed()
    }

    @Test
    fun `online hides the offline banner`() {
        show(previewContentState(previewCourses))

        composeRule.onNodeWithText(string(R.string.offline_cache_message)).assertDoesNotExist()
    }

    private fun updatedText(updatedAt: Long, offline: Boolean = false) = ApplicationProvider.getApplicationContext<Context>()
        .lastUpdateText(updatedAt, System.currentTimeMillis(), ZoneId.systemDefault(), offline)

    @Test
    fun `the header says when the courses were last updated`() {
        val updatedAt = System.currentTimeMillis()

        show(previewContentState(previewCourses).copy(lastUpdatedAt = updatedAt))

        composeRule.onNodeWithText(updatedText(updatedAt)).assertIsDisplayed()
    }

    @Test
    fun `offline the notice gives the time and the label is not repeated`() {
        val updatedAt = System.currentTimeMillis()

        show(previewContentState(previewCourses, isOnline = false).copy(lastUpdatedAt = updatedAt))

        composeRule.onNodeWithText(updatedText(updatedAt, offline = true))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
        composeRule.onNodeWithText(updatedText(updatedAt)).assertDoesNotExist()
        composeRule.onNodeWithText(string(R.string.retry)).assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "w360dp-h1200dp")
    fun `a failed refresh says why above the courses and offers to retry`() {
        val updatedAt = System.currentTimeMillis()
        val state = previewContentState(previewCourses)
            .copy(refresh = RefreshState.Failed(DataError.Server("x")), lastUpdatedAt = updatedAt)

        show(state)

        composeRule.onNodeWithText(string(R.string.refresh_failed, string(R.string.error_data_server))).assertIsDisplayed()
        composeRule.onNodeWithText(updatedText(updatedAt)).assertIsDisplayed()
        composeRule.onNodeWithText("Mathematical Analysis 1").assertExists()
        composeRule.onNodeWithText(string(R.string.retry)).assertHeightIsAtLeast(48.dp).performClick()
        assertEquals(listOf<DashboardAction>(DashboardAction.Refresh), actions)
    }

    @Test
    fun `an expired session adds no notice`() {
        show(previewContentState(previewCourses).copy(refresh = RefreshState.Failed(DataError.Unauthorized)))

        composeRule.onNodeWithText(string(R.string.retry)).assertDoesNotExist()
    }

    @Test
    fun `pulling the list down asks for a refresh`() {
        show(previewContentState(previewCourses))

        composeRule.onRoot().performTouchInput { swipeDown(startY = height / 4f, endY = bottom) }
        composeRule.waitForIdle()

        assertEquals(listOf<DashboardAction>(DashboardAction.Refresh), actions)
    }

    @Test
    @Config(qualifiers = "w360dp-h1200dp")
    fun `the failure notice keeps its button with a font twice as large`() {
        showAtDoubleFontSize(previewContentState(previewCourses).copy(refresh = RefreshState.Failed(DataError.Network)))

        composeRule.onNodeWithText(string(R.string.refresh_failed, string(R.string.error_data_network))).assertIsDisplayed()
        composeRule.onNodeWithText(string(R.string.retry)).assertIsDisplayed()
    }

    @Test
    fun `clicking a course opens it by id`() {
        show(previewContentState(previewCourses))

        composeRule.onNodeWithText("Mathematical Analysis 1").performClick()

        assertEquals(listOf(2), openedCourses)
    }

    @Test
    fun `settings button calls the settings lambda`() {
        show(previewContentState(previewCourses))

        composeRule.onNodeWithContentDescription(string(R.string.cd_settings)).performClick()

        assertEquals(1, settingsClicks)
    }

    @Test
    fun `the notification card explains itself and both buttons answer it`() {
        show(previewContentState(previewCourses).copy(canOfferNotifications = true))

        composeRule.onNodeWithText(string(R.string.notification_prompt_title)).assertIsDisplayed()
        composeRule.onNodeWithText(string(R.string.notification_prompt_body)).assertIsDisplayed()
        composeRule.onNodeWithText(string(R.string.notification_prompt_enable)).assertHeightIsAtLeast(48.dp).performClick()
        composeRule.onNodeWithText(string(R.string.notification_prompt_dismiss)).assertHeightIsAtLeast(48.dp).performClick()

        assertEquals(listOf(DashboardAction.EnableNotifications, DashboardAction.DismissNotificationPrompt), actions)
    }

    @Test
    fun `no notification card unless notifications can be offered`() {
        show(previewContentState(previewCourses))

        composeRule.onNodeWithText(string(R.string.notification_prompt_title)).assertDoesNotExist()
    }

    @Test
    fun `no notification card without courses`() {
        show(previewContentState(emptyList()).copy(canOfferNotifications = true))

        composeRule.onNodeWithText(string(R.string.notification_prompt_title)).assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "w360dp-h1200dp")
    fun `the notification card keeps both buttons with a font twice as large`() {
        showAtDoubleFontSize(previewContentState(previewCourses).copy(canOfferNotifications = true))

        composeRule.onNodeWithText(string(R.string.notification_prompt_dismiss)).assertIsDisplayed()
        composeRule.onNodeWithText(string(R.string.notification_prompt_enable)).assertIsDisplayed()
    }

    @Test
    fun `the notification card stands above the search field`() {
        show(previewContentState(previewCourses).copy(canOfferNotifications = true))

        val card = composeRule.onNodeWithText(string(R.string.notification_prompt_title)).getUnclippedBoundsInRoot()
        val search = composeRule.onNode(hasSetTextAction()).getUnclippedBoundsInRoot()

        assertTrue(card.bottom < search.top)
    }

    @Test
    @Config(qualifiers = "w360dp-h1200dp")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `the search placeholder is not cut with a font twice as large`() {
        showAtDoubleFontSize(previewContentState(previewCourses))

        val placeholder = composeRule.onNodeWithText(string(R.string.search_courses_placeholder), useUnmergedTree = true)
        placeholder.assertTextNotCut()
        val field = composeRule.onNode(hasSetTextAction()).getUnclippedBoundsInRoot()
        val text = placeholder.getUnclippedBoundsInRoot()

        assertTrue(field.bottom - field.top >= text.bottom - text.top)
    }

    @Test
    @Config(qualifiers = "w360dp-h1200dp")
    fun `on a phone the skeleton has one column like the grid`() = assertSkeletonColumnsMatchTheGrid(expected = 1)

    @Test
    @Config(qualifiers = "w840dp-h900dp")
    fun `on a wide screen the skeleton has as many columns as the grid`() = assertSkeletonColumnsMatchTheGrid(expected = 2)

    @Test
    @Config(qualifiers = "w1280dp-h800dp")
    fun `on a large screen search stays compact in the middle`() {
        show(previewContentState(previewCourses))

        val window = composeRule.onRoot().getUnclippedBoundsInRoot()
        val field = composeRule.onNode(hasSetTextAction()).getUnclippedBoundsInRoot()
        // The button beside the field ends the row; its bounds are 4 dp smaller than its touch target on each side.
        val button = composeRule.onNodeWithContentDescription(string(R.string.search_all_title)).getUnclippedBoundsInRoot()

        assertTrue(button.right - field.left < (window.right - window.left) / 2)
        assertEquals((field.left - window.left).value, (window.right - button.right).value, 5f)
    }

    private fun showAtDoubleFontSize(state: DashboardUiState) = composeRule.setAppContentAtFontScale(2f) {
        DashboardScreen(
            state = state,
            onAction = { actions += it },
            onCourseClick = {},
            onNewsClick = {},
            onDeadlinesClick = {},
            onSearchClick = {},
            onSettingsClick = {}
        )
    }

    private fun assertSkeletonColumnsMatchTheGrid(expected: Int) {
        var state by mutableStateOf(DashboardUiState())
        composeRule.setAppContent {
            DashboardScreen(
                state = state,
                onAction = {},
                onCourseClick = {},
                onNewsClick = {},
                onDeadlinesClick = {},
                onSearchClick = {},
                onSettingsClick = {}
            )
        }
        val skeleton = columnsOf(hasTestTag(TestTags.SKELETON_CARD))

        state = previewContentState(previewCourses)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(TestTags.COURSE_SKELETON).assertDoesNotExist()
        val grid = columnsOf(
            hasClickAction() and (hasText("Technologies for Information Systems") or hasText("Mathematical Analysis 1"))
        )

        assertEquals(expected, skeleton)
        assertEquals(skeleton, grid)
    }

    private fun columnsOf(cards: SemanticsMatcher): Int =
        composeRule.onAllNodes(cards).fetchSemanticsNodes().map { it.boundsInRoot.left }.distinct().size

    @Test
    fun `the star of a card sends the course to toggle`() {
        show(previewContentState(previewCourses.take(1)).copy(canChangeFavourites = true))

        composeRule.onNodeWithContentDescription(string(R.string.cd_favourite)).performClick()

        assertEquals(listOf<DashboardAction>(DashboardAction.ToggleFavourite(previewCourses.first().id)), actions)
    }

    @Test
    fun `without the server function there is no star`() {
        show(previewContentState(previewCourses.take(1)))

        composeRule.onNodeWithContentDescription(string(R.string.cd_favourite)).assertDoesNotExist()
    }

    @Test
    fun `without news the button in the bar still leads to the list`() {
        show(previewContentState(previewCourses))

        composeRule.onNodeWithContentDescription(string(R.string.news_title)).performClick()

        assertEquals(1, newsClicks)
        composeRule.onNodeWithText(string(R.string.news_card_action)).assertDoesNotExist()
    }

    @Test
    fun `news are counted in the bar, on a card and on their course`() {
        show(previewContentState(previewCourses).copy(unseenNews = mapOf(1 to 3)))

        composeRule.onNodeWithContentDescription(plural(R.plurals.cd_news_unseen, 3)).assertIsDisplayed()
        composeRule.onNodeWithText(plural(R.plurals.news_card_title, 3)).assertIsDisplayed()
        composeRule.onNodeWithText(plural(R.plurals.news_card_body, 1)).assertIsDisplayed()
        composeRule.onNodeWithText("Technologies for Information Systems")
            .assert(hasContentDescription(plural(R.plurals.news_count, 3)))
        composeRule.onNodeWithText(string(R.string.news_card_action)).performClick()

        assertEquals(1, newsClicks)
    }

    @Test
    fun `the offer of notifications waits until the news are read`() {
        show(previewContentState(previewCourses).copy(canOfferNotifications = true, unseenNews = mapOf(1 to 1)))

        composeRule.onNodeWithText(string(R.string.notification_prompt_title)).assertDoesNotExist()
    }

    @Test
    fun `the deadlines have a button only where they are known`() {
        var state by mutableStateOf(previewContentState(previewCourses))
        composeRule.setAppContent {
            DashboardScreen(
                state = state,
                onAction = {},
                onCourseClick = {},
                onNewsClick = {},
                onDeadlinesClick = { deadlinesClicks++ },
                onSearchClick = { searches += it },
                onSettingsClick = {}
            )
        }
        composeRule.onNodeWithContentDescription(string(R.string.deadlines_title)).assertDoesNotExist()

        state = state.copy(hasDeadlines = true)
        composeRule.onNodeWithContentDescription(string(R.string.deadlines_title)).performClick()

        assertEquals(1, deadlinesClicks)
    }

    @Test
    fun `a close deadline takes the place of the news on top`() {
        val deadline = NextDeadline("Homework 1", "Analisi", System.currentTimeMillis() + 60_000)
        show(previewContentState(previewCourses).copy(unseenNews = mapOf(1 to 3), nextDeadline = deadline))

        composeRule.onNodeWithText("Homework 1").assertIsDisplayed()
        composeRule.onNodeWithText("Analisi", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText(string(R.string.news_card_action)).assertDoesNotExist()
        composeRule.onNodeWithText(string(R.string.deadline_card_action)).performClick()

        assertEquals(1, deadlinesClicks)
    }
}
