package it.polimi.webeep.core.network.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Response of core_course_set_favourite_courses: what could not be done is listed, one warning per course. */
@Serializable
data class SetFavouriteCoursesDto(@SerialName("warnings") val warnings: List<WarningDto> = emptyList())

/** A part of a request that Moodle did not carry out, in an answer that is otherwise successful. */
@Serializable
data class WarningDto(@SerialName("warningcode") val warningCode: String = "", @SerialName("message") val message: String = "")
