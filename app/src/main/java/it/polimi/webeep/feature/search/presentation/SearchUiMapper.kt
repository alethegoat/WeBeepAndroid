package it.polimi.webeep.feature.search.presentation

import it.polimi.webeep.core.common.CourseTitleParser
import it.polimi.webeep.feature.course.domain.model.FileResource
import it.polimi.webeep.feature.course.presentation.browserHostOf
import it.polimi.webeep.feature.dashboard.domain.model.Course
import it.polimi.webeep.feature.download.domain.model.DownloadSnapshot
import it.polimi.webeep.feature.download.domain.model.DownloadableFile
import it.polimi.webeep.feature.search.domain.matchesOf
import it.polimi.webeep.feature.search.domain.model.CourseEntry
import it.polimi.webeep.feature.search.domain.model.Matches
import it.polimi.webeep.feature.search.domain.model.SearchResults
import it.polimi.webeep.feature.search.domain.model.SearchTarget

private const val SEPARATOR = " · "

/** The rows of the results of [query], without the state of the downloads (see [withDownloads]). */
internal fun SearchResults.toContent(query: String): SearchContent = if (isEmpty) {
    SearchContent.NoMatches
} else {
    SearchContent.Found(
        query = query,
        courses = courses.toGroup { it.toRow(query) },
        materials = materials.toGroup { it.toRow(query) },
        activities = activities.toGroup { it.toRow(query) }
    )
}

private fun <T, R> Matches<T>.toGroup(toRow: (T) -> R) = SearchGroup(rows = best.map(toRow), moreCount = total - best.size)

private fun Course.toRow(query: String): CourseRow {
    val title = CourseTitleParser.parse(fullname)
    return CourseRow(
        courseId = id,
        title = marked(title.name, query),
        details = marked(listOfNotNull(title.code, title.teacher, title.academicYear).joinToString(SEPARATOR), query)
    )
}

private fun CourseEntry.toRow(query: String): EntryRow {
    val title = marked(entry.title, query)
    // A row found by its other name has to show it, or it would seem to have nothing to do with the query.
    val alias = entry.alias?.takeIf { it != entry.place && title.marks.isEmpty() && matchesOf(query, it).isNotEmpty() }
    val details = listOfNotNull(alias, CourseTitleParser.parse(course.fullname).name, entry.place.ifBlank { null })
    return EntryRow(
        id = entry.id,
        courseId = entry.courseId,
        title = title,
        details = marked(details.joinToString(SEPARATOR), query),
        target = entry.target,
        browserHost = when (val target = entry.target) {
            is SearchTarget.Link -> browserHostOf(target.url)
            is SearchTarget.File -> browserHostOf(target.file.fileUrl)
            is SearchTarget.Activity, SearchTarget.Folder -> null
        }
    )
}

private fun marked(text: String, query: String) = MarkedText(text, matchesOf(query, text))

/** These rows with the state of the download of each file. */
internal fun SearchContent.withDownloads(snapshot: DownloadSnapshot): SearchContent = when (this) {
    is SearchContent.Found -> copy(materials = materials.copy(rows = materials.rows.map { it.withDownload(snapshot) }))
    else -> this
}

private fun EntryRow.withDownload(snapshot: DownloadSnapshot): EntryRow {
    val file = (target as? SearchTarget.File)?.file?.takeIf { browserHost == null } ?: return this
    return copy(download = snapshot.stateOf(file.toDownload(courseId)))
}

private fun FileResource.toDownload(courseId: Int) = DownloadableFile.of(fileUrl, filename, fileSize, timeModified, courseId)
