package it.polimi.webeep.feature.deadlines.domain.model

/**
 * Something the user still has to do: Moodle takes it off the list once it is done.
 *
 * @property modName the Moodle type of the activity, such as `assign` or `quiz`; blank when unknown.
 * @property dueAt in epoch milliseconds.
 * @property url the page of the activity on WeBeep, or null when there is none to open.
 */
data class Deadline(
    val eventId: Long,
    val courseId: Int,
    val courseName: String,
    val name: String,
    val modName: String,
    val dueAt: Long,
    val url: String?
)
