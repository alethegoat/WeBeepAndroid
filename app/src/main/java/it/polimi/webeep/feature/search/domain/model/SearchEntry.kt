package it.polimi.webeep.feature.search.domain.model

import it.polimi.webeep.feature.course.domain.model.FileResource

/**
 * Something inside a course that can be found by name.
 *
 * @property id unique among the entries of a visit; not stable when the course is downloaded again.
 * @property title what the course screen calls it.
 * @property alias another name it goes by, such as that of the file behind [title]; null when there is none.
 * @property place where it is in the course: the folder, or else the section. Blank when unknown.
 */
data class SearchEntry(
    val id: String,
    val courseId: Int,
    val title: String,
    val alias: String?,
    val place: String,
    val target: SearchTarget
)

/** What an entry is, with what it takes to open it. */
sealed interface SearchTarget {
    /** A file, shown in the app or in the browser when it is a link. */
    data class File(val file: FileResource) : SearchTarget

    /** A link module; [url] is token-free. */
    data class Link(val url: String) : SearchTarget

    /** A folder, which has no page of its own in the app: the course does. */
    data object Folder : SearchTarget

    /** An activity of the Moodle type [modName] with its page on WeBeep; [url] is token-free. */
    data class Activity(val modName: String, val url: String) : SearchTarget
}
