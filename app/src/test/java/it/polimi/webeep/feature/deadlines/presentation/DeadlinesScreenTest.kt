package it.polimi.webeep.feature.deadlines.presentation

import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import it.polimi.webeep.R
import it.polimi.webeep.core.common.DataError
import it.polimi.webeep.core.common.RefreshState
import it.polimi.webeep.util.plural
import it.polimi.webeep.util.setAppContent
import it.polimi.webeep.util.setAppContentAtFontScale
import it.polimi.webeep.util.string
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w400dp-h800dp")
class DeadlinesScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val actions = mutableListOf<DeadlinesAction>()
    private var backClicks = 0
    private val now = at("2026-12-23T12:00")

    private fun at(time: String) = LocalDateTime.parse(time).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun row(id: Long, time: String, url: String? = "https://webeep.polimi.it/$id", name: String = "Homework $id") =
        DeadlineUiModel(id, name, "Analisi", "assign", at(time), url)

    private fun show(state: DeadlinesUiState) = composeRule.setAppContent {
        DeadlinesScreen(state = state, now = now, onAction = { actions += it }, onBackClick = { backClicks++ })
    }

    private fun show(vararg rows: DeadlineUiModel) =
        show(DeadlinesUiState(content = DeadlinesContent.Items(rows.toList()), refresh = RefreshState.Done))

    @Test
    fun `every group has its heading and every row says when`() {
        show(row(1, "2026-12-23T11:00"), row(2, "2026-12-23T15:30"), row(3, "2026-12-24T23:59"), row(4, "2027-02-10T10:00"))

        listOf(R.string.deadlines_overdue, R.string.day_today, R.string.deadlines_tomorrow, R.string.deadlines_later).forEach {
            composeRule.onNodeWithText(string(it)).assertIsDisplayed()
        }
        composeRule.onNodeWithText(plural(R.plurals.deadline_in_hours, 3), substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("11:59", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("2027", substring = true).assertIsDisplayed()
    }

    @Test
    fun `the last hour is told in minutes`() {
        show(row(1, "2026-12-23T12:40"))

        composeRule.onNodeWithText(plural(R.plurals.deadline_in_minutes, 40), substring = true).assertIsDisplayed()
    }

    @Test
    fun `a row opens its page, one without a page is only read`() {
        val withPage = row(1, "2026-12-24T10:00")
        show(withPage, row(2, "2026-12-24T11:00", url = null))

        composeRule.onNodeWithText("Homework 1").assertHasClickAction().performClick()
        composeRule.onNodeWithText("Homework 2").assertHasNoClickAction()

        assertEquals(listOf(DeadlinesAction.OpenDeadline(withPage)), actions)
    }

    @Test
    fun `a deadline without a name says what kind of activity it is`() {
        show(row(1, "2026-12-24T10:00", name = ""))

        composeRule.onNodeWithText(string(R.string.activity_assign)).assertIsDisplayed()
    }

    @Test
    fun `with nothing to do the list can still be refreshed`() {
        show()

        composeRule.onNodeWithText(string(R.string.deadlines_empty_title)).assertIsDisplayed()
        composeRule.onNodeWithText(string(R.string.refresh)).performClick()

        assertEquals(listOf<DeadlinesAction>(DeadlinesAction.Refresh), actions)
    }

    @Test
    fun `an error says why and offers to retry`() {
        show(DeadlinesUiState(content = DeadlinesContent.Error(R.string.error_data_network), refresh = RefreshState.Offline))

        composeRule.onNodeWithText(string(R.string.error_data_network)).assertIsDisplayed()
        composeRule.onNodeWithText(string(R.string.retry)).performClick()

        assertEquals(listOf<DeadlinesAction>(DeadlinesAction.Retry), actions)
    }

    @Test
    fun `a failed refresh is a notice above the list`() {
        show(
            DeadlinesUiState(
                content = DeadlinesContent.Items(listOf(row(1, "2026-12-24T10:00"))),
                refresh = RefreshState.Failed(DataError.Server("unknown")),
                lastUpdatedAt = now
            )
        )

        composeRule.onNodeWithText("Homework 1").assertIsDisplayed()
        composeRule.onNodeWithText(string(R.string.retry)).performClick()

        assertEquals(listOf<DeadlinesAction>(DeadlinesAction.Refresh), actions)
    }

    @Test
    fun `large text keeps the name and the date`() {
        composeRule.setAppContentAtFontScale(2f) {
            DeadlinesScreen(
                state = DeadlinesUiState(content = DeadlinesContent.Items(listOf(row(1, "2026-12-23T15:30"))), refresh = RefreshState.Done),
                now = now,
                onAction = {},
                onBackClick = {}
            )
        }

        composeRule.onNodeWithText("Homework 1").assertIsDisplayed()
        composeRule.onNodeWithText(plural(R.plurals.deadline_in_hours, 3), substring = true).assertIsDisplayed()
    }

    @Test
    fun `back leaves the screen`() {
        show()

        composeRule.onNodeWithContentDescription(string(R.string.cd_back)).performClick()

        assertEquals(1, backClicks)
    }
}
