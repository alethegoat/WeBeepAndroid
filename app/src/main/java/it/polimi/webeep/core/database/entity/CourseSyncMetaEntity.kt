package it.polimi.webeep.core.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.PrimaryKey

/** When the cached content of a course was last fetched. A course without a row was never fetched since the table exists. */
@Entity(
    tableName = "course_sync_meta",
    foreignKeys = [
        ForeignKey(
            entity = CourseEntity::class,
            parentColumns = ["id"],
            childColumns = ["courseId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class CourseSyncMetaEntity(@PrimaryKey val courseId: Int, val lastSyncedAt: Long)
