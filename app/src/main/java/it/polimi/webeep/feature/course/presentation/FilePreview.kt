package it.polimi.webeep.feature.course.presentation

import it.polimi.webeep.core.network.MoodleFileUrlBuilder
import it.polimi.webeep.navigation.FilePreviewTarget
import it.polimi.webeep.navigation.previewTargetFor
import java.net.URI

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

/** Where a tap on [file] of the course [courseId] leads. */
internal fun previewTargetFor(file: FileUiModel, courseId: Int): FilePreviewTarget =
    previewTargetFor(file.fileUrl, file.filename, file.mimeType, file.download.timeModified, courseId)
