package it.polimi.webeep.core.network

import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.defaultRequest
import io.mockk.every
import io.mockk.mockk
import it.polimi.webeep.core.common.runCatchingCancellable
import it.polimi.webeep.core.datastore.TokenProvider
import java.io.File
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.Cache
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Moodle, played by `localhost`, redirects to another host, played by `127.0.0.1`: the token must stay behind. */
class TokenRedirectTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private val moodle = MockWebServer()
    private val other = MockWebServer()
    private lateinit var cache: Cache
    private lateinit var client: OkHttpClient

    @Before
    fun setup() {
        moodle.start()
        other.start()
        cache = Cache(tmp.newFolder("http"), 1_000_000L)
        val tokens = mockk<TokenProvider>(relaxed = true) { every { getTokenSync() } returns TOKEN }
        // The interceptors that deal with the token, in the order of NetworkModule.
        client = OkHttpClient.Builder()
            .cache(cache)
            .addInterceptor(PluginFileAuthInterceptor(tokens, trustedHost = moodle.hostName))
            .addInterceptor(TokenInterceptor(tokens, trustedHost = moodle.hostName))
            .addNetworkInterceptor(NoStoreAuthCacheInterceptor())
            .build()
    }

    @After
    fun tearDown() {
        cache.close()
        moodle.close()
        other.close()
    }

    @Test
    fun `a redirected file reaches the other host without the token, and the cache never sees it`() {
        REDIRECTS.forEach { code ->
            // One path each: the other host's answer has no token and may be cached, so it would not be asked twice.
            val path = "/webservice/pluginfile.php/$code/a.pdf"
            enqueueRedirect(code, path)

            client.newCall(Request.Builder().url(moodle.url(path)).build()).execute().use { it.body.string() }

            assertEquals("$code", TOKEN, moodle.takeRequest().url.queryParameter("token"))
            val forwarded = other.takeRequest(1, TimeUnit.SECONDS)!!
            assertFalse("$code", TOKEN in "${forwarded.requestLine} ${forwarded.headers}")
        }
        cache.flush()
        val cached = cache.directory.walkTopDown().filter(File::isFile).joinToString { it.readBytes().toString(Charsets.ISO_8859_1) }
        assertFalse(TOKEN in cached)
    }

    @Test
    fun `a redirected REST call is not followed`() = runBlocking {
        val http = HttpClient(OkHttp) {
            engine { preconfigured = client }
            defaultRequest { url(moodle.url("/").toString()) }
        }
        val api = MoodleApiServiceImpl(http)

        REDIRECTS.forEach { code ->
            enqueueRedirect(code, "/webservice/rest/server.php")
            runCatchingCancellable { api.getSiteInfo(wsToken = TOKEN) }
        }

        http.close()
        assertEquals(REDIRECTS.size, moodle.requestCount)
        assertEquals(0, other.requestCount)
    }

    private fun enqueueRedirect(code: Int, path: String) {
        moodle.enqueue(cacheable(code).addHeader("Location", "http://127.0.0.1:${other.port}$path").build())
        other.enqueue(cacheable(200).addHeader("Content-Type", "application/pdf").body("data").build())
    }

    private fun cacheable(code: Int) = MockResponse.Builder().code(code).addHeader("Cache-Control", "max-age=3600")

    private companion object {
        const val TOKEN = "SECRETTOKEN"
        val REDIRECTS = listOf(301, 302, 303, 307, 308)
    }
}
