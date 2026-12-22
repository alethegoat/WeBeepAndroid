package it.polimi.webeep.feature.download.data

import androidx.work.Data
import androidx.work.workDataOf
import it.polimi.webeep.feature.download.domain.model.DownloadableFile

// Stored in WorkManager's queue: these keys must stay readable by the next version of the app.
private const val URL = "url"
private const val NAME = "name"
private const val SIZE = "size"
private const val TIME_MODIFIED = "time_modified"
private const val COURSE_ID = "course_id"
private const val UNKNOWN = -1L

/** The input of a download work; the URL is already free of tokens. */
internal fun DownloadableFile.toWorkData(): Data = workDataOf(
    URL to url,
    NAME to name,
    SIZE to (sizeBytes ?: UNKNOWN),
    TIME_MODIFIED to (timeModified ?: UNKNOWN),
    COURSE_ID to (courseId?.toLong() ?: UNKNOWN)
)

/** Reads back [toWorkData]; null when the data is not a download. */
internal fun Data.toDownloadableFile(): DownloadableFile? {
    val url = getString(URL) ?: return null
    val name = getString(NAME) ?: return null
    return DownloadableFile.of(
        url = url,
        name = name,
        sizeBytes = getLong(SIZE, UNKNOWN),
        timeModified = getLong(TIME_MODIFIED, UNKNOWN),
        courseId = getLong(COURSE_ID, UNKNOWN).takeIf { it != UNKNOWN }?.toInt()
    )
}
