package it.polimi.webeep.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.PrimaryKey

/**
 * When the cached content of a course was last fetched. A course without a row was never fetched since the table exists.
 *
 * @property lastSyncedAt when the content was last known to be up to date: a fetch, or a check that found nothing new.
 * @property lastFullSyncAt when the whole content was last fetched; 0 when only a version before 8 fetched it.
 */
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
data class CourseSyncMetaEntity(
    @PrimaryKey val courseId: Int,
    val lastSyncedAt: Long,
    @ColumnInfo(defaultValue = "0") val lastFullSyncAt: Long = 0
)
