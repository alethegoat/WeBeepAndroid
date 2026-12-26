package it.polimi.webeep.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class MoodleUrlsTest {

    @Test
    fun `stripAuthFromUrl removes token query parameters`() {
        val result = stripAuthFromUrl(
            "https://webeep.polimi.it/webservice/pluginfile.php/1/file.pdf?token=secret&forcedownload=1"
        )

        assertEquals(
            "https://webeep.polimi.it/webservice/pluginfile.php/1/file.pdf?forcedownload=1",
            result
        )
    }

    @Test
    fun `stripAuthFromUrl drops the query entirely when only auth params remain`() {
        assertEquals(
            "https://webeep.polimi.it/webservice/pluginfile.php/1/file.pdf",
            stripAuthFromUrl("https://webeep.polimi.it/pluginfile.php/1/file.pdf?wstoken=secret")
        )
    }

    @Test
    fun `stripAuthFromUrl leaves blank input untouched`() {
        assertEquals("", stripAuthFromUrl(""))
    }

    @Test
    fun `no spelling of the token survives`() {
        listOf(
            "$FILE?token=SECRET&token=SECRET",
            "$FILE?TOKEN=SECRET",
            "$FILE?WsToken=SECRET",
            "$FILE?privatetoken=SECRET",
            "$FILE?%74oken=SECRET",
            "$FILE? token=SECRET",
            "$FILE??token=SECRET",
            "$FILE?a=1&amp;token=SECRET",
            "$FILE?a=1;token=SECRET",
            "$FILE#token=SECRET",
            "$FILE?a=1#x?token=SECRET",
            "$FILE?token=SECRET&bad=%zz",
            "https://webeep.polimi.it/go?url=https://webeep.polimi.it/x?token=SECRET",
            "https://webeep.polimi.it/login?redirect=https%3A%2F%2Fwebeep.polimi.it%2Fx%3Ftoken%3DSECRET"
        ).forEach { url -> assertFalse(url, "SECRET" in stripAuthFromUrl(url)) }
    }

    @Test
    fun `what is not a token stays as it was written`() {
        listOf(
            "$FILE?forcedownload=1&name=a%20b%zz",
            "$FILE?mytoken=1&tokenid=2&q=token",
            "$FILE?a=1#page=2",
            "$FILE#page=2"
        ).forEach { url -> assertEquals(url, stripAuthFromUrl(url)) }
        assertEquals("$FILE?a=1#page=2", stripAuthFromUrl("$FILE?a=1&token=SECRET#page=2"))
    }

    private companion object {
        const val FILE = "https://webeep.polimi.it/webservice/pluginfile.php/1/a.pdf"
    }
}
