package it.polimi.webeep.feature.auth

import it.polimi.webeep.feature.auth.domain.SsoCallbackParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SsoCallbackParserTest {

    @Test
    fun `keeps base64 slashes from moodle token callback`() {
        val payload = "abc/def+ghi=="
        val parsed = SsoCallbackParser.extractToken("webeepandroid://token=$payload")
        assertEquals(payload, parsed)
    }

    @Test
    fun `reads query parameter style token`() {
        val payload = "abc/def+ghi=="
        val parsed = SsoCallbackParser.extractToken("webeepandroid://callback?token=$payload")
        assertEquals(payload, parsed)
    }

    @Test
    fun `a redirect is read only on the callback schemes`() {
        listOf("moodlemobile", "webeepandroid").forEach { scheme ->
            assertEquals(scheme, "abc", SsoCallbackParser.extractTokenFromRedirect("$scheme://token=abc"))
        }
        listOf("https://token=abc", "evil://token=abc", "MOODLEMOBILEX://token=abc", "token=abc", "moodlemobile://callback").forEach {
            assertNull(it, SsoCallbackParser.extractTokenFromRedirect(it))
        }
    }
}
