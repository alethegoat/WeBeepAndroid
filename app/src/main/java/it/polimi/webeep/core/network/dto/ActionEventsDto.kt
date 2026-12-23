package it.polimi.webeep.core.network.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Response of core_calendar_get_action_events_by_timesort: one page of what the user still has to do, soonest first. */
@Serializable
data class ActionEventsDto(@SerialName("events") val events: List<ActionEventDto> = emptyList())

/**
 * Something to do by [timeSort] (Unix time in seconds). [name] is a sentence such as "Homework 1 is due", [activityName] only
 * the name of the activity, which older versions of Moodle leave out. [eventType] says what happens then: `due`, `close`,
 * `open`, `gradingdue`...
 */
@Serializable
data class ActionEventDto(
    @SerialName("id") val id: Long? = null,
    @SerialName("name") val name: String = "",
    @SerialName("activityname") val activityName: String? = null,
    @SerialName("eventtype") val eventType: String? = null,
    @SerialName("modulename") val moduleName: String? = null,
    @SerialName("timesort") val timeSort: Long? = null,
    @SerialName("url") val url: String? = null,
    @SerialName("course") val course: EventCourseDto? = null
)

/** The course an event belongs to. */
@Serializable
data class EventCourseDto(@SerialName("id") val id: Int = 0, @SerialName("fullname") val fullname: String = "")
