package it.polimi.webeep.feature.auth

import app.cash.turbine.test
import it.polimi.webeep.feature.auth.domain.SsoCallbackRelay
import java.util.Base64
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SsoCallbackRelayTest {

    @Test
    fun `token offered before collection is delivered once`() = runTest {
        val relay = SsoCallbackRelay()
        relay.offer("token-1")
        assertTrue(relay.hasPending)

        relay.tokens.test {
            assertEquals("token-1", awaitItem())
            expectNoEvents()
        }
        assertFalse(relay.hasPending)

        relay.tokens.test {
            expectNoEvents()
        }
    }

    @Test
    fun `only the latest pending token is kept`() = runTest {
        val relay = SsoCallbackRelay()
        relay.offer("token-1")
        relay.offer("token-2")

        relay.tokens.test {
            assertEquals("token-2", awaitItem())
            expectNoEvents()
        }
    }

    @Test
    fun `blank tokens are ignored`() = runTest {
        val relay = SsoCallbackRelay()
        relay.offer("  ")

        assertFalse(relay.hasPending)
        relay.tokens.test {
            expectNoEvents()
        }
    }

    private fun blob(hash: String, rest: String) = Base64.getEncoder().encodeToString("$hash:::$rest".toByteArray())

    @Test
    fun `another answer of the same attempt is dropped, delivered or not`() = runTest {
        val relay = SsoCallbackRelay()
        val first = blob("attempt-1", "wstoken:::private")

        assertTrue(relay.offer(first))
        assertFalse("The screen must not change for it", relay.offer(blob("attempt-1", "wstoken")))
        relay.tokens.test {
            assertEquals(first, awaitItem())
            relay.offer(first)
            relay.offer(blob("ATTEMPT-1", "wstoken"))
            expectNoEvents()
        }
        assertFalse(relay.hasPending)
    }

    @Test
    fun `an answer that failed can be given again`() = runTest {
        val relay = SsoCallbackRelay()
        val token = blob("attempt-1", "wstoken")

        relay.tokens.test {
            relay.offer(token)
            assertEquals(token, awaitItem())

            relay.allowRepeat()

            assertTrue(relay.offer(token))
            assertEquals(token, awaitItem())
        }
    }

    @Test
    fun `each new attempt is delivered`() = runTest {
        val relay = SsoCallbackRelay()

        relay.tokens.test {
            listOf(blob("attempt-1", "wstoken"), blob("attempt-2", "wstoken")).forEach { token ->
                relay.offer(token)
                assertEquals(token, awaitItem())
            }
        }
    }

    @Test
    fun `an unreadable blob is delivered once`() = runTest {
        val relay = SsoCallbackRelay()

        relay.tokens.test {
            relay.offer("!!!NotBase64!!!")
            assertEquals("!!!NotBase64!!!", awaitItem())
            relay.offer("!!!NotBase64!!!")
            expectNoEvents()
        }
    }
}
