package it.polimi.webeep.core.network

import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import it.polimi.webeep.core.datastore.TokenProvider
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class TokenInterceptorTest {

    private lateinit var mockWebServer: MockWebServer
    private lateinit var tokenProvider: TokenProvider
    private lateinit var client: OkHttpClient

    @Before
    fun setup() {
        mockWebServer = MockWebServer()
        mockWebServer.start()

        tokenProvider = mockk(relaxed = true)
        every { tokenProvider.getTokenSync() } returns "test-token"

        client = OkHttpClient.Builder()
            // Otherwise OkHttp resends by itself after a dropped connection, which hides how many calls the interceptor made.
            .retryOnConnectionFailure(false)
            .addInterceptor(TokenInterceptor(tokenProvider, mockWebServer.hostName))
            .build()
    }

    @After
    fun teardown() {
        mockWebServer.shutdown()
    }

    private fun formPost(path: String, form: String): Request = Request.Builder()
        .url(mockWebServer.url(path))
        .post(form.toRequestBody("application/x-www-form-urlencoded; charset=UTF-8".toMediaType()))
        .build()

    @Test
    fun `adds wstoken to form body and not to url on moodle rest path`() {
        mockWebServer.enqueue(MockResponse().setResponseCode(200).setBody("""{"sitename":"WeBeep"}"""))

        client.newCall(formPost("/webservice/rest/server.php", "wsfunction=core_webservice_get_site_info"))
            .execute().use { response ->
                assertTrue(response.isSuccessful)
            }

        val recorded = mockWebServer.takeRequest()
        assertNull(recorded.requestUrl?.queryParameter("wstoken"))
        assertEquals(
            "wsfunction=core_webservice_get_site_info&wstoken=test-token",
            recorded.body.readUtf8()
        )
    }

    @Test
    fun `keeps explicit wstoken already present in form body`() {
        mockWebServer.enqueue(MockResponse().setResponseCode(200).setBody("{}"))

        client.newCall(formPost("/webservice/rest/server.php", "wstoken=explicit&wsfunction=f")).execute().close()

        val form = mockWebServer.takeRequest().body.readUtf8()
        assertEquals("wstoken=explicit&wsfunction=f", form)
    }

    @Test
    fun `does not inject wstoken into query of get requests`() {
        mockWebServer.enqueue(MockResponse().setResponseCode(200).setBody("{}"))

        client.newCall(Request.Builder().url(mockWebServer.url("/webservice/rest/server.php")).build())
            .execute().close()

        assertNull(mockWebServer.takeRequest().requestUrl?.queryParameter("wstoken"))
    }

    @Test
    fun `does not inject token for untrusted host`() {
        val untrustedClient = OkHttpClient.Builder()
            .addInterceptor(TokenInterceptor(tokenProvider, "webeep.polimi.it"))
            .build()
        mockWebServer.enqueue(MockResponse().setResponseCode(401))

        untrustedClient.newCall(formPost("/webservice/rest/server.php", "wsfunction=f")).execute().close()

        assertFalse(mockWebServer.takeRequest().body.readUtf8().contains("wstoken"))
        verify(exactly = 0) { tokenProvider.expireSessionSync(any()) }
    }

    @Test
    fun `clears session on 401 from moodle rest`() {
        mockWebServer.enqueue(MockResponse().setResponseCode(401))

        client.newCall(formPost("/webservice/rest/server.php", "wsfunction=f")).execute().close()

        verify(exactly = 1) { tokenProvider.expireSessionSync("test-token") }
    }

    @Test
    fun `does not add wstoken to pluginfile requests`() {
        mockWebServer.enqueue(MockResponse().setResponseCode(200).setBody("pdf"))

        val request = Request.Builder()
            .url(mockWebServer.url("/webservice/pluginfile.php/1/file.pdf"))
            .build()

        client.newCall(request).execute()

        val recorded = mockWebServer.takeRequest()
        assertNull(recorded.requestUrl?.queryParameter("wstoken"))
        verify(exactly = 0) { tokenProvider.expireSessionSync(any()) }
    }

    @Test
    fun `does not clear session on 401 outside moodle rest`() {
        mockWebServer.enqueue(MockResponse().setResponseCode(401))

        val request = Request.Builder()
            .url(mockWebServer.url("/webservice/pluginfile.php/1/file.pdf"))
            .build()

        client.newCall(request).execute().use { response ->
            assertFalse(response.isSuccessful)
            assertEquals(401, response.code)
        }

        verify(exactly = 0) { tokenProvider.expireSessionSync(any()) }
    }

    @Test
    fun `clears session when moodle rest returns invalidtoken in body`() {
        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody("""{"exception":"webservice_access_exception","errorcode":"invalidtoken"}""")
        )

        client.newCall(formPost("/webservice/rest/server.php", "wsfunction=f")).execute().use { response ->
            assertTrue(response.isSuccessful)
        }

        verify(exactly = 1) { tokenProvider.expireSessionSync("test-token") }
    }

    private fun proceededRequest(url: String): Request {
        val sent = io.mockk.slot<Request>()
        val chain = mockk<okhttp3.Interceptor.Chain>()
        val request = Request.Builder()
            .url(url)
            .post("wsfunction=x".toRequestBody("application/x-www-form-urlencoded".toMediaType()))
            .build()
        every { chain.request() } returns request
        every { chain.proceed(capture(sent)) } returns mockk(relaxed = true) { every { code } returns 200 }
        TokenInterceptor(tokenProvider).intercept(chain)
        return sent.captured
    }

    @Test
    fun `never adds wstoken to a cleartext url on the trusted host`() {
        val sent = proceededRequest("http://webeep.polimi.it/webservice/rest/server.php")

        val buffer = okio.Buffer().also { sent.body!!.writeTo(it) }
        assertFalse(buffer.readUtf8().contains("wstoken"))
        verify(exactly = 0) { tokenProvider.getTokenSync() }
    }

    @Test
    fun `adds wstoken to an https url on the trusted host`() {
        val sent = proceededRequest("https://webeep.polimi.it/webservice/rest/server.php")

        val buffer = okio.Buffer().also { sent.body!!.writeTo(it) }
        assertTrue(buffer.readUtf8().contains("wstoken=test-token"))
    }

    private val denied = """{"exception":"webservice_access_exception","errorcode":"accessexception"}"""
    private val rejected = """{"exception":"moodle_exception","errorcode":"invalidtoken"}"""
    private val restPath = "/webservice/rest/server.php"

    private fun call(form: String = "wsfunction=f"): Pair<Int, String> =
        client.newCall(formPost(restPath, form)).execute().use { it.code to it.body.string() }

    private fun assertDenialKept(first: MockResponse, confirmation: MockResponse) {
        mockWebServer.enqueue(first)
        mockWebServer.enqueue(confirmation)

        val (code, body) = call()

        assertEquals(denied, body)
        assertTrue(code == 200 || code == 403)
        assertEquals(2, mockWebServer.requestCount)
        verify(exactly = 0) { tokenProvider.expireSessionSync(any()) }
    }

    @Test
    fun `keeps the session when an accessexception is not confirmed by site info`() {
        assertDenialKept(MockResponse().setBody(denied), MockResponse().setBody("""{"sitename":"WeBeep"}"""))

        mockWebServer.takeRequest()
        val confirmation = mockWebServer.takeRequest()
        assertEquals("POST", confirmation.method)
        assertEquals(restPath, confirmation.path)
        assertEquals(
            "wstoken=test-token&wsfunction=core_webservice_get_site_info&moodlewsrestformat=json",
            confirmation.body.readUtf8()
        )
    }

    @Test
    fun `expires the session when the confirmation answers invalidtoken`() {
        mockWebServer.enqueue(MockResponse().setBody(denied))
        mockWebServer.enqueue(MockResponse().setBody(rejected))

        val (_, body) = call()

        assertEquals(rejected, body)
        assertEquals(2, mockWebServer.requestCount)
        verify(exactly = 1) { tokenProvider.expireSessionSync("test-token") }
    }

    @Test
    fun `expires the session when the confirmation answers 401`() {
        mockWebServer.enqueue(MockResponse().setBody(denied))
        mockWebServer.enqueue(MockResponse().setResponseCode(401))

        val (code, _) = call()

        assertEquals(401, code)
        verify(exactly = 1) { tokenProvider.expireSessionSync("test-token") }
    }

    @Test
    fun `keeps the session and confirms only once when access is denied twice`() {
        assertDenialKept(MockResponse().setBody(denied), MockResponse().setBody(denied))
    }

    @Test
    fun `keeps the session when the connection drops during the confirmation`() {
        assertDenialKept(MockResponse().setBody(denied), MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AFTER_REQUEST))
    }

    @Test
    fun `keeps the session when the confirmation fails with a server error`() {
        assertDenialKept(MockResponse().setBody(denied), MockResponse().setResponseCode(503))
    }

    @Test
    fun `confirms an accessexception sent with 403`() {
        assertDenialKept(MockResponse().setResponseCode(403).setBody(denied), MockResponse().setBody("""{"sitename":"WeBeep"}"""))
    }

    @Test
    fun `expires the session on a single invalidtoken answer`() {
        mockWebServer.enqueue(MockResponse().setBody(rejected))

        call()

        assertEquals(1, mockWebServer.requestCount)
        verify(exactly = 1) { tokenProvider.expireSessionSync("test-token") }
    }

    @Test
    fun `a rejected explicit token never ends the stored session`() {
        mockWebServer.enqueue(MockResponse().setBody(rejected))

        call("wstoken=explicit&wsfunction=f")

        verify(exactly = 1) { tokenProvider.expireSessionSync("explicit") }
        verify(exactly = 0) { tokenProvider.expireSessionSync("test-token") }
    }

    @Test
    fun `passes the sent token url-decoded`() {
        every { tokenProvider.getTokenSync() } returns "a+b/c="
        mockWebServer.enqueue(MockResponse().setBody(denied))
        mockWebServer.enqueue(MockResponse().setBody(rejected))

        call()

        repeat(2) { assertTrue(mockWebServer.takeRequest().body.readUtf8().contains("wstoken=a%2Bb%2Fc%3D")) }
        verify(exactly = 1) { tokenProvider.expireSessionSync("a+b/c=") }
    }

    @Test
    fun `expires nothing when no token was sent`() {
        every { tokenProvider.getTokenSync() } returns null
        mockWebServer.enqueue(MockResponse().setResponseCode(401))
        mockWebServer.enqueue(MockResponse().setBody(denied))

        call()
        call()

        assertEquals(2, mockWebServer.requestCount)
        verify(exactly = 0) { tokenProvider.expireSessionSync(any()) }
    }

    @Test
    fun `ignores a 403 without markers`() {
        mockWebServer.enqueue(MockResponse().setResponseCode(403).setBody("Forbidden"))

        call()

        assertEquals(1, mockWebServer.requestCount)
        verify(exactly = 0) { tokenProvider.expireSessionSync(any()) }
    }

    @Test
    fun `ignores auth markers outside the rest path`() {
        mockWebServer.enqueue(MockResponse().setResponseCode(403).setBody(denied))

        client.newCall(formPost("/other", "wstoken=test-token")).execute().close()

        assertEquals(1, mockWebServer.requestCount)
        verify(exactly = 0) { tokenProvider.expireSessionSync(any()) }
    }
}
