package it.polimi.webeep.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import it.polimi.webeep.core.database.entity.CourseEntity
import kotlinx.coroutines.flow.Flow

/** Enrolled courses. Deleting a course cascades to its sections, modules and files. */
@Dao
interface CourseDao {

    /** All courses ordered by name; re-emits on every change. */
    @Query("SELECT * FROM courses ORDER BY fullname ASC")
    fun getAllCourses(): Flow<List<CourseEntity>>

    /** The newest sync time among the cached courses, which are all written together; `null` without courses. */
    @Query("SELECT MAX(lastSyncTimestamp) FROM courses")
    fun getLastSyncTimestamp(): Flow<Long?>

    /** Inserts a new course; returns -1 and leaves the row untouched if the id already exists. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCourse(course: CourseEntity): Long

    /** Updates the row with the same id. */
    @Update
    suspend fun updateCourse(course: CourseEntity)

    /** Deletes the given courses and, by cascade, their contents. */
    @Query("DELETE FROM courses WHERE id IN (:courseIds)")
    suspend fun deleteCoursesByIds(courseIds: List<Int>)

    /** Ids of every cached course. */
    @Query("SELECT id FROM courses")
    suspend fun getAllCourseIds(): List<Int>

    /** Every course, once. */
    @Query("SELECT * FROM courses")
    suspend fun getCoursesOnce(): List<CourseEntity>

    /** Stamps every course with the time the list was fetched. */
    @Query("UPDATE courses SET lastSyncTimestamp = :timestamp")
    suspend fun updateLastSyncTimestamp(timestamp: Long)

    /**
     * Updates in place to avoid triggering cascade delete on sections; deletes only courses that disappeared remotely.
     * Rows that did not change are not rewritten: the time of the fetch is stamped on all of them at once.
     */
    @Transaction
    suspend fun replaceAllCourses(courses: List<CourseEntity>) {
        val stored = getCoursesOnce().associateBy { it.id }
        val newIds = courses.map { it.id }.toSet()

        val toDelete = stored.keys - newIds
        if (toDelete.isNotEmpty()) {
            deleteCoursesByIds(toDelete.toList())
        }

        for (course in courses) {
            val old = stored[course.id]
            if (old?.copy(lastSyncTimestamp = course.lastSyncTimestamp) == course) continue
            val id = insertCourse(course)
            if (id == -1L) {
                updateCourse(course)
            }
        }
        courses.maxOfOrNull { it.lastSyncTimestamp }?.let { updateLastSyncTimestamp(it) }
    }

    /**
     * [replaceAllCourses] if [isStillWanted], asked inside the transaction: a logout forgets the session first and empties the
     * tables next, so an answer that arrives in between is either refused here or wiped with the rest.
     *
     * @return whether the list was replaced.
     */
    @Transaction
    suspend fun replaceAllCoursesIf(courses: List<CourseEntity>, isStillWanted: suspend () -> Boolean): Boolean {
        if (!isStillWanted()) return false
        replaceAllCourses(courses)
        return true
    }

    /** Marks or unmarks a course as a favourite, leaving the rest of its row alone. */
    @Query("UPDATE courses SET isFavourite = :favourite WHERE id = :courseId")
    suspend fun setFavourite(courseId: Int, favourite: Boolean)

    /** The cached course, or `null` if absent. */
    @Query("SELECT * FROM courses WHERE id = :courseId")
    suspend fun getCourseById(courseId: Int): CourseEntity?
}
