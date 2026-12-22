package it.polimi.webeep.core.database.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Record of a file saved on the device, keyed by its name on disk.
 *
 * Deliberately without a foreign key to courses or contents: refreshing or leaving a course rewrites those tables, and
 * that must not delete the record of a file that is still on disk.
 *
 * @property fileKey which Moodle file this is; null for a copy that could not be matched to one.
 */
@Entity(
    tableName = "downloads",
    indices = [Index(value = ["fileKey"]), Index(value = ["courseId"])]
)
data class DownloadEntity(
    @PrimaryKey val localName: String,
    val fileKey: String?,
    val courseId: Int?,
    val displayName: String,
    val sizeBytes: Long,
    val timeModified: Long?,
    val downloadedAt: Long
)
