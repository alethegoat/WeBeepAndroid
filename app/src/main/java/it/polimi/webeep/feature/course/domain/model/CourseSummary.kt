package it.polimi.webeep.feature.course.domain.model

/**
 * What the course screen shows of a course above its contents.
 *
 * @property imageUrl The photo of the course, token-free; `null` when it has none.
 */
data class CourseSummary(val name: String, val imageUrl: String?)
