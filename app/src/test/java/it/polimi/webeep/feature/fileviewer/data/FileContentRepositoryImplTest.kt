package it.polimi.webeep.feature.fileviewer.data

import android.app.Application
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import it.polimi.webeep.core.common.AppDirectories
import it.polimi.webeep.core.common.DataError
import it.polimi.webeep.core.common.FileUtils
import it.polimi.webeep.core.common.MoodleException
import it.polimi.webeep.core.datastore.TokenProvider
import it.polimi.webeep.feature.download.domain.model.DownloadableFile
import it.polimi.webeep.feature.fileviewer.data.FileContentRepositoryImpl
import it.polimi.webeep.feature.fileviewer.domain.LoadedContent
import it.polimi.webeep.feature.fileviewer.domain.ViewerFile
import it.polimi.webeep.util.fakes.FakeDownloadRepository
import java.io.File
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class FileContentRepositoryImplTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private lateinit var server: MockWebServer
    private lateinit var loader: FileContentRepositoryImpl
    private lateinit var filesDir: File
    private val tokenProvider = mockk<TokenProvider>()
    private val downloads = FakeDownloadRepository()

    @Before
    fun setup() {
        server = MockWebServer()
        server.start()
        coEvery { tokenProvider.getToken() } returns "token"
        val application = mockk<Application>()
        filesDir = tmp.newFolder("files")
        val cache = tmp.newFolder("cache")
        every { application.filesDir } returns filesDir
        every { application.cacheDir } returns cache
        loader = FileContentRepositoryImpl(tokenProvider, OkHttpClient(), application, downloads, UnconfinedTestDispatcher())
    }

    @After
    fun teardown() {
        server.shutdown()
    }

    @Test
    fun `emits growing progress then the parsed content`() = runTest {
        val text = "x".repeat(200 * 1024)
        server.enqueue(MockResponse().setHeader("Content-Type", "text/plain").setBody(text))

        val states = loader.load(file("notes.txt", "text/plain")).toList()

        val progress = states.filterIsInstance<LoadedContent.Downloading>()
        assertTrue("expected several progress updates", progress.size > 3)
        assertEquals(text.length.toLong(), progress.last().bytesRead)
        assertEquals(text.length.toLong(), progress.last().totalBytes)
        assertTrue(progress.zipWithNext().all { (a, b) -> b.bytesRead >= a.bytesRead })
        val code = states.last() as LoadedContent.Code
        assertEquals(text, code.content)
        assertTrue(code.file.parentFile!!.listFiles()!!.none { it.name.endsWith(".part") })
    }

    @Test
    fun `second load reuses the cached copy without network`() = runTest {
        server.enqueue(MockResponse().setHeader("Content-Type", "application/zip").setBody(Buffer().write(ByteArray(1024))))
        val file = file("archive.zip", "application/zip")

        val first = loader.load(file).toList().last() as LoadedContent.External
        val second = loader.load(file).toList().last() as LoadedContent.External

        assertEquals(first.file, second.file)
        assertEquals("application/zip", second.mimeType)
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `http errors become an error state`() = runTest {
        server.enqueue(MockResponse().setResponseCode(500))

        val last = loader.load(file("notes.txt", "text/plain")).toList().last()

        assertTrue(last is LoadedContent.Failed)
    }

    @Test
    fun `missing session becomes the session expired message`() = runTest {
        val tokenProvider = mockk<TokenProvider>()
        coEvery { tokenProvider.getToken() } returns null
        val application = mockk<Application>()
        every { application.filesDir } returns tmp.newFolder("files2")
        every { application.cacheDir } returns tmp.newFolder("cache2")
        val noSession = FileContentRepositoryImpl(tokenProvider, OkHttpClient(), application, downloads, UnconfinedTestDispatcher())

        val last = noSession.load(file("notes.txt", "text/plain")).toList().last()

        assertEquals(LoadedContent.Failed(DataError.Unauthorized), last)
        assertEquals(0, server.requestCount)
    }

    @Test
    fun `without a session a downloaded or cached file still opens`() = runTest {
        server.enqueue(MockResponse().setHeader("Content-Type", "text/plain").setBody("cached"))
        val cached = file("cached.txt", "text/plain")
        loader.load(cached).toList()
        val downloaded = file("downloaded.txt", "text/plain")
        File(filesDir, AppDirectories.DOWNLOADS).apply { mkdirs() }
            .resolve(FileUtils.buildLocalFileName(downloaded.title, downloaded.url))
            .writeText("downloaded")
        coEvery { tokenProvider.getToken() } returns null

        assertEquals("cached", (loader.load(cached).toList().last() as LoadedContent.Code).content)
        assertEquals("downloaded", (loader.load(downloaded).toList().last() as LoadedContent.Code).content)
        assertEquals("downloaded", loader.localCopy(downloaded).readText())
        assertEquals("Only the first load used the network", 1, server.requestCount)
    }

    @Test
    fun `a current copy opens without network even when it was saved under another name`() = runTest {
        val file = file("notes.txt", "text/plain")
        val saved = tmp.newFile("notes-of-an-older-revision.txt").apply { writeText("saved") }
        downloads.files[DownloadableFile.of(file.url, file.title).key] = saved

        assertEquals("saved", (loader.load(file).toList().last() as LoadedContent.Code).content)
        assertEquals(0, server.requestCount)
    }

    @Test
    fun `without a session media that needs the network becomes the session expired message`() = runTest {
        coEvery { tokenProvider.getToken() } returns null

        listOf(file("photo.png", "image/png"), file("lesson.mp4", "video/mp4")).forEach { file ->
            assertEquals(LoadedContent.Failed(DataError.Unauthorized), loader.load(file).toList().last())
        }
    }

    @Test
    fun `expired token reported by moodle becomes the session expired message`() = runTest {
        val tokenProvider = mockk<TokenProvider>()
        coEvery { tokenProvider.getToken() } throws MoodleException("invalidtoken", "Invalid token")
        val application = mockk<Application>()
        every { application.filesDir } returns tmp.newFolder("files3")
        every { application.cacheDir } returns tmp.newFolder("cache3")
        val expired = FileContentRepositoryImpl(tokenProvider, OkHttpClient(), application, downloads, UnconfinedTestDispatcher())

        val last = expired.load(file("notes.txt", "text/plain")).toList().last()

        assertEquals(LoadedContent.Failed(DataError.Unauthorized), last)
    }

    @Test
    fun `network failures are reported as network errors`() = runTest {
        server.shutdown()

        val last = loader.load(file("notes.txt", "text/plain")).toList().last()

        assertEquals(LoadedContent.Failed(DataError.Network), last)
    }

    private fun file(name: String, mime: String) = ViewerFile(
        url = server.url("/pluginfile.php/1/$name").toString(),
        title = name,
        mimeType = mime
    )
}
