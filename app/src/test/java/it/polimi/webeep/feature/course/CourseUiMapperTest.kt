package it.polimi.webeep.feature.course

import it.polimi.webeep.core.common.FileUtils
import it.polimi.webeep.core.ui.components.courseArtKey
import it.polimi.webeep.feature.course.domain.model.CourseSummary
import it.polimi.webeep.feature.course.domain.model.FileResource
import it.polimi.webeep.feature.course.domain.model.Module
import it.polimi.webeep.feature.course.domain.model.Section
import it.polimi.webeep.feature.course.presentation.CourseHeaderUiModel
import it.polimi.webeep.feature.course.presentation.FileTextContext
import it.polimi.webeep.feature.course.presentation.courseHeaderOf
import it.polimi.webeep.feature.course.presentation.expansionById
import it.polimi.webeep.feature.course.presentation.fileDateText
import it.polimi.webeep.feature.course.presentation.toUiModel
import it.polimi.webeep.feature.course.presentation.toUiModels
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Locale
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

// The order of day and month comes from Android, hence Robolectric.
@RunWith(RobolectricTestRunner::class)
class CourseUiMapperTest {

    private val zone: ZoneId = ZoneOffset.UTC

    private fun seconds(year: Int, month: Int, day: Int) = LocalDateTime.of(year, month, day, 12, 0).toEpochSecond(ZoneOffset.UTC)

    private val now = seconds(2026, 12, 23) * 1000
    private val italian = FileTextContext(now, zone, Locale.forLanguageTag("it"))
    private val english = FileTextContext(now, zone, Locale.forLanguageTag("en"))

    private lateinit var deviceLocale: Locale

    @Before
    fun italianDevice() {
        deviceLocale = Locale.getDefault()
        Locale.setDefault(Locale.ITALY)
    }

    @After
    fun restoreLocale() = Locale.setDefault(deviceLocale)

    private val resource = FileResource(
        filename = "notes.pdf",
        filepath = "/",
        fileUrl = "https://webeep.polimi.it/webservice/pluginfile.php/1/notes.pdf",
        fileSize = 2_516_582L,
        mimeType = "application/pdf",
        timeModified = seconds(2026, 12, 12)
    )

    private fun module(name: String = "Notes", type: String = "resource", url: String? = null, files: List<FileResource>) = Module(
        id = 10,
        name = name,
        modName = type,
        iconUrl = null,
        description = "<p>Read <b>this</b> &amp; that</p>",
        url = url,
        files = files
    )

    private fun section(id: Int, summary: String? = null) =
        Section(id = id, name = "Section $id", summary = summary, sectionNumber = id, modules = listOf(module(files = listOf(resource))))

    private fun meta(file: FileResource, title: String = "Notes", context: FileTextContext = italian) =
        file.toUiModel(courseId = 7, context = context, title = title).meta

    @Test
    fun `file mapping builds the download and the second line`() {
        val mapped = resource.toUiModel(courseId = 7, context = italian, title = "Notes")

        assertEquals("PDF · 2,4 MB · 12 dic", mapped.meta)
        assertFalse(mapped.opensBrowser)
        assertEquals(FileUtils.buildLocalFileName("notes.pdf", mapped.download.url), mapped.download.localName)
        assertEquals("notes.pdf", mapped.download.name)
        assertEquals(2_516_582L, mapped.download.sizeBytes)
        assertEquals(resource.timeModified, mapped.download.timeModified)
        assertEquals(7, mapped.download.courseId)
    }

    @Test
    fun `the second line follows the language`() {
        Locale.setDefault(Locale.US)

        assertEquals("PDF · 2.4 MB · Dec 12", meta(resource, context = english))
    }

    @Test
    fun `what Moodle does not say is left out`() {
        assertEquals("2,4 MB · 12 dic", meta(resource.copy(filename = "notes")))
        assertEquals("PDF · 12 dic", meta(resource.copy(fileSize = 0L)))
        assertEquals("PDF · 2,4 MB", meta(resource.copy(timeModified = null)))
        assertEquals("PDF · 2,4 MB", meta(resource.copy(timeModified = 0L)))
        assertEquals("", meta(resource.copy(filename = "notes", fileSize = 0L, timeModified = null)))
    }

