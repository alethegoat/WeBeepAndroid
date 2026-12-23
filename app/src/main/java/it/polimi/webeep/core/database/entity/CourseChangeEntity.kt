package it.polimi.webeep.core.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Row of a file that the background sync found new or updated. One row per file: a later change of the same file replaces it.
 * The file is identified as the sync does, by module, path and name, so the row outlives a refresh of the course content.
 *
 * @property type [ADDED] or [UPDATED]. Stored on installed apps: the values must not change.
 * @property detectedAt when the sync found the change, in epoch milliseconds.
 * @property seenAt when the user was shown it, or null.
 */
@Entity(
    tableName = "course_changes",
    foreignKeys = [
        ForeignKey(
            entity = CourseEntity::class,
            parentColumns = ["id"],
            childColumns = ["courseId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["courseId", "moduleId", "filepath", "filename"], unique = true)]
)
data class CourseChangeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val courseId: Int,
    val moduleId: Int,
    val filepath: String,
    val filename: String,
    val type: String,
    val detectedAt: Long,
    val seenAt: Long? = null
) {
    /** The values of [type]. */
    companion object {
        /** The file is new in the course. */
        const val ADDED = "ADDED"

        /** The file was there already and has been modified. */
        const val UPDATED = "UPDATED"
    }
}
