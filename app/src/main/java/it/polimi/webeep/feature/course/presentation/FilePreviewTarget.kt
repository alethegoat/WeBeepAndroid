package it.polimi.webeep.feature.course.presentation

import it.polimi.webeep.core.network.MoodleFileUrlBuilder
import it.polimi.webeep.navigation.FileViewer
import java.net.URI

/** Where tapping a file in a course leads. */
sealed interface FilePreviewTarget {
    /** A web link outside WeBeep: a Custom Tab, with no viewer flash on the way. */
    data class ExternalLink(val url: String) : FilePreviewTarget

    /** The in-app viewer. */
    data class Viewer(val route: FileViewer) : FilePreviewTarget
}

/**
 * The site a tap on [url] opens in the browser, without "www.", or null when it stays in the app. Empty when the URL
 * has no site to name.
 */
internal fun browserHostOf(url: String): String? {
    val stripped = MoodleFileUrlBuilder.stripAuthFromUrl(url)
    if (!MoodleFileUrlBuilder.isExternalWebLink(stripped)) return null
    val uri = URI(stripped)
    // `host` is null for names Java finds irregular, such as those with an underscore.
    val host = uri.host ?: uri.rawAuthority.orEmpty().substringAfterLast('@').substringBefore(':')
    return if (host.startsWith("www.", ignoreCase = true)) host.drop("www.".length) else host
}

/**
 * Decides how to preview [file]. The URL is stripped of any token here, before it can
 * end up in a route or a Custom Tab.
 */
fun previewTargetFor(file: FileUiModel, courseId: Int): FilePreviewTarget {
    val url = MoodleFileUrlBuilder.stripAuthFromUrl(file.fileUrl)
    return if (MoodleFileUrlBuilder.isExternalWebLink(url)) {
        FilePreviewTarget.ExternalLink(url)
    } else {
        FilePreviewTarget.Viewer(
            FileViewer(
                url = url,
                title = file.filename,
                mimeType = file.mimeType,
                courseId = courseId,
                timeModified = file.download.timeModified
            )
        )
    }
}
