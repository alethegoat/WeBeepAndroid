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
import it.polimi.webeep.feature.fileviewer.data.clampPage
import it.polimi.webeep.feature.fileviewer.domain.LoadedContent
import it.polimi.webeep.feature.fileviewer.domain.MediaSource
import it.polimi.webeep.feature.fileviewer.domain.ViewerFile
import it.polimi.webeep.util.fakes.FakeDownloadRepository
import it.polimi.webeep.util.fakes.FakeReadingPositionRepository
import java.io.File
import java.io.RandomAccessFile
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
    private val positions = FakeReadingPositionRepository()
    private lateinit var viewerCache: File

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
        viewerCache = File(cache, AppDirectories.VIEWER_CACHE)
        loader = FileContentRepositoryImpl(tokenProvider, OkHttpClient(), application, downloads, positions, UnconfinedTestDispatcher())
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
        val noSession =
            FileContentRepositoryImpl(tokenProvider, OkHttpClient(), application, downloads, positions, UnconfinedTestDispatcher())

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
        val expired =
            FileContentRepositoryImpl(tokenProvider, OkHttpClient(), application, downloads, positions, UnconfinedTestDispatcher())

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

    @Test
    fun `every type opens from the downloaded copy with no session and no network`() = runTest {
        coEvery { tokenProvider.getToken() } returns null
        val cases = listOf("photo.png" to "image/png", "clip.mp4" to "video/mp4", "talk.mp3" to "audio/mpeg")
        val saved = cases.map { (name, mime) -> download(file(name, mime), "bytes of $name") to file(name, mime) }
        server.shutdown()

        val states = saved.map { (_, file) -> loader.load(file).toList().last() }

        assertEquals(LoadedContent.Image(saved[0].first), states[0])
        assertEquals(LoadedContent.Media(MediaSource.Local(saved[1].first)), states[1])
        assertEquals(LoadedContent.Media(MediaSource.Local(saved[2].first)), states[2])
        val zip = file("notes.zip", "application/zip")
        val copy = download(zip, "zip")
        assertEquals(LoadedContent.External(copy, "application/zip"), loader.load(zip).toList().last())
        assertEquals(0, server.requestCount)
    }

    @Test
    fun `an image is cached and then reused without network or session`() = runTest {
        server.enqueue(MockResponse().setHeader("Content-Type", "image/png").setBody("pixels"))
        val image = file("photo.png", "image/png")

        val first = loader.load(image).toList().last() as LoadedContent.Image
        coEvery { tokenProvider.getToken() } returns null
        val second = loader.load(image).toList().last()

        assertEquals("pixels", first.file.readText())
        assertEquals(first, second)
        assertEquals(first.file, loader.localCopy(image))
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `media without a copy is streamed and nothing is cached`() = runTest {
        val video = file("lesson.mp4", "video/mp4")

        val last = loader.load(video).toList().last()

        assertEquals(LoadedContent.Media(MediaSource.Remote(video.url)), last)
        assertEquals(0, server.requestCount)
        assertTrue(viewerCache.listFiles().isNullOrEmpty())
    }

    @Test
    fun `discarding the cached copy makes the next load fetch it again`() = runTest {
        server.enqueue(MockResponse().setHeader("Content-Type", "image/png").setBody("broken"))
        server.enqueue(MockResponse().setHeader("Content-Type", "image/png").setBody("fixed"))
        val image = file("photo.png", "image/png")
        loader.load(image).toList()

        loader.discardCached(image)
        val again = loader.load(image).toList().last() as LoadedContent.Image

        assertEquals("fixed", again.file.readText())
        assertEquals(2, server.requestCount)
    }

    @Test
    fun `discarding never removes a download`() = runTest {
        val image = file("photo.png", "image/png")
        val saved = download(image, "mine")

        loader.discardCached(image)

        assertEquals("mine", saved.readText())
    }

    @Test
    fun `asking twice at once for a file makes one request`() = runTest {
        val gate = CountDownLatch(1)
        server.dispatcher = gated(gate)
        val zip = file("archive.zip", "application/zip")

        val page = async { loader.load(zip).toList().last() as LoadedContent.External }
        val share = async { loader.localCopy(zip) }
        runCurrent()
        gate.countDown()

        assertEquals(page.await().file, share.await())
        assertEquals("body 1", share.await().readText())
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `cancelling one of two callers does not break the other`() = runTest {
        val gate = CountDownLatch(1)
        server.dispatcher = gated(gate)
        val zip = file("archive.zip", "application/zip")

        val first = async { loader.localCopy(zip) }
        val second = async { loader.localCopy(zip) }
        runCurrent()
        server.takeRequest()
        first.cancel()
        gate.countDown()

        assertTrue(second.await().readText().startsWith("body"))
        assertTrue(first.isCancelled)
        assertTrue(viewerCache.listFiles()!!.none { it.name.endsWith(".part") })
    }

    @Test
    fun `eviction runs after the download and spares what was used last`() = runTest {
        server.enqueue(MockResponse().setHeader("Content-Type", "application/zip").setBody("a"))
        server.enqueue(MockResponse().setHeader("Content-Type", "application/zip").setBody("d"))
        val old = file("a.zip", "application/zip")
        val first = loader.localCopy(old)
        first.setLastModified(1_000L)
        val unused = sparse("unused", megabytes = 50, modified = 2_000L)
        val other = sparse("other", megabytes = 40, modified = 3_000L)

        loader.localCopy(old)
        val added = loader.localCopy(file("d.zip", "application/zip"))

        assertFalse(unused.exists())
        assertTrue(first.exists() && other.exists() && added.exists())
    }

    @Test
    fun `a failed download evicts nothing`() = runTest {
        server.enqueue(MockResponse().setResponseCode(500))
        viewerCache.mkdirs()
        val big = sparse("big", megabytes = 90, modified = 1_000L)

        val last = loader.load(file("notes.txt", "text/plain")).toList().last()

        assertTrue(last is LoadedContent.Failed)
        assertTrue(big.exists())
    }

    @Test
    fun `old partial files are removed after a download`() = runTest {
        server.enqueue(MockResponse().setHeader("Content-Type", "application/zip").setBody("a"))
        viewerCache.mkdirs()
        val abandoned = sparse("gone.zip.part", megabytes = 1, modified = 1_000L)
        val running = sparse("busy.zip.part", megabytes = 1, modified = System.currentTimeMillis())

        loader.localCopy(file("a.zip", "application/zip"))

        assertFalse(abandoned.exists())
        assertTrue(running.exists())
    }

    @Test
    fun `the saved page is kept inside the document`() {
        assertEquals(0, clampPage(null, 10))
        assertEquals(4, clampPage(4, 10))
        assertEquals(2, clampPage(7, 3))
        assertEquals(0, clampPage(7, 0))
    }

    private fun download(file: ViewerFile, content: String): File = tmp.newFile("saved-${file.title}").apply {
        writeText(content)
        downloads.files[DownloadableFile.of(file.url, file.title).key] = this
    }

    /** Holds every answer until [gate] opens, so that callers overlap. */
    private fun gated(gate: CountDownLatch) = object : Dispatcher() {
        private val served = AtomicInteger()

        override fun dispatch(request: RecordedRequest): MockResponse {
            val number = served.incrementAndGet()
            gate.await(10, TimeUnit.SECONDS)
            return MockResponse().setHeader("Content-Type", "application/zip").setBody("body $number")
        }
    }

    private fun sparse(name: String, megabytes: Int, modified: Long): File = File(viewerCache, name).apply {
        RandomAccessFile(this, "rw").use { it.setLength(megabytes * 1024L * 1024L) }
        setLastModified(modified)
    }
}
