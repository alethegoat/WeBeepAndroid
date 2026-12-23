package it.polimi.webeep.feature.course.data

import it.polimi.webeep.core.common.MoodleText
import it.polimi.webeep.core.database.entity.CourseModuleEntity
import it.polimi.webeep.core.database.entity.CourseSectionEntity
import it.polimi.webeep.core.database.entity.ModuleContentEntity
import it.polimi.webeep.core.network.MoodleFileUrlBuilder
import it.polimi.webeep.core.network.dto.CourseModuleDto
import it.polimi.webeep.core.network.dto.CourseSectionDto
import it.polimi.webeep.core.network.dto.ModuleContentDto
import it.polimi.webeep.feature.course.domain.model.FileResource
import it.polimi.webeep.feature.course.domain.model.Module
import it.polimi.webeep.feature.course.domain.model.ModuleType
import it.polimi.webeep.feature.course.domain.model.Section

/**
 * Single mapping from Moodle course-content DTOs to domain models and Room entities.
 * URLs are always persisted without auth query parameters.
 */
object CourseContentMapper {

    // File names must not depend on the language of the UI: they name the local copies and are what the background sync
    // compares, so changing them would lose downloads and announce old files as new.
    private const val FILE_NAME_LANGUAGE = "it"

    /** The same content in the three shapes callers need: domain [sections] and the Room entities to persist. */
    data class MappedCourseContent(
        val sections: List<Section>,
        val sectionEntities: List<CourseSectionEntity>,
        val moduleEntities: List<CourseModuleEntity>,
        val contentEntities: List<ModuleContentEntity>
    )

    /**
     * Maps [sectionDtos] of [courseId] in the order they are shown (see [inSubsectionOrder]). Labels and activities without a
     * page are left out. Names, summaries and descriptions are taken in [language] when Moodle provides more than one. Pure
     * and thread-agnostic; callers pick the dispatcher.
     */
    fun map(courseId: Int, sectionDtos: List<CourseSectionDto>, language: String): MappedCourseContent {
        val sections = inSubsectionOrder(sectionDtos).mapIndexed { index, dto -> mapSection(dto, index, language) }
        return MappedCourseContent(
            sections = sections,
            sectionEntities = sections.map { toSectionEntity(courseId, it) },
            moduleEntities = sections.flatMap { section ->
                section.modules.mapIndexed { position, module -> toModuleEntity(section.id, module, position) }
            },
            contentEntities = sections.flatMap { section ->
                section.modules.flatMap { module -> module.files.map { toContentEntity(module.id, it) } }
            }
        )
    }

    private fun mapSection(sectionDto: CourseSectionDto, position: Int, language: String) = Section(
        id = sectionDto.id,
        name = MoodleText.parse(sectionDto.name, language),
        summary = MoodleText.resolveLanguage(sectionDto.summary, language),
        sectionNumber = position,
        modules = sectionDto.modules
            .filter(::isListed)
            .map { mapModule(it, language) }
    )

    // An activity without a page is one the user may not open yet.
    private fun isListed(module: CourseModuleDto): Boolean = when (module.modname) {
        in ModuleType.FileBearing, in ModuleType.Link -> true
        in ModuleType.Activity -> !module.url.isNullOrBlank()
        else -> false
    }

    private fun mapModule(moduleDto: CourseModuleDto, language: String): Module {
        val finalUrl = (linkTarget(moduleDto) ?: moduleDto.url)?.let { MoodleFileUrlBuilder.stripAuthFromUrl(it) }
        val iconUrl = moduleDto.modicon
            ?.let { MoodleFileUrlBuilder.stripAuthFromUrl(it) }
            ?.takeIf { it.isNotBlank() }

        return Module(
            id = moduleDto.id,
            name = MoodleText.parse(moduleDto.name, language),
            modName = moduleDto.modname,
            iconUrl = iconUrl,
            description = MoodleText.resolveLanguage(moduleDto.description, language),
            url = finalUrl,
            files = mapFiles(moduleDto)
        )
    }

    private fun mapFiles(moduleDto: CourseModuleDto): List<FileResource> {
        // Whatever Moodle attaches to them, activities are opened on WeBeep.
        if (moduleDto.modname in ModuleType.Activity) return emptyList()
        val files = if (moduleDto.modname in ModuleType.FileBearing) {
            moduleDto.contents
                ?.filter { content -> content.type != "dir" && !isPhantomIndex(content) }
                ?.map(::toFileResource)
                .orEmpty()
        } else {
            emptyList()
        }
        // A module without files still opens its own page as a pseudo-file.
        return if (files.isEmpty() && !moduleDto.url.isNullOrBlank()) listOf(pageFile(moduleDto, moduleDto.url)) else files
    }

    // File names are raw in Moodle, not escaped: they stay byte-for-byte because they also name local copies and identify
    // files in the background sync diff.
    private fun toFileResource(contentDto: ModuleContentDto) = FileResource(
        filename = MoodleText.resolveLanguage(contentDto.filename ?: "untitled", FILE_NAME_LANGUAGE),
        filepath = contentDto.filepath ?: "/",
        fileUrl = MoodleFileUrlBuilder.stripAuthFromUrl(contentDto.fileurl ?: ""),
        fileSize = contentDto.filesize,
        mimeType = contentDto.mimetype,
        timeModified = contentDto.timemodified
    )

    private fun pageFile(moduleDto: CourseModuleDto, url: String) = FileResource(
        filename = MoodleText.parse(moduleDto.name, FILE_NAME_LANGUAGE),
        filepath = "/",
        fileUrl = MoodleFileUrlBuilder.stripAuthFromUrl(url),
        fileSize = 0L,
        mimeType = "text/html",
        timeModified = 0L
    )

    private fun linkTarget(moduleDto: CourseModuleDto): String? = if (moduleDto.modname in ModuleType.Link) {
        moduleDto.contents
            ?.firstOrNull { it.type == "url" || !it.fileurl.isNullOrBlank() }
            ?.fileurl
    } else {
        null
    }

    private fun toSectionEntity(courseId: Int, section: Section) = CourseSectionEntity(
        id = section.id,
        courseId = courseId,
        name = section.name,
        summary = section.summary,
        section = section.sectionNumber,
        visible = true
    )

    private fun toModuleEntity(sectionId: Int, module: Module, position: Int) = CourseModuleEntity(
        id = module.id,
        sectionId = sectionId,
        name = module.name,
        modName = module.modName,
        iconUrl = module.iconUrl,
        description = module.description,
        url = module.url,
        position = position
    )

    private fun toContentEntity(moduleId: Int, file: FileResource) = ModuleContentEntity(
        moduleId = moduleId,
        filename = file.filename,
        filepath = file.filepath,
        fileUrl = MoodleFileUrlBuilder.stripAuthFromUrl(file.fileUrl),
        fileSize = file.fileSize,
        mimeType = file.mimeType,
        timeModified = file.timeModified
    )

    private fun isPhantomIndex(content: ModuleContentDto): Boolean = content.filename.equals("index.html", ignoreCase = true) &&
        (content.filesize <= 0L || content.fileurl.isNullOrBlank())
}
