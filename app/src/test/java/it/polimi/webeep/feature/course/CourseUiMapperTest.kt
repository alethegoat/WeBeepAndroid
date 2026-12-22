package it.polimi.webeep.feature.course

import it.polimi.webeep.core.common.FileUtils
import it.polimi.webeep.feature.course.domain.model.FileResource
import it.polimi.webeep.feature.course.domain.model.Module
import it.polimi.webeep.feature.course.domain.model.Section
import it.polimi.webeep.feature.course.presentation.expansionById
import it.polimi.webeep.feature.course.presentation.toUiModel
import it.polimi.webeep.feature.course.presentation.toUiModels
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CourseUiMapperTest {

    private val resource = FileResource(
        filename = "notes.pdf",
        filepath = "/",
        fileUrl = "https://webeep.polimi.it/pluginfile.php/1/notes.pdf",
        fileSize = 2048L,
        mimeType = "application/pdf",
        timeModified = 1L
    )

    private fun section(id: Int, summary: String? = null) = Section(
        id = id,
        name = "Section $id",
        summary = summary,
        sectionNumber = id,
        modules = listOf(
            Module(
                id = id * 10,
                name = "Notes",
                modName = "resource",
                iconUrl = null,
                description = "<p>Read <b>this</b> &amp; that</p>",
                url = null,
                files = listOf(resource)
            )
        )
    )

    @Test
    fun `file mapping builds the download and the size text`() {
        val mapped = resource.toUiModel(courseId = 7)

        assertEquals("2.0 KB", mapped.formattedSize)
        assertEquals(FileUtils.buildLocalFileName("notes.pdf", mapped.download.url), mapped.download.localName)
        assertEquals("notes.pdf", mapped.download.name)
        assertEquals(2048L, mapped.download.sizeBytes)
        assertEquals(1L, mapped.download.timeModified)
        assertEquals(7, mapped.download.courseId)
    }

    @Test
    fun `html is cleaned and blank text becomes null`() {
        val mapped = section(id = 1, summary = "<p> </p>").toUiModel(isExpanded = true, courseId = 7)

        assertNull(mapped.summary)
        assertEquals("Read this & that", mapped.modules.single().description)
    }

    @Test
    fun `only the first section starts expanded unless a previous state says otherwise`() {
        val sections = listOf(section(1), section(2), section(3))

        val fresh = sections.toUiModels(emptyMap(), courseId = 7)
        val refreshed = sections.toUiModels(mapOf(1 to false, 3 to true), courseId = 7)

        assertEquals(listOf(true, false, false), fresh.map { it.isExpanded })
        assertEquals(listOf(false, false, true), refreshed.map { it.isExpanded })
    }

    @Test
    fun `expansionById lists every section`() {
        val mapped = listOf(section(1), section(2)).toUiModels(emptyMap(), courseId = 7)

        assertEquals(mapOf(1 to true, 2 to false), mapped.expansionById())
    }
}
