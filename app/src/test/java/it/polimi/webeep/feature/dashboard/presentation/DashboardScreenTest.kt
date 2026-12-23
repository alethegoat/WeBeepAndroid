package it.polimi.webeep.feature.dashboard.presentation

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import it.polimi.webeep.R
import it.polimi.webeep.core.common.DataError
import it.polimi.webeep.core.common.RefreshState
import it.polimi.webeep.core.ui.util.lastUpdateText
import it.polimi.webeep.util.setAppContent
import it.polimi.webeep.util.string
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
class DashboardScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val actions = mutableListOf<DashboardAction>()
    private val openedCourses = mutableListOf<Int>()
    private var settingsClicks = 0

    private fun show(state: DashboardUiState) {
        composeRule.setAppContent {
            DashboardScreen(
                state = state,
                onAction = { actions += it },
                onCourseClick = { openedCourses += it },
                onSettingsClick = { settingsClicks++ }
            )
        }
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
        composeRule.onNodeWithText(string(R.string.reset_filters)).performClick()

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
        composeRule.setAppContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 2f)) {
                DashboardScreen(
                    state = previewContentState(previewCourses).copy(refresh = RefreshState.Failed(DataError.Network)),
                    onAction = { actions += it },
                    onCourseClick = {},
                    onSettingsClick = {}
                )
            }
        }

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
        composeRule.setAppContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 2f)) {
                DashboardScreen(
                    state = previewContentState(previewCourses).copy(canOfferNotifications = true),
                    onAction = { actions += it },
                    onCourseClick = {},
                    onSettingsClick = {}
                )
            }
        }

        composeRule.onNodeWithText(string(R.string.notification_prompt_dismiss)).assertIsDisplayed()
        composeRule.onNodeWithText(string(R.string.notification_prompt_enable)).assertIsDisplayed()
    }
}
