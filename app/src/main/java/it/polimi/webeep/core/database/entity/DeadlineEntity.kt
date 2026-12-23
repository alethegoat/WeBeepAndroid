package it.polimi.webeep.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Row of something the user has to do by a date. There is no foreign key to the courses: Moodle also reports the deadlines
 * of courses that are not in the list.
 *
 * @property eventId the id of the event in Moodle's calendar.
 * @property dueAt in epoch milliseconds.
 * @property url the page of the activity, without a token; null when Moodle gives none that can be opened.
 * @property syncedAt when the list this row came with was fetched, in epoch milliseconds: the same for every row.
 */
@Entity(tableName = "deadlines")
data class DeadlineEntity(
    @PrimaryKey val eventId: Long,
    val courseId: Int,
    val courseName: String,
    val name: String,
    val modName: String,
    val dueAt: Long,
    val url: String?,
    val syncedAt: Long
)
