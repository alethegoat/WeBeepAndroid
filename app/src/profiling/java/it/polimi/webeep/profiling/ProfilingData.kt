package it.polimi.webeep.profiling

import it.polimi.webeep.feature.course.domain.model.CourseSummary
import it.polimi.webeep.feature.course.presentation.CourseDetailContent
import it.polimi.webeep.feature.course.presentation.CourseDetailUiState
import it.polimi.webeep.feature.course.presentation.FileUiModel
import it.polimi.webeep.feature.course.presentation.ModuleUiModel
import it.polimi.webeep.feature.course.presentation.SectionUiModel
import it.polimi.webeep.feature.course.presentation.buildCourseListItems
import it.polimi.webeep.feature.course.presentation.courseHeaderOf
import it.polimi.webeep.feature.dashboard.presentation.CourseUiModel
import it.polimi.webeep.feature.dashboard.presentation.DashboardContent
import it.polimi.webeep.feature.dashboard.presentation.DashboardUiState
import it.polimi.webeep.feature.download.domain.model.DownloadableFile

private const val COURSE_COUNT = 30
private const val SECTION_COUNT = 8
private const val FILES_PER_FOLDER = 3
private const val MODULE_ID_STEP = 10
private const val FILE_SIZE = 204_800L

// Invented: the names only have to look like the real ones, so that they are parsed and drawn the same way.
private val subjects = listOf(
    "Mathematical Analysis",
    "Software Engineering",
    "Computer Architecture",
    "Databases",
    "Automatic Control",
    "Operating Systems"
)

private val courses = List(COURSE_COUNT) { index ->
    CourseUiModel(
        id = index + 1,
        shortname = "${index + 1}".padStart(6, '0'),
        fullname = "${index + 1}".padStart(6, '0') + " - ${subjects[index % subjects.size]} ${index + 1} (Rossi Mario) [2026-27]",
        progress = (index % 10) / 10f
    )
}

internal val profilingDashboardState = DashboardUiState(
    content = DashboardContent.Success(courses = courses, visibleCourses = courses),
    userName = "Mario Rossi"
)

private fun file(courseId: Int, name: String): FileUiModel {
    val url = "https://webeep.polimi.it/webservice/pluginfile.php/$courseId/mod_resource/content/1/$name"
    return FileUiModel(
        filename = name,
        filepath = "/",
        download = DownloadableFile.of(url, name, sizeBytes = FILE_SIZE, courseId = courseId),
        fileUrl = url,
        fileSize = FILE_SIZE,
        mimeType = null,
        meta = "PDF · 200 KB · 12 Dec"
    )
}

private fun sections(courseId: Int) = List(SECTION_COUNT) { index ->
    val base = index * MODULE_ID_STEP
    SectionUiModel(
        id = index + 1,
        name = "Week ${index + 1}",
        summary = "Material of week ${index + 1}",
        isExpanded = true,
        modules = listOf(
            ModuleUiModel(
                id = base + 1,
                name = "Slides ${index + 1}",
                type = "resource",
                iconUrl = null,
                description = "Read before the lecture",
                url = null,
                files = listOf(file(courseId, "slides${index + 1}.pdf"))
            ),
            ModuleUiModel(
                id = base + 2,
                name = "Exercises ${index + 1}",
                type = "folder",
                iconUrl = null,
                description = null,
                url = null,
                files = List(FILES_PER_FOLDER) { file(courseId, "exercise${index + 1}-${it + 1}.pdf") }
            ),
            ModuleUiModel(
                id = base + 3,
                name = "Recording ${index + 1}",
                type = "url",
                iconUrl = null,
                description = null,
                url = "https://example.org/recording/${index + 1}",
                files = emptyList(),
                browserHost = "example.org"
            )
        )
    )
}

internal fun profilingCourseState(courseId: Int): CourseDetailUiState {
    val course = courses.first { it.id == courseId }
    return CourseDetailUiState(
        courseId = courseId,
        header = courseHeaderOf(courseId, CourseSummary(course.fullname, imageUrl = null)),
        content = CourseDetailContent.Content(buildCourseListItems(sections(courseId), expandedFolders = emptySet(), query = ""))
    )
}