    @Test
    fun `a title that ends with the extension says the type already`() {
        assertEquals("2,4 MB · 12 dic", meta(resource, title = "notes.pdf"))
        assertEquals("2,4 MB · 12 dic", meta(resource, title = "Notes.PDF"))
        assertEquals("PDF · 2,4 MB · 12 dic", meta(resource, title = "Notes as pdf"))
    }

    @Test
    fun `a file of another year is dated with it`() {
        assertEquals("31 dic 2025", fileDateText(seconds(2025, 12, 31), now, zone, italian.locale))
        assertEquals("1 gen", fileDateText(seconds(2026, 1, 1), now, zone, italian.locale))
        assertEquals("Dec 31, 2025", fileDateText(seconds(2025, 12, 31), now, zone, english.locale))
        // The year is the one of the device's time zone: here it is already 2026.
        assertEquals("1 gen", fileDateText(seconds(2026, 1, 1) - 13 * 3600, now, ZoneOffset.ofHours(2), italian.locale))
    }

    @Test
    fun `a single file is titled after its module and a file of a folder after itself`() {
        val single = module(name = "Lecture 1", files = listOf(resource)).toUiModel(courseId = 7, context = italian)
        val folder = module(name = "Lecture 1", type = "folder", files = listOf(resource)).toUiModel(courseId = 7, context = italian)

        assertEquals("PDF · 2,4 MB · 12 dic", single.files.single().meta)
        assertEquals("2,4 MB · 12 dic", folder.files.single().meta)
    }

    @Test
    fun `a link that leaves the app names its site`() {
        val link = module(type = "url", url = "https://www.Example.com/a?b=1", files = emptyList()).toUiModel(7, italian)
        val inApp = module(
            type = "url",
            url = "https://webeep.polimi.it/webservice/pluginfile.php/1/notes.pdf",
            files = emptyList()
        ).toUiModel(7, italian)
        val folder = module(type = "folder", url = "https://webeep.polimi.it/mod/folder/view.php?id=1", files = emptyList())

        assertEquals("Example.com", link.browserHost)
        // A name Java does not accept as a host is read all the same.
        val irregular = module(type = "url", url = "https://user@my_site.example.org:8080/a", files = emptyList())
        assertEquals("my_site.example.org", irregular.toUiModel(7, italian).browserHost)
        assertNull(inApp.browserHost)
        assertNull(folder.toUiModel(7, italian).browserHost)
    }

    @Test
    fun `a page that leaves the app has its site as second line`() {
        val page = resource.copy(filename = "Page", fileUrl = "https://www.example.org/view", fileSize = 0L, timeModified = 0L)

        val mapped = page.toUiModel(courseId = 7, context = italian)

        assertTrue(mapped.opensBrowser)
        assertEquals("example.org", mapped.meta)
    }

    @Test
    fun `the header draws the cover with the key of the card`() {
        val name = "052537 - TECHNOLOGIES FOR INFORMATION SYSTEMS (TANCA LETIZIA) [2026-27]"

        val header = courseHeaderOf(courseId = 7, summary = CourseSummary(name, imageUrl = "https://example.com/p.jpg"))

        assertEquals("052537", header.artKey)
        assertEquals(courseArtKey(name), header.artKey)
        assertEquals("Technologies for Information Systems", header.title?.name)
        assertEquals("https://example.com/p.jpg", header.imageUrl)
        assertEquals(CourseHeaderUiModel(title = null, artKey = "7"), courseHeaderOf(courseId = 7, summary = null))
    }

    @Test
    fun `html is cleaned and blank text becomes null`() {
        val mapped = section(id = 1, summary = "<p> </p>").toUiModel(isExpanded = true, courseId = 7, context = italian)

        assertNull(mapped.summary)
        assertEquals("Read this & that", mapped.modules.single().description)
    }

    @Test
    fun `only the first section starts expanded unless a previous state says otherwise`() {
        val sections = listOf(section(1), section(2), section(3))

        val fresh = sections.toUiModels(emptyMap(), courseId = 7, context = italian)
        val refreshed = sections.toUiModels(mapOf(1 to false, 3 to true), courseId = 7, context = italian)

        assertEquals(listOf(true, false, false), fresh.map { it.isExpanded })
        assertEquals(listOf(false, false, true), refreshed.map { it.isExpanded })
    }

    @Test
    fun `expansionById lists every section`() {
        val mapped = listOf(section(1), section(2)).toUiModels(emptyMap(), courseId = 7, context = italian)

        assertEquals(mapOf(1 to true, 2 to false), mapped.expansionById())
    }
}
