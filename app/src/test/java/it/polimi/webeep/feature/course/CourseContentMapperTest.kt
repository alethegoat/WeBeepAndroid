package it.polimi.webeep.feature.course

import it.polimi.webeep.core.network.dto.CourseModuleDto
import it.polimi.webeep.core.network.dto.CourseSectionDto
import it.polimi.webeep.core.network.dto.ModuleContentDto
import it.polimi.webeep.feature.course.data.CourseContentMapper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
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

    @Test
    fun `activities keep their type and page and have no files`() {
        val types = listOf("assign", "quiz", "forum", "page", "book", "choice", "a_type_of_tomorrow")

        val mapped = map(
            CourseSectionDto(
                id = 1,
                modules = types.mapIndexed { index, type ->
                    module(index, type, url = "https://webeep.polimi.it/mod/$type/view.php?id=$index&token=secret").copy(
                        contents = listOf(ModuleContentDto(type = "file", filename = "content.html", fileurl = "https://x/content.html"))
                    )
                }
            )
        )

        val modules = mapped.sections.single().modules
        assertEquals(types, modules.map { it.modName })
        assertEquals("https://webeep.polimi.it/mod/assign/view.php?id=0", modules.first().url)
        assertTrue(modules.all { it.files.isEmpty() })
        assertEquals(types, mapped.moduleEntities.map { it.modName })
        assertTrue(mapped.contentEntities.isEmpty())
    }

    @Test
    fun `files and links keep their pseudo-file`() {
        val types = listOf("resource", "folder", "url", "lti", "webex")

        val mapped = map(CourseSectionDto(id = 1, modules = types.mapIndexed { index, type -> module(index, type) }))

        assertEquals(List(types.size) { 1 }, mapped.sections.single().modules.map { it.files.size })
    }

    @Test
    fun `labels, activities without a page and the modules of subsections are left out`() {
        val mapped = map(
            CourseSectionDto(
                id = 1,
                modules = listOf(
                    module(1, "label"),
                    module(2, "quiz", url = null),
                    module(3, "assign", url = " "),
                    module(4, "subsection"),
                    module(5, "resource", url = null)
                )
            )
        )

        assertEquals(listOf(5), mapped.sections.single().modules.map { it.id })
    }

    @Test
    fun `subsections follow their parent in the order of its modules`() {
        val mapped = map(
            section(1, subsection(30), subsection(20)),
            section(2),
            delegated(20),
            delegated(30)
        )

        assertEquals(listOf(1, 30, 20, 2), mapped.sections.map { it.id })
        assertEquals(listOf(0, 1, 2, 3), mapped.sections.map { it.sectionNumber })
        assertEquals(listOf(0, 1, 2, 3), mapped.sectionEntities.map { it.section })
    }

    @Test
    fun `a subsection inside a subsection follows it`() {
        val mapped = map(section(1, subsection(10)), section(2), delegated(11), delegated(10, subsection(11)), delegated(12))

        assertEquals(listOf(1, 10, 11, 2, 12), mapped.sections.map { it.id })
    }

    @Test
    fun `the section of a subsection may be written as a number or as a string`() {
        val asString = module(9, "subsection").copy(customdata = """{"sectionid":"10"}""")

        val mapped = map(section(1, asString), section(2), delegated(10))

        assertEquals(listOf(1, 10, 2), mapped.sections.map { it.id })
    }

    @Test
    fun `a subsection whose place cannot be told stays where Moodle put it`() {
        val unreadable = listOf(null, "", "not json", "[1]", "{}", """{"sectionid":null}""", """{"sectionid":"x"}""", "\"\"")

        unreadable.forEach { data ->
            val mapped = map(section(1, module(9, "subsection").copy(customdata = data)), section(2), delegated(10))

            assertEquals("customdata $data", listOf(1, 2, 10), mapped.sections.map { it.id })
        }
    }

    @Test
    fun `sections inside each other are not lost`() {
        val mapped = map(
            section(1),
            delegated(10, subsection(11)),
            delegated(11, subsection(10)),
            delegated(12, subsection(12)),
            delegated(13)
        )

        assertEquals(listOf(1, 10, 11, 12, 13), mapped.sections.map { it.id })
    }

    @Test
    fun `a section without a parent keeps its place and only sections of subsections move`() {
        val mapped = map(section(1, subsection(2)), section(3), section(2), delegated(10))

        assertEquals(listOf(1, 3, 2, 10), mapped.sections.map { it.id })
    }

    @Test
    fun `a section listed by two modules appears once`() {
        val mapped = map(section(1, subsection(10), subsection(10)), section(2, subsection(10)), delegated(10))

        assertEquals(listOf(1, 10, 2), mapped.sections.map { it.id })
    }

    private fun map(vararg sections: CourseSectionDto) = CourseContentMapper.map(7, sections.toList(), "it")

    private fun module(id: Int, type: String, url: String? = "https://webeep.polimi.it/mod/$type/view.php?id=$id") =
        CourseModuleDto(id = id, name = "Module $id", modname = type, url = url)

    private fun subsection(sectionId: Int) = module(1000 + sectionId, "subsection").copy(customdata = """{"sectionid":$sectionId}""")

    private fun section(id: Int, vararg modules: CourseModuleDto) = CourseSectionDto(id = id, modules = modules.toList())

    private fun delegated(id: Int, vararg modules: CourseModuleDto) = section(id, *modules).copy(component = "mod_subsection")
}
