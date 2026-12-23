package it.polimi.webeep.navigation

import it.polimi.webeep.core.network.MoodleFileUrlBuilder

/** Where tapping a file leads. */
sealed interface FilePreviewTarget {
    /** A web link outside WeBeep: a Custom Tab, with no viewer flash on the way. */
    data class ExternalLink(val url: String) : FilePreviewTarget

    /** The in-app viewer. */
    data class Viewer(val route: FileViewer) : FilePreviewTarget
}

/**
 * Decides how to preview the file at [url]. The URL is stripped of any token here, before it can end up in a route or a
 * Custom Tab.
 */
fun previewTargetFor(url: String, filename: String, mimeType: String?, timeModified: Long?, courseId: Int): FilePreviewTarget {
    val cleanUrl = MoodleFileUrlBuilder.stripAuthFromUrl(url)
    return if (MoodleFileUrlBuilder.isExternalWebLink(cleanUrl)) {
        FilePreviewTarget.ExternalLink(cleanUrl)
    } else {
        FilePreviewTarget.Viewer(
            FileViewer(url = cleanUrl, title = filename, mimeType = mimeType, courseId = courseId, timeModified = timeModified)
        )
    }
}
