package it.polimi.webeep.feature.course.presentation

import it.polimi.webeep.feature.course.domain.model.CourseSummary
import it.polimi.webeep.feature.download.domain.model.DownloadSnapshot
import it.polimi.webeep.feature.download.domain.model.DownloadState
import it.polimi.webeep.feature.download.domain.model.DownloadableFile
import it.polimi.webeep.feature.download.domain.model.DownloadedCopy

private const val PREVIEW_COURSE_NAME = "052537 - TECHNOLOGIES FOR INFORMATION SYSTEMS (TANCA LETIZIA) [2026-27]"

/** Sample course shared by the screen previews. */
private val previewSections = listOf(
    SectionUiModel(
        id = 1,
        name = "General",
        summary = "Welcome to the course",
        isExpanded = true,
        modules = listOf(
            ModuleUiModel(
                id = 10,
                name = "Syllabus",
                type = "resource",
                iconUrl = null,
                description = "Read before the first lecture",
                url = null,
                files = listOf(previewFile("syllabus.pdf", "/"))
            ),
            ModuleUiModel(
                id = 11,
                name = "Lecture notes",
                type = "folder",
                iconUrl = null,
                description = null,
                url = null,
                files = listOf(
                    previewFile("week1.pdf", "/Week 1/"),
                    previewFile("week2.pptx", "/Week 2/")
                )
            )
        )
    ),
    SectionUiModel(id = 2, name = "Exercises", summary = null, modules = emptyList(), isExpanded = true)
)

internal val previewExpandedFolders = setOf(folderRootKey(moduleId = 11), folderKey(moduleId = 11, fullPath = "/Week 1"))

private fun previewFile(name: String, path: String) = FileUiModel(
    filename = name,
    filepath = path,
    download = previewDownloadable(name),
    fileUrl = previewUrl(name),
    fileSize = 204_800L,
    mimeType = null,
    meta = "200.0 KB"
)

// A WeBeep file URL: anything else counts as a web link, which "download all" leaves out.
private fun previewUrl(name: String) = "https://webeep.polimi.it/webservice/pluginfile.php/1/mod_resource/content/1/$name"

private fun previewDownloadable(name: String) = DownloadableFile.of(previewUrl(name), name, sizeBytes = 204_800L)

/** One file on the device and one half way through, so the previews show both. */
private val previewDownloads = previewDownloadable("syllabus.pdf").let { saved ->
    DownloadSnapshot(
        active = mapOf(previewDownloadable("week2.pptx").key to DownloadState.Downloading(percent = 45)),
        copies = mapOf(saved.key to DownloadedCopy(saved.key, saved.localName, sizeBytes = 204_800L, timeModified = null))
    )
}

internal fun previewList(folders: Set<String> = emptySet(), query: String = "") = buildCourseListItems(previewSections, folders, query)

internal fun previewCourseState(content: CourseDetailContent, query: String = "", folders: Set<String> = emptySet()) = CourseDetailUiState(
    courseId = 1,
    header = courseHeaderOf(courseId = 1, summary = CourseSummary(PREVIEW_COURSE_NAME, imageUrl = null)),
    content = content,
    searchQuery = query,
    expandedFolders = folders,
    downloads = previewDownloads
)
