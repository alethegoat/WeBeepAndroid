package it.polimi.webeep.core.network

import java.io.IOException
import java.net.ProtocolException
import java.security.cert.CertificateException
import javax.net.ssl.SSLHandshakeException
import javax.net.ssl.SSLPeerUnverifiedException
import kotlin.random.Random
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class RetryInterceptorTest {

    private lateinit var mockWebServer: MockWebServer

    @Before
    fun setup() {
        mockWebServer = MockWebServer()
        mockWebServer.start()
    }

    @After
    fun teardown() {
        mockWebServer.shutdown()
    }

    private fun client(vararg extra: Interceptor): OkHttpClient {
        val builder = OkHttpClient.Builder()
            .retryOnConnectionFailure(false)
            .addInterceptor(RetryInterceptor(maxRetries = 3, initialDelayMs = 1L))
        extra.forEach { builder.addInterceptor(it) }
        return builder.build()
    }

    private fun get(): Request = Request.Builder().url(mockWebServer.url("/test")).build()

    private fun post(readOnly: Boolean): Request {
        val builder = Request.Builder()
            .url(mockWebServer.url("/webservice/rest/server.php"))
            .post("wsfunction=f".toRequestBody("application/x-www-form-urlencoded".toMediaType()))
        if (readOnly) builder.header(MoodleApiServiceImpl.READ_ONLY_WS_HEADER, "1")
        return builder.build()
    }

    @Test
    fun `throws IOException instead of returning closed response after 503 and disconnects`() {
        mockWebServer.enqueue(MockResponse().setResponseCode(503).setHeader("Connection", "close"))
        mockWebServer.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START))
        mockWebServer.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START))

        assertThrows(IOException::class.java) {
            client().newCall(get()).execute().close()
        }
    }

    @Test
    fun `returns last open 5xx response after max retries`() {
        repeat(3) { mockWebServer.enqueue(MockResponse().setResponseCode(503).setBody("busy")) }

        client().newCall(get()).execute().use { response ->
            assertEquals(503, response.code)
            assertEquals("busy", response.body!!.string())
        }
        assertEquals(3, mockWebServer.requestCount)
    }

    @Test
    fun `succeeds after transient 5xx`() {
        mockWebServer.enqueue(MockResponse().setResponseCode(500))
        mockWebServer.enqueue(MockResponse().setResponseCode(200).setBody("ok"))

        client().newCall(get()).execute().use { response ->
            assertEquals(200, response.code)
            assertEquals("ok", response.body!!.string())
        }
        assertEquals(2, mockWebServer.requestCount)
    }

    @Test
    fun `does not retry unmarked post`() {
        mockWebServer.enqueue(MockResponse().setResponseCode(503))
        mockWebServer.enqueue(MockResponse().setResponseCode(200))

        client().newCall(post(readOnly = false)).execute().use { response ->
            assertEquals(503, response.code)
        }
        assertEquals(1, mockWebServer.requestCount)
    }

    @Test
    fun `retries marked read-only post and strips internal header`() {
        mockWebServer.enqueue(MockResponse().setResponseCode(503))
        mockWebServer.enqueue(MockResponse().setResponseCode(200))

        client().newCall(post(readOnly = true)).execute().use { response ->
            assertEquals(200, response.code)
        }
        assertEquals(2, mockWebServer.requestCount)
        repeat(2) {
            val recorded = mockWebServer.takeRequest()
            assertNull(recorded.getHeader(MoodleApiServiceImpl.READ_ONLY_WS_HEADER))
            assertEquals("wsfunction=f", recorded.body.readUtf8())
        }
    }

    @Test
    fun `stops retrying when call is canceled`() {
        mockWebServer.enqueue(MockResponse().setResponseCode(503))
        mockWebServer.enqueue(MockResponse().setResponseCode(200))
        val cancelAfterFirstAttempt = Interceptor { chain ->
            val response = chain.proceed(chain.request())
            chain.call().cancel()
            response
        }

        assertThrows(IOException::class.java) {
            client(cancelAfterFirstAttempt).newCall(get()).execute().close()
        }
        assertEquals(1, mockWebServer.requestCount)
    }

    private val delays = mutableListOf<Long>()

    private fun recordingClient(clock: () -> Long = { 0L }, random: Random = Random(1), vararg extra: Interceptor): OkHttpClient {
        val retry = RetryInterceptor(
            maxRetries = 3,
            initialDelayMs = 1000L,
            sleeper = { delays += it },
            random = random,
            clock = clock
        )
        val builder = OkHttpClient.Builder().retryOnConnectionFailure(false).addInterceptor(retry)
        extra.forEach { builder.addInterceptor(it) }
        return builder.build()
    }

    private fun tooManyRequests(retryAfter: String? = null): MockResponse {
        val response = MockResponse().setResponseCode(429)
        if (retryAfter != null) response.setHeader("Retry-After", retryAfter)
        return response
    }

    private fun executeCode(client: OkHttpClient): Int = client.newCall(get()).execute().use { it.code }

    @Test
    fun `retries 429`() {
        mockWebServer.enqueue(tooManyRequests())
        mockWebServer.enqueue(MockResponse())

        assertEquals(200, executeCode(recordingClient()))
        assertEquals(2, mockWebServer.requestCount)
    }

    @Test
    fun `waits as long as Retry-After asks in seconds`() {
        mockWebServer.enqueue(tooManyRequests("2"))
        mockWebServer.enqueue(MockResponse())

        assertEquals(200, executeCode(recordingClient()))
        assertEquals(listOf(2000L), delays)
    }

    @Test
    fun `returns at once when Retry-After is longer than the limit`() {
        mockWebServer.enqueue(tooManyRequests("60"))

        assertEquals(429, executeCode(recordingClient()))
        assertEquals(1, mockWebServer.requestCount)
        assertTrue(delays.isEmpty())
    }

    @Test
    fun `waits until the HTTP date in Retry-After`() {
        val now = 1_700_000_000_000L // Tue, 14 Nov 2023 22:13:20 GMT
        mockWebServer.enqueue(tooManyRequests("Tue, 14 Nov 2023 22:13:25 GMT"))
        mockWebServer.enqueue(MockResponse())

        assertEquals(200, executeCode(recordingClient(clock = { now })))
        assertEquals(listOf(5000L), delays)
    }

    @Test
    fun `backs off with jitter inside the bounds of each attempt`() {
        repeat(20) { seed ->
            delays.clear()
            repeat(3) { mockWebServer.enqueue(MockResponse().setResponseCode(503)) }

            assertEquals(503, executeCode(recordingClient(random = Random(seed))))

            assertEquals(2, delays.size)
            assertTrue(delays[0] in 500L..1000L)
            assertTrue(delays[1] in 1000L..2000L)
        }
    }

    @Test
    fun `ignores a negative or unreadable Retry-After`() {
        mockWebServer.enqueue(tooManyRequests("-5"))
        mockWebServer.enqueue(tooManyRequests("soon"))
        mockWebServer.enqueue(MockResponse())

        assertEquals(200, executeCode(recordingClient()))
        assertTrue(delays[0] in 500L..1000L)
        assertTrue(delays[1] in 1000L..2000L)
    }

    @Test
    fun `does not retry failures that cannot heal`() {
        val certificate = SSLHandshakeException("bad certificate").apply { initCause(CertificateException()) }
        listOf(certificate, SSLPeerUnverifiedException("wrong host"), ProtocolException("bad status")).forEach { failure ->
            var attempts = 0
            val failing = Interceptor {
                attempts++
                throw failure
            }

            val thrown = assertThrows(IOException::class.java) { executeCode(recordingClient(extra = arrayOf(failing))) }

            assertSame(failure, thrown)
            assertEquals(1, attempts)
        }
        assertTrue(delays.isEmpty())
    }

    @Test
    fun `a call canceled during the first attempt does not sleep`() {
        mockWebServer.enqueue(MockResponse().setResponseCode(503))
        val cancelAfterAttempt = Interceptor { chain ->
            chain.proceed(chain.request()).also { chain.call().cancel() }
        }

        assertThrows(IOException::class.java) { executeCode(recordingClient(extra = arrayOf(cancelAfterAttempt))) }

        assertTrue(delays.isEmpty())
    }
}
