package it.polimi.webeep.core.network

import java.io.IOException
import java.net.ProtocolException
import java.security.cert.CertificateException
import javax.net.ssl.SSLHandshakeException
import javax.net.ssl.SSLPeerUnverifiedException
import kotlin.random.Random
import okhttp3.Call
import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response

/**
 * OkHttp interceptor that retries requests which may succeed if repeated: network errors, 429 and 5xx
 * responses. Protocol and certificate failures are rethrown at once, since they cannot heal.
 *
 * The wait honours the server's `Retry-After`; a longer wait than [MAX_RETRY_AFTER_MS] returns the response
 * instead. Without the header it is an exponential backoff with jitter, so clients do not retry in step.
 *
 * NOTE: OkHttp interceptors are blocking by design; sleeping here holds one dispatcher thread, so canceled
 * or timed-out calls stop before and after each wait. Only idempotent GET/HEAD/OPTIONS and POSTs marked with
 * [MoodleApiServiceImpl.READ_ONLY_WS_HEADER] are retried.
 */
class RetryInterceptor(
    private val maxRetries: Int = 3,
    private val initialDelayMs: Long = 1000L,
    private val sleeper: (Long) -> Unit = Thread::sleep,
    private val random: Random = Random.Default,
    private val clock: () -> Long = System::currentTimeMillis
) : Interceptor {

    /** Retry rules. */
    companion object {
        private val IDEMPOTENT_METHODS = setOf("GET", "HEAD", "OPTIONS")
        private val SERVER_ERRORS = 500..599
        private const val TOO_MANY_REQUESTS = 429
        private const val RETRY_AFTER_HEADER = "Retry-After"
        private const val MAX_RETRY_AFTER_MS = 10_000L
        private const val MILLIS_PER_SECOND = 1_000L
    }

    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val isReadOnlyWs = original.header(MoodleApiServiceImpl.READ_ONLY_WS_HEADER) != null
        val request = if (isReadOnlyWs) {
            original.newBuilder().removeHeader(MoodleApiServiceImpl.READ_ONLY_WS_HEADER).build()
        } else {
            original
        }

        val retryable = (request.method in IDEMPOTENT_METHODS || isReadOnlyWs) &&
            request.body?.isOneShot() != true
        return if (retryable) proceedWithRetries(chain, request) else chain.proceed(request)
    }

    /** Returns the last response, or throws the last failure, once retrying stops. */
    private fun proceedWithRetries(chain: Interceptor.Chain, request: Request): Response {
        throwIfCanceled(chain.call())
        var outcome = attempt(chain, request)
        var retry = 0
        while (retry < maxRetries - 1) {
            val delayMs = delayBeforeRetry(outcome, retry) ?: break
            // Closed first: from here on it is discarded, even if the wait throws.
            outcome.getOrNull()?.close()
            pause(chain.call(), delayMs, outcome.exceptionOrNull())
            outcome = attempt(chain, request)
            retry++
        }
        return outcome.getOrThrow()
    }

    private fun attempt(chain: Interceptor.Chain, request: Request): Result<Response> = try {
        Result.success(chain.proceed(request))
    } catch (e: IOException) {
        if (!canHeal(e)) throw e
        Result.failure(e)
    }

    private fun canHeal(error: IOException): Boolean = when (error) {
        is ProtocolException, is SSLPeerUnverifiedException -> false
        is SSLHandshakeException -> error.cause !is CertificateException
        else -> true
    }

    /** How long to wait before repeating, or `null` when [outcome] is final. */
    private fun delayBeforeRetry(outcome: Result<Response>, retry: Int): Long? {
        val response = outcome.getOrNull()
        if (response != null && response.code != TOO_MANY_REQUESTS && response.code !in SERVER_ERRORS) return null
        val requested = response?.let(::retryAfterMs) ?: return backoffMs(retry)
        return requested.takeIf { it <= MAX_RETRY_AFTER_MS }
    }

    /** `Retry-After` as delta-seconds or an HTTP date; `null` when absent, negative or unparsable. */
    private fun retryAfterMs(response: Response): Long? {
        val value = response.header(RETRY_AFTER_HEADER) ?: return null
        val seconds = value.trim().toLongOrNull()
        val delayMs = if (seconds != null) {
            // Capped just above the limit so that huge values cannot overflow.
            seconds.coerceAtMost(MAX_RETRY_AFTER_MS) * MILLIS_PER_SECOND
        } else {
            response.headers.getDate(RETRY_AFTER_HEADER)?.let { it.time - clock() }
        }
        return delayMs?.takeIf { it >= 0 }
    }

    private fun backoffMs(retry: Int): Long {
        val base = initialDelayMs * (1L shl retry)
        return random.nextLong(base / 2, base + 1)
    }

    /** Waits [delayMs]; a canceled call neither sleeps nor goes on. [lastError] is kept as the cause. */
    private fun pause(call: Call, delayMs: Long, lastError: Throwable?) {
        throwIfCanceled(call, lastError)
        try {
            sleeper(delayMs)
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
            throw IOException("Retry interrupted", e)
        }
        throwIfCanceled(call, lastError)
    }

    private fun throwIfCanceled(call: Call, lastError: Throwable? = null) {
        if (call.isCanceled()) throw IOException("Canceled", lastError)
    }
}
