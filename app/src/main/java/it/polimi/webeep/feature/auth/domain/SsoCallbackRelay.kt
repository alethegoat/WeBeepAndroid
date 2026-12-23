package it.polimi.webeep.feature.auth.domain

import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow

/**
 * In-memory hand-off of the SSO callback blob from the Activity, or from the sign-in tab's result, to the login screen.
 * The blob never enters nav routes, saved state or the Activity intent, and each
 * token is delivered to exactly one collector.
 *
 * One sign-in attempt can answer twice, through both roads. Only the first answer is handed over: a second validation
 * would find the passport already used and report an error after a successful login. After a failure ([allowRepeat]) the
 * same answer is good again: the browser's link back to the app can be tapped once more, for instance when the network is back.
 */
@Singleton
class SsoCallbackRelay @Inject constructor() {

    private val channel = Channel<String>(Channel.CONFLATED)
    private val pending = AtomicBoolean(false)
    private val lastAttempt = AtomicReference<String?>(null)

    /** Callback blobs, each delivered to a single collector. */
    val tokens: Flow<String> = channel.receiveAsFlow().onEach { pending.set(false) }

    /** Best-effort hint used to route to the login screen while a token waits for a collector. */
    val hasPending: Boolean get() = pending.get()

    /**
     * Hands a blob to the login screen; blank values and another answer of the latest attempt are ignored, and a newer one
     * replaces an undelivered older one. Returns whether the blob was taken.
     */
    fun offer(token: String): Boolean {
        if (token.isBlank()) return false
        val attempt = attemptOf(token)
        if (lastAttempt.getAndSet(attempt) == attempt) return false
        pending.set(true)
        channel.trySend(token)
        return true
    }

    /** Lets the latest attempt answer again, because its validation failed. */
    fun allowRepeat() = lastAttempt.set(null)

    /** The passport hash names the attempt. A blob without one stands for itself, as a digest so that no copy is kept. */
    private fun attemptOf(token: String): String {
        val decoded = try {
            String(LoginUseCase.decodeBase64Token(token), Charsets.UTF_8)
        } catch (_: IllegalArgumentException) {
            ""
        }
        val passportHash = decoded.substringBefore(":::", missingDelimiterValue = "").trim()
        return passportHash.lowercase().ifEmpty { LoginUseCase.md5Hex(token) }
    }
}
