package it.polimi.webeep.core.network

import it.polimi.webeep.core.datastore.TokenProvider
import java.io.IOException
import java.net.HttpURLConnection
import javax.inject.Inject
import okhttp3.Interceptor
import okhttp3.Response

/**
 * Appends Moodle pluginfile `token=` on webeep.polimi.it file requests.
 * Does not clear the session on HTTP errors.
 *
 * Moodle can answer a missing or rejected token with a JSON error and status 200. It is turned into a 403 here, for every
 * user of the client: the image cache and the file stores keep any successful answer, and would show it as a broken file for good.
 */
class PluginFileAuthInterceptor @Inject constructor(private val tokenProvider: TokenProvider) : Interceptor {

    constructor(
        tokenProvider: TokenProvider,
        trustedHost: String,
        requireHttps: Boolean = false
    ) : this(tokenProvider) {
        this.trustedHost = trustedHost
        this.requireHttps = requireHttps
    }

    private var trustedHost: String = MoodleFileUrlBuilder.TRUSTED_HOST

    /** Defence in depth next to the network security config: the token is never added over cleartext. Tests relax it for MockWebServer. */
    private var requireHttps: Boolean = true

    override fun intercept(chain: Interceptor.Chain): Response {
        var request = chain.request()
        val url = request.url
        val isPluginFile = (url.isHttps || !requireHttps) &&
            url.host.equals(trustedHost, ignoreCase = true) &&
            MoodleFileUrlBuilder.isPluginFilePath(url.encodedPath)

        if (isPluginFile &&
            url.queryParameter("token") == null &&
            url.queryParameter("wstoken") == null
        ) {
            val token = tokenProvider.getTokenSync()
            if (token != null) {
                request = request.newBuilder()
                    .url(url.newBuilder().addQueryParameter("token", token).build())
                    .build()
            }
        }

        val response = chain.proceed(request)
        return if (isPluginFile && isMoodleError(response)) {
            response.newBuilder().code(HttpURLConnection.HTTP_FORBIDDEN).build()
        } else {
            response
        }
    }

    // An unreadable body counts as "no error": the caller will meet the same failure when it reads it.
    private fun isMoodleError(response: Response): Boolean {
        val isJson = response.header("Content-Type").orEmpty().startsWith(JSON_TYPE, ignoreCase = true)
        if (!response.isSuccessful || !isJson) return false
        val preview = try {
            response.peekBody(ERROR_PEEK_BYTES).string()
        } catch (_: IOException) {
            return false
        }
        return preview.trimStart().startsWith("{") && ERROR_FIELDS.all { it in preview }
    }

    /** What identifies a Moodle error in place of a file. */
    private companion object {
        const val JSON_TYPE = "application/json"
        const val ERROR_PEEK_BYTES = 4_096L
        val ERROR_FIELDS = listOf("\"error\":", "\"errorcode\":")
    }
}
