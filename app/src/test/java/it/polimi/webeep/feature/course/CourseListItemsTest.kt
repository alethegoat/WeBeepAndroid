package it.polimi.webeep.feature.course

import it.polimi.webeep.core.ui.components.GroupPosition
import it.polimi.webeep.feature.course.presentation.CourseListItem
import it.polimi.webeep.feature.course.presentation.FileUiModel
import it.polimi.webeep.feature.course.presentation.ModuleKind
import it.polimi.webeep.feature.course.presentation.ModuleUiModel
import it.polimi.webeep.feature.course.presentation.SectionUiModel
import it.polimi.webeep.feature.course.presentation.buildCourseListItems
import it.polimi.webeep.feature.course.presentation.folderKey
import it.polimi.webeep.feature.course.presentation.folderRootKey
import it.polimi.webeep.feature.download.domain.model.DownloadableFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CourseListItemsTest {

    private val folder = ModuleUiModel(
        id = 30,
        name = "Materiale",
        type = "folder",
        iconUrl = null,
        description = null,
        url = null,
        files = listOf(
            file("readme.txt", "/"),
            file("sol1.pdf", "/Esercizi/Soluzioni/")
        )
    )

    private val singleFile = ModuleUiModel(
        id = 31,
        name = "Slide",
        type = "resource",
        iconUrl = null,
        description = null,
        url = null,
        files = listOf(file("slide.pdf", "/"))
    )

    private val multiFile = ModuleUiModel(
        id = 32,
        name = "Esercitazioni",
        type = "resource",
        iconUrl = null,
        description = null,
        url = null,
        files = listOf(file("es1.pdf", "/"), file("es2.pdf", "/"))
    )

    private val sections = listOf(
        SectionUiModel(id = 1, name = "Lezioni", summary = null, modules = listOf(folder, singleFile), isExpanded = true),
        SectionUiModel(id = 2, name = "Esercitazioni", summary = null, modules = listOf(multiFile), isExpanded = false),
        SectionUiModel(id = 3, name = "Avvisi", summary = null, modules = emptyList(), isExpanded = true)
    )

    @Test
    fun collapsedFolderShowsOnlyModules() {
        val items = buildCourseListItems(sections, expandedFolders = emptySet(), query = "").items

        assertEquals(
            listOf("section:1", "module:30", "module:31", "section:2", "section:3", "section-empty:3"),
            items.map { it.key }
        )
        val folderRow = items[1] as CourseListItem.Module
        assertEquals(ModuleKind.FOLDER, folderRow.kind)
        assertFalse(folderRow.isFolderExpanded)
    }

    @Test
    fun positionsRoundOnlyTheEdgesOfEachSection() {
        val items = buildCourseListItems(sections, expandedFolders = emptySet(), query = "").items

        assertEquals(
            listOf(
                GroupPosition.TOP,
                GroupPosition.MIDDLE,
                GroupPosition.BOTTOM,
                GroupPosition.SINGLE,
                GroupPosition.TOP,
                GroupPosition.BOTTOM
            ),
            items.map { it.position }
        )
    }

    @Test
    fun openFoldersAddTheirTreeWithDepth() {
        val items = buildCourseListItems(
            sections,
            expandedFolders = setOf(folderRootKey(30), folderKey(30, "/Esercizi")),
            query = ""
        ).items

        val keys = items.map { it.key }
        assertEquals(
            listOf(
                "section:1",
                "module:30",
                "file:30:/readme.txt",
                "folder:30:/Esercizi",
                "folder:30:/Esercizi/Soluzioni",
                "module:31"
            ),
            keys.take(6)
        )
        val nested = items[4] as CourseListItem.Subfolder
        assertEquals(2, nested.depth)
        assertFalse(nested.isExpanded)
    }

    @Test
    fun multiFileModulesAlwaysListTheirFiles() {
        val expanded = sections.map { it.copy(isExpanded = true) }

        val keys = buildCourseListItems(expanded, expandedFolders = emptySet(), query = "").items.map { it.key }

        assertTrue("file:32:/es1.pdf" in keys)
        assertTrue("file:32:/es2.pdf" in keys)
    }

    @Test
    fun searchOpensTheFoldersLeadingToMatches() {
        val content = buildCourseListItems(sections, expandedFolders = emptySet(), query = "sol1")

        assertEquals(
            listOf(
                "section:1",
                "module:30",
                // A matching module keeps its whole tree, as before flattening.
                "file:30:/readme.txt",
                "folder:30:/Esercizi",
                "folder:30:/Esercizi/Soluzioni",
                "file:30:/Esercizi/Soluzioni/sol1.pdf"
            ),
            content.items.map { it.key }
        )
        assertFalse(content.noMatches)
    }

    @Test
    fun searchWithoutResultsReportsNoMatches() {
        val content = buildCourseListItems(sections, expandedFolders = emptySet(), query = "zzz")

        assertTrue(content.items.isEmpty())
        assertTrue(content.noMatches)
    }

    private fun headerCounts(sections: List<SectionUiModel>) = buildCourseListItems(sections, expandedFolders = emptySet(), query = "")
        .items.filterIsInstance<CourseListItem.SectionHeader>().map { it.fileCount }

    @Test
    fun `a section counts its files, also those in closed and nested folders`() {
        // Two files in the folder, one of them two folders down, one single file and two in the multi-file module.
        val section = SectionUiModel(id = 1, name = "S", summary = null, modules = listOf(folder, singleFile, multiFile))

        assertEquals(listOf(5), headerCounts(listOf(section)))
    }

    @Test
    fun `a section does not count links`() {
        val link = singleFile.copy(id = 40, type = "url")
        val leaving = singleFile.copy(id = 41, files = listOf(file("page", "/").copy(opensBrowser = true)))
        val section = SectionUiModel(id = 1, name = "S", summary = null, modules = listOf(singleFile, link, leaving))
        val onlyLinks = section.copy(id = 2, modules = listOf(link, leaving))

        assertEquals(listOf(1, 0, 0), headerCounts(listOf(section, onlyLinks, section.copy(id = 3, modules = emptyList()))))
    }

    @Test
    fun duplicateFilesGetDistinctKeys() {
        val duplicated = listOf(
            sections.first().copy(
                modules = listOf(multiFile.copy(files = listOf(file("es1.pdf", "/"), file("es1.pdf", "/"))))
            )
        )

        val keys = buildCourseListItems(duplicated, expandedFolders = emptySet(), query = "").items.map { it.key }

        assertEquals(keys.size, keys.toSet().size)
    }

    private fun file(name: String, path: String) = FileUiModel(
        filename = name,
        filepath = path,
        download = DownloadableFile.of("https://example.com/f", name),
        fileUrl = "https://example.invalid$path$name",
        fileSize = 1L,
        mimeType = null,
        meta = "1 B"
    )

    /** A file of its own on WeBeep, unlike those of [file], which all share one external URL. */
    private fun pluginFile(name: String) = file(name, "/").copy(
        download = DownloadableFile.of("https://webeep.polimi.it/webservice/pluginfile.php/1/$name", name)
    )

    @Test
    fun foldersAndSectionsListWhatCanBeDownloaded() {
        val folder = folder.copy(files = listOf(pluginFile("readme.txt"), pluginFile("sol1.pdf")))
        val singleFile = singleFile.copy(files = listOf(pluginFile("slide.pdf")))
        val link = singleFile.copy(id = 40, type = "url", files = listOf(pluginFile("page.pdf")))
        val external = singleFile.copy(
            id = 41,
            files = listOf(file("a.pdf", "/").copy(download = DownloadableFile.of("https://example.com/a.pdf", "a.pdf")))
        )
        val repeated = singleFile.copy(id = 42)
        val section = SectionUiModel(
            id = 1,
            name = "S",
            summary = null,
            modules = listOf(folder, singleFile, repeated, link, external),
            isExpanded = true
        )

        val items = buildCourseListItems(listOf(section), expandedFolders = emptySet(), query = "").items

        val header = items.first() as CourseListItem.SectionHeader
        assertEquals(listOf("readme.txt", "sol1.pdf", "slide.pdf"), header.downloads.map { it.name })
        val modules = items.filterIsInstance<CourseListItem.Module>().associateBy { it.module.id }
        assertEquals(listOf("readme.txt", "sol1.pdf"), modules.getValue(30).downloads.map { it.name })
        assertTrue(modules.getValue(31).downloads.isEmpty())
    }

    @Test
    fun nothingIsOfferedForDownloadWhileSearching() {
        val items = buildCourseListItems(sections, expandedFolders = emptySet(), query = "Materiale").items

        assertTrue((items.first() as CourseListItem.SectionHeader).downloads.isEmpty())
        assertTrue(items.filterIsInstance<CourseListItem.Module>().all { it.downloads.isEmpty() })
    }

    private fun activity(id: Int, type: String) = ModuleUiModel(
        id = id,
        name = "Consegna $id",
        type = type,
        iconUrl = null,
        description = null,
        url = "https://webeep.polimi.it/mod/$type/view.php?id=$id",
        files = emptyList()
    )

    @Test
    fun activitiesAreRowsThatCountNoFilesAndOfferNoDownload() {
        val section = SectionUiModel(
            id = 1,
            name = "S",
            summary = null,
            modules = listOf(activity(50, "assign"), activity(51, "a_type_of_tomorrow")),
            isExpanded = true
        )

        val items = buildCourseListItems(listOf(section), expandedFolders = emptySet(), query = "").items

        assertEquals(listOf("section:1", "module:50", "module:51"), items.map { it.key })
        val header = items.first() as CourseListItem.SectionHeader
        assertEquals(0, header.fileCount)
        assertTrue(header.downloads.isEmpty())
        val rows = items.filterIsInstance<CourseListItem.Module>()
        assertTrue(rows.all { it.kind == ModuleKind.ACTIVITY && it.downloads.isEmpty() })
    }

    @Test
    fun searchFindsActivitiesByName() {
        val section = SectionUiModel(
            id = 1,
            name = "S",
            summary = null,
            modules = listOf(singleFile, activity(50, "quiz")),
            isExpanded = false
        )

        val items = buildCourseListItems(listOf(section), expandedFolders = emptySet(), query = "consegna 50").items

        assertEquals(listOf("section:1", "module:50"), items.map { it.key })
    }
}
