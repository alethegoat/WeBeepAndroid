package it.polimi.webeep.feature.download.domain.model

import it.polimi.webeep.core.common.FileUtils
import it.polimi.webeep.core.common.stripAuthFromUrl
import it.polimi.webeep.feature.download.domain.downloadKeyOf

private const val MAX_LOCAL_NAME_LENGTH = 120

/** Suffix of an unfinished download on disk: a finished file must not end with it. */
private const val PARTIAL_SUFFIX = ".part"

/**
 * A Moodle file that can be saved on the device. It never holds a token: build it with [of], which strips the URL.
 *
 * @property sizeBytes null when Moodle does not say.
 * @property timeModified when the file last changed on Moodle, null when unknown.
 */
@ConsistentCopyVisibility
data class DownloadableFile private constructor(
    val url: String,
    val name: String,
    val sizeBytes: Long?,
    val timeModified: Long?,
    val courseId: Int?
) {
    /** Which file this is, stable across edits (see [downloadKeyOf]). */
    val key: String = downloadKeyOf(url)

    /** Name of the copy on disk; it includes a hash of the URL, revision included, so it names one version. */
    val localName: String = localNameOf(name, url)

    /** Factory. */
    companion object {
        /** Strips [url] of any token and treats non-positive sizes and times as unknown. */
        fun of(url: String, name: String, sizeBytes: Long? = null, timeModified: Long? = null, courseId: Int? = null) = DownloadableFile(
            url = stripAuthFromUrl(url),
            name = name,
            sizeBytes = sizeBytes?.takeIf { it > 0 },
            timeModified = timeModified?.takeIf { it > 0 },
            courseId = courseId
        )

        private fun localNameOf(name: String, url: String): String {
            val local = FileUtils.sanitizeFileName(FileUtils.buildLocalFileName(name, url)).take(MAX_LOCAL_NAME_LENGTH)
            return if (local.endsWith(PARTIAL_SUFFIX)) "${local}_" else local
        }
    }
}
