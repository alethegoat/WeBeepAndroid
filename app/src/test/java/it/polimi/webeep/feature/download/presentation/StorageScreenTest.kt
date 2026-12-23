package it.polimi.webeep.feature.download.presentation

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import it.polimi.webeep.R
import it.polimi.webeep.util.plural
import it.polimi.webeep.util.setAppContent
import it.polimi.webeep.util.string
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w400dp-h1600dp")
class StorageScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val actions = mutableListOf<StorageAction>()
    private var backClicks = 0

    private val files = StorageContent.Files(
        fileCount = 3,
        totalBytes = 3_072L,
        freeBytes = 2_048L,
        courses = listOf(
            CourseStorage(courseId = 1, title = "Fisica", sizeBytes = 2_048L, localNames = listOf("a", "b"), artKey = "052510"),
            CourseStorage(courseId = null, title = null, sizeBytes = 1_024L, localNames = listOf("c"))
        )
    )

    private fun show(state: StorageUiState) {
        composeRule.setAppContent {
            StorageScreen(state = state, onAction = { actions += it }, onBackClick = { backClicks++ })
        }
    }

    private fun message(count: Int, size: String) = InstrumentationRegistry.getInstrumentation().targetContext.resources
        .getQuantityString(R.plurals.storage_delete_message, count, count, size)

    @Test
    fun `the total, the free space and each course are listed`() {
        show(StorageUiState(files))

        composeRule.onNodeWithText("${plural(R.plurals.storage_file_count, 3)} · 3.0 KB").assertIsDisplayed()
        composeRule.onNodeWithText(string(R.string.storage_free_space, "2.0 KB")).assertIsDisplayed()
        composeRule.onNodeWithText("Fisica").assertIsDisplayed()
        composeRule.onNodeWithText("${plural(R.plurals.storage_file_count, 2)} · 2.0 KB").assertIsDisplayed()
        composeRule.onNodeWithText(string(R.string.storage_other_files)).assertIsDisplayed()
    }

    @Test
    fun `the bar is one element that says how much is used and by how many courses`() {
        show(StorageUiState(files))

        val description = InstrumentationRegistry.getInstrumentation().targetContext.resources
            .getQuantityString(R.plurals.storage_bar_courses_description, 1, "3.0 KB", 1)
        composeRule.onNodeWithContentDescription(description).assertIsDisplayed()
    }

    @Test
    fun `with no known course the bar only says how much is used`() {
        show(StorageUiState(files.copy(courses = files.courses.drop(1))))

        composeRule.onNodeWithContentDescription(string(R.string.storage_bar_description, "3.0 KB")).assertIsDisplayed()
    }

    @Test
    fun `the bar sits between the total and the courses`() {
        show(StorageUiState(files))

        val free = composeRule.onNodeWithText(string(R.string.storage_free_space, "2.0 KB")).getUnclippedBoundsInRoot()
        val bar = composeRule.onNode(hasContentDescription("3.0 KB", substring = true)).getUnclippedBoundsInRoot()
        val course = composeRule.onNodeWithText("Fisica").getUnclippedBoundsInRoot()
        assertTrue(free.bottom <= bar.top)
        assertTrue(bar.bottom <= course.top)
    }

    @Test
    fun `every course row has a colour mark before its size`() {
        show(StorageUiState(files))

        val dots = composeRule.onAllNodesWithTag(STORAGE_DOT_TAG, useUnmergedTree = true)
        dots.assertCountEquals(2)
        val size = composeRule.onNodeWithText("${plural(R.plurals.storage_file_count, 2)} · 2.0 KB", useUnmergedTree = true)
        assertTrue(dots[0].getUnclippedBoundsInRoot().right <= size.getUnclippedBoundsInRoot().left)
    }

    @Test
    fun `every delete button asks first`() {
        show(StorageUiState(files))

        composeRule.onNodeWithContentDescription(string(R.string.cd_delete_course_files, "Fisica")).performClick()
        composeRule.onNodeWithContentDescription(string(R.string.cd_delete_other_files)).performClick()
        composeRule.onNodeWithText(string(R.string.storage_delete_all)).performClick()

        assertEquals(
            listOf<StorageAction>(
                StorageAction.RequestDelete(DeleteTarget.Course(1)),
                StorageAction.RequestDelete(DeleteTarget.Course(null)),
                StorageAction.RequestDelete(DeleteTarget.All)
            ),
            actions
        )
    }

    @Test
    fun `the dialog of a course names it and can be confirmed`() {
        show(StorageUiState(files, DeleteTarget.Course(1)))

        composeRule.onNodeWithText(string(R.string.storage_delete_course_title, "Fisica")).assertIsDisplayed()
        composeRule.onNodeWithText(message(2, "2.0 KB")).assertIsDisplayed()
        composeRule.onNodeWithText(string(R.string.delete)).performClick()

        assertEquals(listOf<StorageAction>(StorageAction.ConfirmDelete), actions)
    }

    @Test
    fun `deleting everything warns that downloads stop`() {
        show(StorageUiState(files, DeleteTarget.All))

        composeRule.onNodeWithText(string(R.string.storage_delete_all_title)).assertIsDisplayed()
        composeRule.onNodeWithText("${message(3, "3.0 KB")} ${string(R.string.storage_delete_all_running)}").assertIsDisplayed()
        composeRule.onNodeWithText(string(R.string.cancel)).performClick()

        assertEquals(listOf<StorageAction>(StorageAction.DismissDelete), actions)
    }

    @Test
    fun `the other files have their own question`() {
        show(StorageUiState(files, DeleteTarget.Course(null)))

        composeRule.onNodeWithText(string(R.string.storage_delete_other_title)).assertIsDisplayed()
    }

    @Test
    fun `nothing downloaded says so`() {
        show(StorageUiState(StorageContent.Empty))

        composeRule.onNodeWithText(string(R.string.storage_no_files)).assertIsDisplayed()
    }

    @Test
    fun `while counting nothing is claimed and back works`() {
        show(StorageUiState())

        composeRule.onNodeWithText(string(R.string.storage_no_files)).assertDoesNotExist()
        composeRule.onNodeWithContentDescription(string(R.string.cd_back)).performClick()

        assertEquals(1, backClicks)
    }
}
