package it.polimi.webeep.core.network

import it.polimi.webeep.core.datastore.TokenProvider
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URLDecoder
import java.net.URLEncoder
import javax.inject.Inject
import okhttp3.Interceptor
import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer

/**
 * Injects wstoken into the POST form body (never the URL) and handles Moodle
 * auth errors only for REST API calls on the trusted host.
 * File/image requests must not log the user out on 403.
 *
 * Only the token actually sent with a request can be expired, and only when the server rejects it
 * (401 or `invalidtoken`). `accessexception` is never trusted alone: Moodle also answers it for a single
 * forbidden function, a restricted service or temporarily disabled web services. It is not ignored either,
 * because the first call made with an expired token answers it too and only later calls answer
 * `invalidtoken`. So it is confirmed with one more call.
 */
class TokenInterceptor @Inject constructor(private val tokenProvider: TokenProvider) : Interceptor {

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

    /** What a response says about the token that was sent. */
    private enum class AuthVerdict { UNAFFECTED, TOKEN_REJECTED, ACCESS_DENIED }

    /** Limits, markers and the confirmation call used to recognize a rejected token. */
    companion object {
        private const val TOKEN_PEEK_BYTES = 8_192L
        private const val FORM_SUBTYPE = "x-www-form-urlencoded"
        private const val TOKEN_FIELD = "wstoken="
        private const val INVALID_TOKEN_MARKER = "\"errorcode\":\"invalidtoken\""
        private const val ACCESS_DENIED_MARKER = "\"errorcode\":\"accessexception\""
        private const val CONFIRMATION_FIELDS = "wsfunction=core_webservice_get_site_info&moodlewsrestformat=json"
        private val FORM_MEDIA_TYPE = "application/$FORM_SUBTYPE".toMediaType()
    }

    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        if (!isMoodleRest(original)) {
            return chain.proceed(original)
        }
        val request = withFormToken(original)
        val response = chain.proceed(request)
        val token = sentToken(request) ?: return response
        return when (verdictOf(response)) {
            AuthVerdict.UNAFFECTED -> response
            AuthVerdict.TOKEN_REJECTED -> response.also { tokenProvider.expireSessionSync(token) }
            AuthVerdict.ACCESS_DENIED -> confirmDenial(chain, request, response, token)
        }
    }

    private fun isMoodleRest(request: Request): Boolean = (request.url.isHttps || !requireHttps) &&
        request.url.host.equals(trustedHost, ignoreCase = true) &&
        MoodleFileUrlBuilder.isMoodleRestPath(request.url.encodedPath)

    // 401 always means a bad token. 403 alone is too broad (e.g. single-file permission), so it needs a marker.
    private fun verdictOf(response: Response): AuthVerdict {
        if (response.code == HttpURLConnection.HTTP_UNAUTHORIZED) return AuthVerdict.TOKEN_REJECTED
        if (!response.isSuccessful && response.code != HttpURLConnection.HTTP_FORBIDDEN) return AuthVerdict.UNAFFECTED
        val preview = peek(response)
        return when {
            INVALID_TOKEN_MARKER in preview -> AuthVerdict.TOKEN_REJECTED
            ACCESS_DENIED_MARKER in preview -> AuthVerdict.ACCESS_DENIED
            else -> AuthVerdict.UNAFFECTED
        }
    }

    // An unreadable body counts as "no marker": the caller will meet the same failure when it reads it.
    private fun peek(response: Response): String = try {
        response.peekBody(TOKEN_PEEK_BYTES).string()
    } catch (_: Exception) {
        ""
    }

    /**
     * Returns the confirmation response if it rejects [token], so callers see a lost session;
     * otherwise a replayable copy of [denied].
     */
    private fun confirmDenial(chain: Interceptor.Chain, request: Request, denied: Response, token: String): Response {
        // OkHttp refuses a second proceed while the previous response is open.
        val buffered = buffer(denied)
        val confirmation = confirm(chain, request, token) ?: return buffered
        return if (verdictOf(confirmation) == AuthVerdict.TOKEN_REJECTED) {
            tokenProvider.expireSessionSync(token)
            confirmation
        } else {
            confirmation.close()
            buffered
        }
    }

    private fun buffer(response: Response): Response {
        val body = response.body
        val contentType = body.contentType()
        return response.newBuilder().body(body.bytes().toResponseBody(contentType)).build()
    }

    // A network failure proves nothing about the token.
    private fun confirm(chain: Interceptor.Chain, request: Request, token: String): Response? = try {
        val form = "$TOKEN_FIELD${encode(token)}&$CONFIRMATION_FIELDS"
        chain.proceed(request.newBuilder().post(form.toRequestBody(FORM_MEDIA_TYPE)).build())
    } catch (_: IOException) {
        null
    }

    private fun withFormToken(request: Request): Request {
        val contentType = formContentType(request) ?: return request
        val form = readForm(request)
        if (form.split('&').any { it.startsWith(TOKEN_FIELD) }) {
            return request
        }
        val token = tokenProvider.getTokenSync() ?: return request

        val tokenField = "$TOKEN_FIELD${encode(token)}"
        val newForm = if (form.isEmpty()) tokenField else "$form&$tokenField"
        return request.newBuilder()
            .method(request.method, newForm.toRequestBody(contentType))
            .build()
    }

    /** The media type of a POST form body that can be read more than once, or `null` for any other request. */
    private fun formContentType(request: Request): MediaType? {
        val body = request.body
        if (request.method != "POST" || body == null || body.isOneShot()) return null
        // Ktor's OkHttp engine may leave the body without a media type and send
        // Content-Type only as a request header, so fall back to the header.
        val contentType = body.contentType() ?: request.header("Content-Type")?.toMediaTypeOrNull()
        return contentType?.takeIf { it.subtype.equals(FORM_SUBTYPE, ignoreCase = true) }
    }

    private fun readForm(request: Request): String = Buffer().also { request.body?.writeTo(it) }.readUtf8()

    /** The decoded `wstoken` carried by [request], whether injected here or set by the caller. */
    private fun sentToken(request: Request): String? {
        if (formContentType(request) == null) return null
        val field = readForm(request).split('&').firstOrNull { it.startsWith(TOKEN_FIELD) } ?: return null
        return decode(field.removePrefix(TOKEN_FIELD))?.takeIf { it.isNotEmpty() }
    }

    private fun encode(value: String): String = URLEncoder.encode(value, Charsets.UTF_8.name())

    // A badly escaped value cannot be matched against the session, so it expires nothing.
    private fun decode(value: String): String? = try {
        URLDecoder.decode(value, Charsets.UTF_8.name())
    } catch (_: IllegalArgumentException) {
        null
    }
}
