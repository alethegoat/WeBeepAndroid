package it.polimi.webeep.feature.course

import it.polimi.webeep.core.network.dto.CourseModuleDto
import it.polimi.webeep.core.network.dto.CourseSectionDto
import it.polimi.webeep.core.network.dto.ModuleContentDto
import it.polimi.webeep.feature.course.data.CourseContentMapper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class CourseContentMapperTest {

    @Test
    fun `ignores dir entries and phantom index html`() {
        val mapped = CourseContentMapper.map(
            courseId = 7,
            language = "it",
            sectionDtos = listOf(
                CourseSectionDto(
                    id = 1,
                    name = "Files",
                    modules = listOf(
                        CourseModuleDto(
                            id = 10,
                            name = "Slides",
                            modname = "folder",
                            contents = listOf(
                                ModuleContentDto(type = "dir", filename = "week1"),
                                ModuleContentDto(
                                    type = "file",
                                    filename = "index.html",
                                    fileurl = "https://webeep.polimi.it/pluginfile.php/1/index.html",
                                    filesize = 0,
                                    mimetype = "text/html",
                                    timemodified = 1L
                                ),
                                ModuleContentDto(
                                    type = "file",
                                    filename = "slides.pdf",
                                    fileurl = "https://webeep.polimi.it/pluginfile.php/1/slides.pdf",
                                    filesize = 2048,
                                    mimetype = "application/pdf",
                                    timemodified = 99L
                                )
                            )
                        )
                    )
                )
            )
        )

        val files = mapped.sections.single().modules.single().files
        assertEquals(1, files.size)
        assertEquals("slides.pdf", files.single().filename)
        assertFalse(files.any { it.filename.equals("index.html", ignoreCase = true) })
    }

    @Test
    fun `unescapes entities in names but leaves file names and html fields untouched`() {
        val mapped = CourseContentMapper.map(
            courseId = 7,
            language = "it",
            sectionDtos = listOf(
                CourseSectionDto(
                    id = 1,
                    name = "Models &amp; Algorithms",
                    summary = "<p>a &lt; b</p>",
                    modules = listOf(
                        CourseModuleDto(
                            id = 10,
                            name = "Q&amp;A",
                            modname = "resource",
                            description = "<p>R&amp;D</p>",
                            contents = listOf(
                                ModuleContentDto(
                                    type = "file",
                                    filename = "R&amp;D.pdf",
                                    fileurl = "https://webeep.polimi.it/pluginfile.php/1/rd.pdf",
                                    filesize = 10,
                                    mimetype = "application/pdf",
                                    timemodified = 1L
                                )
                            )
                        )
                    )
                )
            )
        )

        val section = mapped.sections.single()
        val module = section.modules.single()
        assertEquals("Models & Algorithms", section.name)
        assertEquals("<p>a &lt; b</p>", section.summary)
        assertEquals("Q&A", module.name)
        assertEquals("<p>R&amp;D</p>", module.description)
        assertEquals("R&amp;D.pdf", module.files.single().filename)
    }

    @Test
    fun `retains legitimate non-empty index html files`() {
        val mapped = CourseContentMapper.map(
            courseId = 7,
            language = "it",
            sectionDtos = listOf(
                CourseSectionDto(
                    id = 1,
                    name = "Web",
                    modules = listOf(
                        CourseModuleDto(
                            id = 10,
                            name = "Project",
                            modname = "resource",
                            contents = listOf(
                                ModuleContentDto(
                                    type = "file",
                                    filename = "index.html",
                                    fileurl = "https://webeep.polimi.it/pluginfile.php/1/index.html",
                                    filesize = 1024,
                                    mimetype = "text/html",
                                    timemodified = 50L
                                )
                            )
                        )
                    )
                )
            )
        )

        val files = mapped.sections.single().modules.single().files
        assertEquals(1, files.size)
        assertEquals("index.html", files.single().filename)
    }

    @Test
    fun `module positions follow the Moodle order and restart in each section`() {
        fun module(id: Int, modname: String = "resource") = CourseModuleDto(id = id, name = "Module $id", modname = modname)

        val mapped = CourseContentMapper.map(
            courseId = 7,
            language = "it",
            sectionDtos = listOf(
                CourseSectionDto(id = 1, modules = listOf(module(900), module(500, "unsupported"), module(120), module(450))),
                CourseSectionDto(id = 2, modules = listOf(module(800), module(30)))
            )
        )

        assertEquals(
            listOf(Triple(1, 900, 0), Triple(1, 120, 1), Triple(1, 450, 2), Triple(2, 800, 0), Triple(2, 30, 1)),
            mapped.moduleEntities.map { Triple(it.sectionId, it.id, it.position) }
        )
    }

    @Test
    fun `names and descriptions follow the language while file names do not`() {
        fun both(it: String, en: String) = "{mlang it}$it{mlang}{mlang en}$en{mlang}"
        val dtos = listOf(
            CourseSectionDto(
                id = 1,
                name = both("Settimana", "Week"),
                summary = both("Riassunto", "Summary"),
                modules = listOf(
                    CourseModuleDto(
                        id = 10,
                        name = both("Dispense", "Notes"),
                        modname = "resource",
                        description = both("Descrizione", "Description"),
                        contents = listOf(ModuleContentDto(type = "file", filename = both("note.pdf", "notes.pdf")))
                    ),
                    CourseModuleDto(id = 11, name = both("Pagina", "Page"), modname = "folder", url = "https://webeep.polimi.it/p")
                )
            )
        )

        val italian = CourseContentMapper.map(courseId = 7, sectionDtos = dtos, language = "it").sections.single()
        val english = CourseContentMapper.map(courseId = 7, sectionDtos = dtos, language = "en").sections.single()

        assertEquals("Week", english.name)
        assertEquals("Summary", english.summary)
        assertEquals(listOf("Notes", "Page"), english.modules.map { it.name })
        assertEquals("Description", english.modules.first().description)
        assertEquals(listOf("note.pdf", "Pagina"), italian.modules.flatMap { module -> module.files.map { it.filename } })
        assertEquals(listOf("note.pdf", "Pagina"), english.modules.flatMap { module -> module.files.map { it.filename } })
    }
}
