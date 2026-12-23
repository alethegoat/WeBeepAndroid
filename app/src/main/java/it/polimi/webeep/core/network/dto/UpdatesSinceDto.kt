package it.polimi.webeep.core.network.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Response of core_course_get_updates_since: only the activities with updates are listed.
 *
 * [instances] is `null` only if the answer lacks it, which must not read as "nothing changed".
 */
@Serializable
data class UpdatesSinceDto(
    @SerialName("instances") val instances: List<UpdatedInstanceDto>? = null,
    @SerialName("warnings") val warnings: List<UpdateWarningDto> = emptyList()
)

/** An activity with something newer than the requested time. */
@Serializable
data class UpdatedInstanceDto(
    @SerialName("contextlevel") val contextLevel: String = "",
    @SerialName("id") val id: Int = 0,
    @SerialName("updates") val updates: List<UpdateAreaDto> = emptyList()
)

/** What changed in an activity, e.g. `configuration` or `contentfiles`. */
@Serializable
data class UpdateAreaDto(
    @SerialName("name") val name: String = "",
    @SerialName("timeupdated") val timeUpdated: Long? = null,
    @SerialName("itemids") val itemIds: List<Int>? = null
)

/** An activity the server could not report on. */
@Serializable
data class UpdateWarningDto(
    @SerialName("item") val item: String = "",
    @SerialName("itemid") val itemId: Int = 0,
    @SerialName("warningcode") val warningCode: String = "",
    @SerialName("message") val message: String = ""
)
