package it.polimi.webeep.feature.course.presentation

import androidx.compose.runtime.Immutable
import it.polimi.webeep.core.common.CourseTitle
import it.polimi.webeep.feature.download.domain.model.DownloadableFile
import it.polimi.webeep.feature.sync.domain.model.ChangeType

/** What the header says about the course. */
@Immutable
data class CourseHeaderUiModel(
    /** Null when the course is not cached: the screen then shows a localized placeholder. */
    val title: CourseTitle?,
    /** Key of the generated cover, the same as on the card of the course. */
    val artKey: String,
    val imageUrl: String? = null
)

/** A section as shown on screen; [isExpanded] is forced on while a search matches it. */
@Immutable
data class SectionUiModel(
    val id: Int,
    val name: String,
    val summary: String?,
    val modules: List<ModuleUiModel>,
    val isExpanded: Boolean = false
)

/** A module as shown on screen; [type] is the Moodle module type. */
@Immutable
data class ModuleUiModel(
    val id: Int,
    val name: String,
    val type: String,
    val iconUrl: String?,
    val description: String?,
    val url: String?,
    val files: List<FileUiModel>,
    /** For a link module that leaves the app, the site it leads to; null otherwise. */
    val browserHost: String? = null
)

/** A file as shown on screen. [download] is what the download feature needs to save it; [fileUrl] is token-free. */
@Immutable
data class FileUiModel(
    val filename: String,
    val filepath: String,
    val download: DownloadableFile,
    val fileUrl: String,
    val fileSize: Long,
    val mimeType: String?,
    /** Second line of the row: type, size and date, or the site of a link that leaves the app. */
    val meta: String,
    /** Tapping it leaves the app, so there is nothing to download. */
    val opensBrowser: Boolean = false,
    /** Set while the file is news to the user. */
    val change: ChangeType? = null
)
