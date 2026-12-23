package it.polimi.webeep.feature.download.data

import android.app.Application
import android.system.ErrnoException
import android.system.OsConstants
import it.polimi.webeep.core.datastore.TokenProvider
import it.polimi.webeep.core.network.PluginFileAuthInterceptor
import it.polimi.webeep.feature.download.domain.model.DownloadableFile
import java.io.File
import java.io.IOException
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.SocketEffect
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private const val TOKEN = "secret-token"
private const val CONTENT = "0123456789abcdefghij"

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class FileDownloaderTest {

    private val env = DownloadTestEnvironment()
    private val storage = env.storage()
    private val server = MockWebServer()
    private val percents = CopyOnWriteArrayList<Int?>()
    private lateinit var downloader: FileDownloader
    private lateinit var file: DownloadableFile

    @Before
    fun setup() {
        server.start()
        val tokens = io.mockk.mockk<TokenProvider> { io.mockk.every { getTokenSync() } returns TOKEN }
        val client = OkHttpClient.Builder()
            .addInterceptor(PluginFileAuthInterceptor(tokens, trustedHost = server.hostName))
            .build()
        downloader = FileDownloader(client, Dispatchers.IO)
        file = DownloadableFile.of(server.url("/webservice/pluginfile.php/1/notes.pdf?token=old").toString(), "notes.pdf")
    }

    @After
    fun tearDown() {
        server.close()
        env.close()
    }

    private fun response(body: String = CONTENT, code: Int = 200, etag: String? = "\"v1\"", range: String? = null) = MockResponse.Builder()
        .code(code)
        .addHeader("Content-Type", "application/pdf")
        .apply {
            if (etag != null) addHeader("ETag", etag)
            if (range != null) addHeader("Content-Range", range)
        }
        .body(body)

    /** A response whose connection drops half way through the body. */
    private fun cut(etag: String? = "\"v1\"") = response(etag = etag)
        .onResponseBody(SocketEffect.ShutdownConnection)
        .build()

    private fun download(partial: PartialFile): TransferResult = runBlocking { downloader.download(partial) { percents += it } }

    private fun open() = runBlocking { storage.open(file)!! }

    private fun partial() = File(env.directory, "${file.localName}.part")

    private fun etagFile() = File(env.directory, "${file.localName}.part.etag")

    private fun request() = server.takeRequest(1, TimeUnit.SECONDS)!!

    /** Leaves a partial file of [CONTENT] with the validator "v1", and returns its length. */
    private fun interrupt(): Int {
        server.enqueue(cut())
        assertEquals(TransferResult.Interrupted(resumable = true), download(open()))
        request()
        val length = partial().length().toInt()
        assertTrue(length in 1 until CONTENT.length)
        return length
    }

    @Test
    fun `the whole file is written with its progress`() {
        server.enqueue(response().build())

        assertEquals(TransferResult.Complete, download(open()))

        assertEquals(CONTENT, partial().readText())
        assertEquals("\"v1\"", etagFile().readText())
        assertNull(percents.first())
        assertEquals(99, percents.last())
        val request = request()
        assertEquals("identity", request.headers["Accept-Encoding"])
        assertNull(request.headers["Range"])
    }

    @Test
    fun `a cut transfer resumes from where it stopped`() {
        val length = interrupt()
        val rest = CONTENT.substring(length)
        server.enqueue(response(rest, code = 206, range = "bytes $length-${CONTENT.length - 1}/${CONTENT.length}").build())

        assertEquals(TransferResult.Complete, download(open()))

        assertEquals(CONTENT, partial().readText())
        val request = request()
        assertEquals("bytes=$length-", request.headers["Range"])
        assertEquals("\"v1\"", request.headers["If-Range"])
    }

    @Test
    fun `a range of another version restarts from zero`() {
        val length = interrupt()
        server.enqueue(
            response("WRONG", code = 206, etag = "\"v2\"", range = "bytes $length-${CONTENT.length - 1}/${CONTENT.length}").build()
        )
        server.enqueue(response("new content", etag = "\"v2\"").build())

        assertEquals(TransferResult.Complete, download(open()))

        assertEquals("new content", partial().readText())
        assertEquals("\"v2\"", etagFile().readText())
        request()
        assertNull(request().headers["Range"])
    }

    @Test
    fun `a range from another offset restarts from zero`() {
        interrupt()
        server.enqueue(response("WRONG", code = 206, range = "bytes 0-4/${CONTENT.length}").build())
        server.enqueue(response().build())

        assertEquals(TransferResult.Complete, download(open()))

        assertEquals(CONTENT, partial().readText())
    }

    @Test
    fun `a whole file sent to a range request overwrites the partial`() {
        interrupt()
        server.enqueue(response("replaced", etag = "\"v2\"").build())

        assertEquals(TransferResult.Complete, download(open()))

        assertEquals("replaced", partial().readText())
        assertEquals("\"v2\"", etagFile().readText())
        assertEquals(2, server.requestCount)
    }

    @Test
    fun `without a strong validator there is no range request`() {
        listOf("W/\"v1\"", null).forEach { etag ->
            server.enqueue(cut(etag))
            assertEquals(TransferResult.Interrupted(resumable = false), download(open()))
            assertFalse(etagFile().exists())
            server.enqueue(response().build())

            assertEquals(TransferResult.Complete, download(open()))

            request()
            assertNull(request().headers["Range"])
            assertEquals(CONTENT, partial().readText())
            runBlocking { storage.discard(file.localName) }
        }
    }

    @Test
    fun `a range that cannot be satisfied restarts from zero`() {
        interrupt()
        server.enqueue(MockResponse.Builder().code(416).build())
        server.enqueue(response().build())

        assertEquals(TransferResult.Complete, download(open()))

        assertEquals(CONTENT, partial().readText())
    }

    @Test
    fun `a refused file leaves nothing on disk`() {
        interrupt()
        server.enqueue(MockResponse.Builder().code(403).build())

        assertEquals(TransferResult.Rejected(), download(open()))

        assertTrue(env.names().isEmpty())
    }

    @Test
    fun `a login page leaves nothing on disk`() {
        server.enqueue(
            MockResponse.Builder().addHeader("Content-Type", "text/html").body("<form id=\"login\"></form>").build()
        )

        assertEquals(TransferResult.Rejected(), download(open()))

        assertTrue(env.names().isEmpty())
    }

    @Test
    fun `a server error keeps the partial file`() {
        val length = interrupt()
        server.enqueue(MockResponse.Builder().code(503).build())

        assertEquals(TransferResult.Interrupted(resumable = true), download(open()))

        assertEquals(length.toLong(), partial().length())
        assertTrue(etagFile().exists())
    }

    @Test
    fun `a file larger than the free space is rejected`() {
        env.freeSpace = 1L
        server.enqueue(response().build())

        assertEquals(TransferResult.Rejected(outOfSpace = true), download(open()))

        assertTrue(env.names().isEmpty())
    }

    @Test
    fun `a cancelled transfer keeps the partial file`() = runBlocking {
        server.enqueue(response().throttleBody(4, 1, TimeUnit.SECONDS).build())
        val started = CompletableDeferred<Unit>()
        val partial = storage.open(file)!!

        val job = launch(Dispatchers.Default) {
            downloader.download(partial) { if (it != null) started.complete(Unit) }
        }
        started.await()
        job.cancelAndJoin()

        assertTrue(job.isCancelled)
        assertTrue(partial().length() > 0)
    }

    @Test
    fun `only the request on the wire carries the token`() {
        val length = interrupt()
        assertFalse(TOKEN in etagFile().readText())
        assertFalse(TOKEN in partial().readText())
        assertFalse("token" in file.url)
        server.enqueue(response(CONTENT.substring(length), code = 206, range = "bytes $length-19/20").build())
        download(open())

        assertEquals(TOKEN, request().url.queryParameter("token"))
    }

    @Test
    fun `a full disk is recognised`() {
        val full = IOException("write failed", ErrnoException("write", OsConstants.ENOSPC))

        assertTrue(FileDownloader.isOutOfSpace(full))
        assertFalse(FileDownloader.isOutOfSpace(IOException("reset")))
    }
}
