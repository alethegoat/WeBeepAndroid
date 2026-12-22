package it.polimi.webeep.core.common

import org.junit.Assert.assertEquals
import org.junit.Test

class MoodleTextTest {

    @Test
    fun `parses mlang tags selecting preferred language`() {
        val input = "{mlang it}Lezione 1{mlang}{mlang en}Lesson 1{mlang}"
        val parsedIt = MoodleText.parse(input, "it")
        assertEquals("Lezione 1", parsedIt)

        val parsedEn = MoodleText.parse(input, "en")
        assertEquals("Lesson 1", parsedEn)
    }

    @Test
    fun `parse unescapes entities in names without mlang tags`() {
        assertEquals("Models & Algorithms", MoodleText.parse("Models &amp; Algorithms", "it"))
        assertEquals("L'analisi", MoodleText.parse("{mlang it}L&#039;analisi{mlang}{mlang en}Analysis{mlang}", "it"))
    }

    @Test
    fun `resolveLanguage keeps markup and entities for html fields`() {
        val html = "{mlang it}<p>se a &lt; b &amp; c &gt; d</p>{mlang}{mlang en}<p>if</p>{mlang}"

        val resolved = MoodleText.resolveLanguage(html, "it")

        assertEquals("<p>se a &lt; b &amp; c &gt; d</p>", resolved)
        assertEquals("se a < b & c > d", MoodleText.cleanHtml(resolved))
        assertEquals("a &amp; b", MoodleText.resolveLanguage("a &amp; b", "it"))
    }

    @Test
    fun `a double escaped entity is decoded only once`() {
        assertEquals("&lt;b&gt;", MoodleText.unescapeHtml("&amp;lt;b&amp;gt;"))
    }

    @Test
    fun `decimal and hexadecimal entities are decoded`() {
        assertEquals("é é é é '", MoodleText.unescapeHtml("&#233; &#xE9; &#XE9; &#xe9; &#039;"))
        assertEquals("\uD83D\uDE00", MoodleText.unescapeHtml("&#x1F600;"))
        assertEquals("a b c", MoodleText.unescapeHtml("a&#160;b&#xA0;c"))
    }

    @Test
    fun `accented letters and typography are decoded with case-sensitive names`() {
        assertEquals("È già così, perché Müller", MoodleText.unescapeHtml("&Egrave; gi&agrave; cos&igrave;, perch&eacute; M&uuml;ller"))
        assertEquals("ÇçÑñß", MoodleText.unescapeHtml("&Ccedil;&ccedil;&Ntilde;&ntilde;&szlig;"))
        assertEquals("“l’uso” – 90° ≤ x → y", MoodleText.unescapeHtml("&ldquo;l&rsquo;uso&rdquo; &ndash; 90&deg; &le; x &rarr; y"))
        assertEquals("&EGRAVE;", MoodleText.unescapeHtml("&EGRAVE;"))
    }

    @Test
    fun `unknown and invalid entities are left as written`() {
        val kept = listOf("&foo;", "&#0;", "&#xD800;", "&#57343;", "&#1114112;", "&#99999999999;", "&#;", "&#x;")

        kept.forEach { assertEquals(it, MoodleText.unescapeHtml(it)) }
    }

    @Test
    fun `an ampersand that starts no entity is left alone`() {
        assertEquals("&", MoodleText.unescapeHtml("&"))
        assertEquals("R&D; Q & A &amp", MoodleText.unescapeHtml("R&D; Q & A &amp"))
    }

    @Test
    fun `unescapes common html entities`() {
        val input = "Algebra &amp; Geometria &quot;A.A. 2024&#39;25&quot; &lt;Base&gt;"
        val unescaped = MoodleText.unescapeHtml(input)
        assertEquals("Algebra & Geometria \"A.A. 2024'25\" <Base>", unescaped)
    }

    @Test
    fun `cleanHtml strips tags and unescapes entities`() {
        val html = "<p>Intro to <b>Algorithms</b> &amp; Data Structures.</p><br/><p>Room &nbsp; 3.0.1</p>"
        val cleaned = MoodleText.cleanHtml(html)
        assertEquals("Intro to Algorithms & Data Structures. Room 3.0.1", cleaned)
    }

    @Test
    fun `handles empty and null text gracefully`() {
        assertEquals("", MoodleText.parse(null, "it"))
        assertEquals("", MoodleText.parse("", "it"))
        assertEquals("", MoodleText.cleanHtml(null))
        assertEquals("", MoodleText.cleanHtml(""))
        assertEquals("", MoodleText.unescapeHtml(null))
        assertEquals("", MoodleText.unescapeHtml(""))
    }
}
