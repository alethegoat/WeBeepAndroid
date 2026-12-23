package it.polimi.webeep.core.database.dao

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import it.polimi.webeep.core.database.entity.CourseChangeEntity
import kotlinx.coroutines.flow.Flow

/** A change with the name of its course and the cached file it is about; [fileUrl] is null when the file is no longer in the course. */
data class CourseChangeWithFile(
    @Embedded val change: CourseChangeEntity,
    val courseName: String,
    val fileUrl: String?,
    val fileSize: Long?,
    val mimeType: String?,
    val timeModified: Long?
)

/** How many changes of a course the user has not seen. */
data class UnseenChanges(val courseId: Int, val count: Int)

/** The files the background sync found new or updated. Leaving a course deletes its rows. */
@Dao
abstract class CourseChangeDao {

    /** Every change, newest first; re-emits when a change, a course or a cached file does. */
    @Query(
        "SELECT n.*, courses.fullname AS courseName, f.fileUrl, f.fileSize, f.mimeType, f.timeModified FROM course_changes n " +
            "INNER JOIN courses ON courses.id = n.courseId " +
            // Moodle can list the same name twice in a folder: one of them is enough.
            "LEFT JOIN module_contents f ON f.id = (SELECT MIN(c.id) FROM module_contents c " +
            "WHERE c.moduleId = n.moduleId AND c.filename = n.filename AND COALESCE(c.filepath, '/') = n.filepath) " +
            "ORDER BY n.detectedAt DESC, courses.fullname, n.id"
    )
    abstract fun observeAll(): Flow<List<CourseChangeWithFile>>

    /** The courses with changes the user has not seen. */
    @Query("SELECT courseId, COUNT(*) AS count FROM course_changes WHERE seenAt IS NULL GROUP BY courseId")
    abstract fun observeUnseenCounts(): Flow<List<UnseenChanges>>

    /** The changes of [courseId] the user has not seen. */
    @Query("SELECT * FROM course_changes WHERE courseId = :courseId AND seenAt IS NULL")
    abstract fun observeUnseen(courseId: Int): Flow<List<CourseChangeEntity>>

    /** Marks as seen those of [ids] that are not yet; at most a few hundred ids, SQLite's limit. */
    @Query("UPDATE course_changes SET seenAt = :seenAt WHERE id IN (:ids) AND seenAt IS NULL")
    abstract suspend fun markSeen(ids: List<Long>, seenAt: Long)

    @Query("SELECT * FROM course_changes WHERE seenAt IS NULL")
    protected abstract suspend fun getUnseen(): List<CourseChangeEntity>

    @Query("SELECT id FROM courses")
    protected abstract suspend fun getCourseIds(): List<Int>

    // Replaces the row of the same file, under a new id: marking the old one as seen must not hide the new change.
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    protected abstract suspend fun insert(changes: List<CourseChangeEntity>)

    @Query("DELETE FROM course_changes WHERE detectedAt < :time")
    protected abstract suspend fun deleteOlderThan(time: Long)

    /**
     * Adds [changes] and deletes the rows older than [forgetBefore]. A file added and then updated before the user saw it is
     * still a new file for them. Changes of courses that are gone, as after a logout, are left out.
     */
    @Transaction
    open suspend fun record(changes: List<CourseChangeEntity>, forgetBefore: Long) {
        deleteOlderThan(forgetBefore)
        val courseIds = getCourseIds().toSet()
        val stillNew = getUnseen().filter { it.type == CourseChangeEntity.ADDED }.map { it.file() }.toSet()
        insert(
            changes
                .filter { it.courseId in courseIds }
                .map { if (it.file() in stillNew) it.copy(type = CourseChangeEntity.ADDED) else it }
        )
    }

    private fun CourseChangeEntity.file() = listOf(courseId, moduleId, filepath, filename)
}
