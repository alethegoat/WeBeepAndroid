package it.polimi.webeep.feature.course.presentation

import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import coil.Coil
import coil.ImageLoader
import coil.decode.DataSource
import coil.intercept.Interceptor
import coil.memory.MemoryCache
import coil.request.ErrorResult
import coil.request.ImageRequest
import coil.request.SuccessResult
import it.polimi.webeep.R
import it.polimi.webeep.feature.course.domain.model.CourseSummary
import it.polimi.webeep.feature.course.presentation.components.COURSE_ART_TAG
import it.polimi.webeep.feature.course.presentation.components.COURSE_SCRIM_TAG
import it.polimi.webeep.feature.course.presentation.components.COURSE_TITLE_TAG
import it.polimi.webeep.feature.dashboard.presentation.CourseUiModel
import it.polimi.webeep.feature.dashboard.presentation.components.CourseCard
import it.polimi.webeep.util.assertTextNotCut
import it.polimi.webeep.util.setAppContent
import it.polimi.webeep.util.setAppContentAtFontScale
import it.polimi.webeep.util.string
import java.io.IOException
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val PHOTO = "https://example.invalid/cover.png"

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w400dp-h800dp")
class CourseHeaderTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val requests = mutableListOf<ImageRequest>()

    @After
    fun restoreImageLoader() = Coil.reset()

    private fun answerPhotos(succeed: Boolean) {
        val answer = Interceptor { chain ->
            requests += chain.request
            if (succeed) {
                SuccessResult(drawable = ColorDrawable(Color.RED), request = chain.request, dataSource = DataSource.NETWORK)
            } else {
                ErrorResult(drawable = null, request = chain.request, throwable = IOException("offline"))
            }
        }
        Coil.setImageLoader(
            ImageLoader.Builder(ApplicationProvider.getApplicationContext())
                .components { add(answer) }
                .build()
        )
    }

    private val stages = listOf(
        CourseDetailContent.Loading,
        CourseDetailContent.Empty,
        CourseDetailContent.Error(R.string.error_data_network),
        CourseDetailContent.Content(previewList())
    )

    private fun titlePosition(): Offset = composeRule.onNodeWithTag(COURSE_TITLE_TAG, useUnmergedTree = true)
        .fetchSemanticsNode().boundsInRoot.topLeft

    @Test
    fun `cover and title stay where they are in every state`() {
        var state by mutableStateOf(previewCourseState(CourseDetailContent.Loading))
        composeRule.setAppContent { CourseDetailScreen(state = state, onAction = {}, onBackClick = {}) }
        val position = titlePosition()

        stages.forEach { stage ->
            state = previewCourseState(stage)
            composeRule.waitForIdle()

            composeRule.onNodeWithTag(COURSE_ART_TAG, useUnmergedTree = true).assertIsDisplayed()
            composeRule.onNodeWithText("Technologies for Information Systems").assertIsDisplayed()
            assertEquals(stage.toString(), position, titlePosition())
        }
    }

    @Test
    fun `while the course is looked up the line of the title is kept`() {
        var state by mutableStateOf(previewCourseState(CourseDetailContent.Loading).copy(header = null))
        composeRule.setAppContent { CourseDetailScreen(state = state, onAction = {}, onBackClick = {}) }
        // An empty line has no bounds on screen, so its place and height are read instead.
        val unknown = composeRule.onNodeWithTag(COURSE_TITLE_TAG, useUnmergedTree = true).fetchSemanticsNode()
        composeRule.onNodeWithTag(COURSE_ART_TAG, useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithText(string(R.string.course_content_title)).assertDoesNotExist()
        val top = unknown.positionInRoot.y
        val height = unknown.size.height

        state = previewCourseState(CourseDetailContent.Loading)
        composeRule.waitForIdle()

        val named = composeRule.onNodeWithTag(COURSE_TITLE_TAG, useUnmergedTree = true).fetchSemanticsNode()
        assertEquals(top, named.positionInRoot.y)
        assertNotEquals(0, height)
    }

    @Test
    fun `a course that is not cached is named generically`() {
        composeRule.setAppContent {
            CourseDetailScreen(
                state = previewCourseState(CourseDetailContent.Empty).copy(header = courseHeaderOf(1, summary = null)),
                onAction = {},
                onBackClick = {}
            )
        }

        composeRule.onNodeWithText(string(R.string.course_content_title)).assertIsDisplayed()
        composeRule.onNodeWithTag(COURSE_ART_TAG, useUnmergedTree = true).assertIsDisplayed()
    }

    private fun showWithPhoto() {
        val header = courseHeaderOf(1, CourseSummary("052537 - ALGEBRA", imageUrl = PHOTO))
        composeRule.setAppContent {
            CourseDetailScreen(
                state = previewCourseState(CourseDetailContent.Empty).copy(header = header),
                onAction = {},
                onBackClick = {}
            )
        }
        composeRule.waitUntil { requests.isNotEmpty() }
        composeRule.waitForIdle()
    }

    @Test
    fun `a photo that fails leaves the art`() {
        answerPhotos(succeed = false)

        showWithPhoto()

        composeRule.onNodeWithTag(COURSE_ART_TAG, useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag(COURSE_SCRIM_TAG, useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun `over a photo the status bar gets a background`() {
        answerPhotos(succeed = true)

        showWithPhoto()

        composeRule.onNodeWithTag(COURSE_SCRIM_TAG, useUnmergedTree = true).assertExists()
    }

    @Test
    fun `the card and the header ask for the photo under one memory cache key`() {
        answerPhotos(succeed = false)
        val course = CourseUiModel(id = 1, shortname = "ALG", fullname = "052537 - ALGEBRA", courseImage = PHOTO)
        var showsCard by mutableStateOf(true)
        composeRule.setAppContent {
            if (showsCard) {
                CourseCard(course = course, onClick = {})
            } else {
                CourseDetailScreen(
                    state = previewCourseState(CourseDetailContent.Empty)
                        .copy(header = courseHeaderOf(1, CourseSummary(course.fullname, imageUrl = PHOTO))),
                    onAction = {},
                    onBackClick = {}
                )
            }
        }
        composeRule.waitUntil { requests.isNotEmpty() }
        composeRule.waitForIdle()
        val card = requests.last()
        requests.clear()

        showsCard = false
        composeRule.waitForIdle()
        composeRule.waitUntil { requests.isNotEmpty() }
        val header = requests.last()

        listOf(card, header).forEach { request ->
            assertEquals(MemoryCache.Key(PHOTO), request.memoryCacheKey)
            assertEquals(MemoryCache.Key(PHOTO), request.placeholderMemoryCacheKey)
        }
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `with a font twice as large the name of the course is not cut`() {
        val name = "052537 - ADVANCED ALGORITHMS AND PARALLEL PROGRAMMING FOR DISTRIBUTED ARCHITECTURES (ROSSI MARIO)"
        composeRule.setAppContentAtFontScale(2f) {
            CourseDetailScreen(
                state = previewCourseState(CourseDetailContent.Empty)
                    .copy(header = courseHeaderOf(1, CourseSummary(name, imageUrl = null))),
                onAction = {},
                onBackClick = {}
            )
        }

        val title = composeRule.onNodeWithTag(COURSE_TITLE_TAG, useUnmergedTree = true)
        title.assertTextNotCut()
        // More than the two lines it used to be limited to.
        val layouts = mutableListOf<TextLayoutResult>()
        title.fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        assertTrue(layouts.single().lineCount > 2)
    }

    @Test
    @Config(qualifiers = "w400dp-h500dp")
    fun `the bar shows the name as soon as the title is behind it`() {
        val state = previewCourseState(CourseDetailContent.Content(previewList(folders = previewExpandedFolders)))
        composeRule.setAppContent { CourseDetailScreen(state = state, onAction = {}, onBackClick = {}) }
        val name = "Technologies for Information Systems"
        val title = composeRule.onNodeWithTag(COURSE_TITLE_TAG, useUnmergedTree = true).fetchSemanticsNode()
        composeRule.onAllNodesWithText(name).assertCountEquals(1)

        // The bar is 64dp high; the labels under the title are still on screen when the title ends there.
        val toTitleBottom = title.boundsInRoot.bottom - with(composeRule.density) { 64.dp.toPx() }
        composeRule.onNode(hasScrollToIndexAction()).performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, toTitleBottom - 2f) }
        composeRule.onAllNodesWithText(name).assertCountEquals(1)
        composeRule.onNode(hasScrollToIndexAction()).performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, 4f) }

        composeRule.onAllNodesWithText(name).assertCountEquals(2)
        composeRule.onNodeWithContentDescription(string(R.string.course_meta_code, "052537")).assertIsDisplayed()
    }
}
