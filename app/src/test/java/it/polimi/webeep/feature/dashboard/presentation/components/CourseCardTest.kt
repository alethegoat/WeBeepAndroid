package it.polimi.webeep.feature.dashboard.presentation.components

import android.graphics.drawable.ColorDrawable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import coil.Coil
import coil.ImageLoader
import coil.decode.DataSource
import coil.intercept.Interceptor
import coil.request.ErrorResult
import coil.request.ImageRequest
import coil.request.ImageResult
import coil.request.SuccessResult
import coil.transition.CrossfadeTransition
import coil.transition.Transition
import it.polimi.webeep.R
import it.polimi.webeep.core.ui.util.LocalReduceMotion
import it.polimi.webeep.feature.dashboard.presentation.CourseUiModel
import it.polimi.webeep.feature.dashboard.presentation.previewCourses
import it.polimi.webeep.util.assertTextNotCut
import it.polimi.webeep.util.setAppContent
import it.polimi.webeep.util.setAppContentAtFontScale
import it.polimi.webeep.util.string
import java.io.IOException
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
class CourseCardTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val course = previewCourses.first()
    private var photoRequest: ImageRequest? = null
    private var opened = 0

    /** Every photo fails, as without a connection, and the request is kept to be looked at. */
    @Before
    fun failEveryPhoto() = answerPhotos { ErrorResult(drawable = null, request = it, throwable = IOException("offline")) }

    private fun answerPhotos(answer: (ImageRequest) -> ImageResult) {
        val interceptor = Interceptor { chain ->
            photoRequest = chain.request
            answer(chain.request)
        }
        Coil.setImageLoader(
            ImageLoader.Builder(ApplicationProvider.getApplicationContext())
                .components { add(interceptor) }
                .build()
        )
    }

    @After
    fun restoreImageLoader() = Coil.reset()

    private fun show(course: CourseUiModel, reduceMotion: Boolean = false, onFavouriteClick: (() -> Unit)? = null) {
        composeRule.setAppContent {
            CompositionLocalProvider(LocalReduceMotion provides reduceMotion) {
                CourseCard(course = course, onClick = { opened++ }, onFavouriteClick = onFavouriteClick)
            }
        }
    }

    private fun percentage(value: Int) = composeRule.onNodeWithText("$value%", useUnmergedTree = true)

    private val hiddenFromScreenReaders = SemanticsMatcher.keyIsDefined(SemanticsProperties.HideFromAccessibility)

    @Test
    fun `progress is written next to the bar and spoken as one phrase`() {
        show(course.copy(progress = 0.62f))

        percentage(62).assertIsDisplayed().assert(hiddenFromScreenReaders)
        composeRule.onNodeWithContentDescription(string(R.string.course_progress_description, 62), useUnmergedTree = true)
            .assertIsDisplayed()
        // The bar says nothing by itself.
        composeRule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo), useUnmergedTree = true)
            .assertCountEquals(0)
    }

    @Test
    fun `a course that is almost complete is not at 100 percent`() {
        show(course.copy(progress = 0.996f))

        percentage(99).assertIsDisplayed()
    }

    @Test
    fun `a whole percentage survives the rounding of its fraction`() {
        // 53 / 100f * 100f is just under 53.
        show(course.copy(progress = 53 / 100f))

        percentage(53).assertIsDisplayed()
    }

    @Test
    fun `without progress there is no percentage`() {
        show(course.copy(progress = null))

        composeRule.onAllNodes(hasText("%", substring = true), useUnmergedTree = true).assertCountEquals(0)
        composeRule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.ContentDescription), useUnmergedTree = true)
            .assertCountEquals(0)
    }

    @Test
    fun `a photo that fails leaves the initials on screen, unread by screen readers`() {
        show(course.copy(courseImage = "https://example.invalid/cover.png"))
        composeRule.waitUntil { photoRequest != null }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("TI", useUnmergedTree = true).assertIsDisplayed().assert(hiddenFromScreenReaders)
    }

    @Test
    fun `a photo that loads takes the place of the initials`() {
        answerPhotos { SuccessResult(drawable = ColorDrawable(0), request = it, dataSource = DataSource.MEMORY) }

        show(course.copy(courseImage = "https://example.invalid/logo.png"))
        composeRule.waitUntil { photoRequest != null }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("TI", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun `the photo fades in`() {
        show(course.copy(courseImage = "https://example.invalid/cover.png"))
        composeRule.waitUntil { photoRequest != null }

        assertTrue(photoRequest?.transitionFactory is CrossfadeTransition.Factory)
    }

    @Test
    fun `with reduced motion the photo does not fade in`() {
        show(course.copy(courseImage = "https://example.invalid/cover.png"), reduceMotion = true)
        composeRule.waitUntil { photoRequest != null }

        assertEquals(Transition.Factory.NONE, photoRequest?.transitionFactory)
    }

    @Test
    fun `the card is one button that opens the course`() {
        show(course)

        val card = composeRule.onNode(hasClickAction())
        card.assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
        assertEquals(string(R.string.cd_open_course), card.fetchSemanticsNode().config[SemanticsActions.OnClick].label)
        card.performClick()

        assertEquals(1, opened)
    }

    @Test
    fun `the star marks a favourite without opening the course`() {
        var toggled = 0
        show(course.copy(isFavourite = false), onFavouriteClick = { toggled++ })

        composeRule.onNodeWithContentDescription(string(R.string.cd_favourite)).assertIsOff().performClick()

        assertEquals(1, toggled)
        assertEquals(0, opened)
    }

    @Test
    fun `the star of a favourite is on`() {
        show(course.copy(isFavourite = true), onFavouriteClick = {})

        composeRule.onNodeWithContentDescription(string(R.string.cd_favourite)).assertIsOn()
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `with a font twice as large nothing of the course is cut`() {
        composeRule.setAppContentAtFontScale(2f) {
            CourseCard(course = course.copy(progress = 0.62f), onClick = {})
        }

        listOf("052537", "Technologies for Information Systems", "Tanca Letizia · 2025-26", "62%").forEach { text ->
            composeRule.onNodeWithText(text, useUnmergedTree = true).assertTextNotCut()
        }
    }
}
