package it.polimi.webeep.feature.download.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class DownloadKeyTest {

    private val base = "https://webeep.polimi.it/webservice/pluginfile.php/55"

    @Test
    fun `the revision of a module is removed`() {
        assertEquals("$base/mod_resource/content/0/notes.pdf", downloadKeyOf("$base/mod_resource/content/3/notes.pdf"))
        assertEquals(
            downloadKeyOf("$base/mod_folder/content/1/a/notes.pdf"),
            downloadKeyOf("$base/mod_folder/content/12/a/notes.pdf")
        )
    }

    @Test
    fun `other numbers identify the file and are kept`() {
        val first = downloadKeyOf("$base/mod_book/chapter/12/image.png")

        assertEquals("$base/mod_book/chapter/12/image.png", first)
        assertNotEquals(first, downloadKeyOf("$base/mod_book/chapter/13/image.png"))
        assertEquals("$base/mod_folder/content/0/2026/notes.pdf", downloadKeyOf("$base/mod_folder/content/4/2026/notes.pdf"))
    }

    @Test
    fun `query and token are dropped`() {
        val url = "$base/mod_resource/content/3/notes.pdf?forcedownload=1&token=secret#page"

        assertEquals("$base/mod_resource/content/0/notes.pdf", downloadKeyOf(url))
    }

    @Test
    fun `both plugin file paths give the same key`() {
        assertEquals(
            downloadKeyOf("https://webeep.polimi.it/pluginfile.php/55/mod_resource/content/1/notes.pdf"),
            downloadKeyOf("$base/mod_resource/content/2/notes.pdf")
        )
    }

    @Test
    fun `a URL that is not a Moodle file is only stripped of the token`() {
        assertEquals(
            "https://example.com/mod_x/content/3/a.pdf?v=2",
            downloadKeyOf("https://example.com/mod_x/content/3/a.pdf?v=2&token=secret")
        )
    }
}
