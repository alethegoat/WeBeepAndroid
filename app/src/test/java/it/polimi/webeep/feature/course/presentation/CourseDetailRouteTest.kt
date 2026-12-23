package it.polimi.webeep.feature.course.presentation

import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.core.content.FileProvider
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import it.polimi.webeep.R
import it.polimi.webeep.core.common.CachedList
import it.polimi.webeep.core.common.ConnectivityObserver
import it.polimi.webeep.core.common.RefreshState
import it.polimi.webeep.feature.course.domain.CourseRepository
import it.polimi.webeep.feature.course.domain.GetCourseContentsUseCase
import it.polimi.webeep.feature.course.domain.model.FileResource
import it.polimi.webeep.feature.course.domain.model.Module
import it.polimi.webeep.feature.course.domain.model.Section
import it.polimi.webeep.feature.download.domain.model.DownloadSnapshot
import it.polimi.webeep.feature.download.domain.model.DownloadableFile
import it.polimi.webeep.feature.download.domain.model.DownloadedCopy
import it.polimi.webeep.util.fakes.FakeCourseNewsRepository
import it.polimi.webeep.util.fakes.FakeDownloadRepository
import it.polimi.webeep.util.setAppContent
import it.polimi.webeep.util.string
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

private const val ZIP_URL = "https://webeep.polimi.it/webservice/pluginfile.php/1/code.zip"

@RunWith(AndroidJUnit4::class)
class CourseDetailRouteTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context = RuntimeEnvironment.getApplication()
    private val downloadRepository = FakeDownloadRepository()

    /** FileProvider remembers the directories of the first caller, and Robolectric gives every test new ones. */
    @Before
    fun forgetProviderPaths() {
        val cache = FileProvider::class.java.getDeclaredField("sCache").apply { isAccessible = true }
        (cache.get(null) as MutableMap<*, *>).clear()
    }

    /** The route over a course with one downloaded archive. */
    private fun showDownloadedArchive() {
        val resource = FileResource("code.zip", "/", ZIP_URL, fileSize = 3L, mimeType = "application/zip", timeModified = null)
        val module = Module(10, "Code", "resource", iconUrl = null, description = null, url = null, files = listOf(resource))
        val download = DownloadableFile.of(ZIP_URL, "code.zip", sizeBytes = 3L)
        downloadRepository.files[download.key] = File(context.cacheDir, "viewer/code.zip").apply {
            parentFile?.mkdirs()
            writeText("zip")
        }
        downloadRepository.snapshot.value =
            DownloadSnapshot(copies = mapOf(download.key to DownloadedCopy(download.key, download.localName, 3L, null)))

        val contents = mockk<GetCourseContentsUseCase>()
        every { contents(5) } returns flowOf(CachedList(listOf(Section(1, "General", null, 0, listOf(module))), RefreshState.Done))
        val courses = mockk<CourseRepository>()
        coEvery { courses.getCourseSummary(5) } returns null
        every { courses.getLastSync(5) } returns flowOf(null)
        val viewModel = CourseDetailViewModel(
            contents,
            downloadRepository,
            courses,
            FakeCourseNewsRepository(),
            object : ConnectivityObserver {
                override val isOnline = flowOf(true)
            },
            { "it" },
            SavedStateHandle(mapOf("courseId" to 5)),
            Dispatchers.Unconfined,
            Dispatchers.Unconfined
        )
        composeRule.setAppContent { CourseDetailRoute(onOpenViewer = {}, onBackClick = {}, viewModel = viewModel) }
        composeRule.onNodeWithContentDescription(string(R.string.cd_open_file)).performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun `a downloaded file that no app can open is explained`() {
        showDownloadedArchive()

        composeRule.onNodeWithText(string(R.string.file_viewer_no_app)).assertIsDisplayed()
        assertEquals(null, shadowOf(context).nextStartedActivity)
    }

    @Test
    fun `a downloaded file is handed to the chooser when some app takes it`() {
        val component = ComponentName("com.example.zip", "com.example.zip.OpenActivity")
        val packages = shadowOf(context.packageManager)
        packages.addActivityIfNotPresent(component)
        packages.addIntentFilterForActivity(
            component,
            IntentFilter(Intent.ACTION_VIEW).apply {
                addCategory(Intent.CATEGORY_DEFAULT)
                addDataScheme("content")
                addDataType("application/zip")
            }
        )

        showDownloadedArchive()

        composeRule.onNodeWithText(string(R.string.file_viewer_no_app)).assertDoesNotExist()
        assertEquals(Intent.ACTION_CHOOSER, shadowOf(context).nextStartedActivity?.action)
    }
}
