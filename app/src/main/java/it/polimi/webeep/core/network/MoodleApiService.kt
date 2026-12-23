package it.polimi.webeep.core.network

import io.ktor.client.HttpClient
import io.ktor.client.request.forms.submitForm
import io.ktor.client.request.header
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ParametersBuilder
import io.ktor.http.isSuccess
import io.ktor.http.parameters
import it.polimi.webeep.core.common.MoodleException
import it.polimi.webeep.core.network.dto.ActionEventsDto
import it.polimi.webeep.core.network.dto.CourseDto
import it.polimi.webeep.core.network.dto.CourseSectionDto
import it.polimi.webeep.core.network.dto.SetFavouriteCoursesDto
import it.polimi.webeep.core.network.dto.SiteInfoDto
import it.polimi.webeep.core.network.dto.UpdatesSinceDto
import java.io.IOException
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement

/**
 * Moodle web-service calls used by the app.
 *
 * A `null` `wsToken` means "use the saved session token" (added by [TokenInterceptor]); an explicit value is
 * only for validating a token before it is saved (login). Failures surface as [MoodleException] (application
 * error), `IOException` (transport or HTTP) or `SerializationException` (unexpected payload).
 */
interface MoodleApiService {

    /** Fetches the profile behind the token; throws [IllegalArgumentException] if the response has no valid user id. */
    suspend fun getSiteInfo(wsToken: String? = null): SiteInfoDto

    /** Lists the courses [userId] is enrolled in; [userId] must be positive. */
    suspend fun getEnrolledCourses(wsToken: String? = null, userId: Int): List<CourseDto>

    /** Fetches the sections, modules and file contents of [courseId]. */
    suspend fun getCourseContents(wsToken: String? = null, courseId: Int): List<CourseSectionDto>

    /**
     * Lists the activities of [courseId] changed after [since] (Unix time in seconds), looking only at the areas named in [filter].
     * It does not report deleted or moved activities, renamed sections, activities that a date restriction has just opened,
     * or the activity types that do not implement the check.
     */
    suspend fun getUpdatesSince(wsToken: String? = null, courseId: Int, since: Long, filter: List<String>): UpdatesSinceDto

    /**
     * Lists what the user still has to do with a due date between [from] and [to] (Unix times in seconds), soonest first, in
     * the courses they are active in. An answer holds [limit] events at most (Moodle takes 1 to 50); [afterEventId], the last
     * event of an answer, asks for those that follow it.
     */
    suspend fun getActionEvents(from: Long, to: Long, limit: Int, afterEventId: Long? = null): ActionEventsDto

    /**
     * Marks or unmarks [courseId] as a favourite of the session's user. The only call that writes: it is never repeated by
     * itself. A warning in the answer is a failure, unless it says the course already is as asked.
     */
    suspend fun setFavouriteCourse(courseId: Int, favourite: Boolean)
}

/**
 * Moodle REST client. Calls are POST forms so `wstoken` travels in the body,
 * never in the URL. The saved token is added by [TokenInterceptor] only for
 * the trusted host; an explicit `wsToken` is used for pre-login validation.
 */
class MoodleApiServiceImpl(private val client: HttpClient, private val onSiteInfo: (SiteInfoDto) -> Unit = {}) : MoodleApiService {

    /** Request marker and endpoint constants shared with the interceptors. */
    companion object {
        /** Internal marker: the request is a read-only WS call, safe to retry. Stripped before sending. */
        const val READ_ONLY_WS_HEADER = "X-WeBeep-Read-Only-WS"

        private const val SERVER_PATH = "webservice/rest/server.php"
        private const val DEFAULT_FORMAT = "json"
        private const val ALREADY_FAVOURITE = "coursealreadyfavourited"
        private const val ALREADY_NOT_FAVOURITE = "cannotdeletefavourite"

        private val json = Json {
            ignoreUnknownKeys = true
            isLenient = true
            coerceInputValues = true
        }
    }

    override suspend fun getSiteInfo(wsToken: String?): SiteInfoDto {
        val siteInfo = ws<SiteInfoDto>("core_webservice_get_site_info", wsToken)
        require(siteInfo.userid > 0) { "Invalid site info" }
        onSiteInfo(siteInfo)
        return siteInfo
    }

    override suspend fun getEnrolledCourses(wsToken: String?, userId: Int): List<CourseDto> {
        require(userId > 0) { "Invalid user id" }
        return ws("core_enrol_get_users_courses", wsToken) {
            append("userid", userId.toString())
        }
    }

    override suspend fun getCourseContents(wsToken: String?, courseId: Int): List<CourseSectionDto> =
        ws("core_course_get_contents", wsToken) {
            append("courseid", courseId.toString())
        }

    override suspend fun getUpdatesSince(wsToken: String?, courseId: Int, since: Long, filter: List<String>): UpdatesSinceDto =
        ws("core_course_get_updates_since", wsToken) {
            append("courseid", courseId.toString())
            append("since", since.toString())
            filter.forEachIndexed { index, area -> append("filter[$index]", area) }
        }

    override suspend fun getActionEvents(from: Long, to: Long, limit: Int, afterEventId: Long?): ActionEventsDto =
        ws("core_calendar_get_action_events_by_timesort", explicitToken = null) {
            append("timesortfrom", from.toString())
            append("timesortto", to.toString())
            append("limitnum", limit.toString())
            append("limittononsuspendedevents", "1")
            afterEventId?.let { append("aftereventid", it.toString()) }
        }

    override suspend fun setFavouriteCourse(courseId: Int, favourite: Boolean) {
        val answer = ws<SetFavouriteCoursesDto>("core_course_set_favourite_courses", explicitToken = null, readOnly = false) {
            append("courses[0][id]", courseId.toString())
            append("courses[0][favourite]", if (favourite) "1" else "0")
        }
        // Moodle also warns when there is nothing to change, e.g. after the same choice was made on the website.
        val nothingToChange = if (favourite) ALREADY_FAVOURITE else ALREADY_NOT_FAVOURITE
        answer.warnings.firstOrNull { it.warningCode != nothingToChange }?.let { throw MoodleException(it.warningCode, it.message) }
    }

    private suspend inline fun <reified T> ws(
        function: String,
        explicitToken: String?,
        readOnly: Boolean = true,
        crossinline extra: ParametersBuilder.() -> Unit = {}
    ): T {
        val response = client.submitForm(
            url = SERVER_PATH,
            formParameters = parameters {
                explicitToken?.let { append("wstoken", it) }
                append("wsfunction", function)
                append("moodlewsrestformat", DEFAULT_FORMAT)
                extra()
            }
        ) {
            if (readOnly) header(READ_ONLY_WS_HEADER, "1")
        }
        return json.decodeFromJsonElement(response.moodleJson())
    }

    // Maps transport, parse and Moodle-level failures to distinct exception types.
    @Suppress("ThrowsCount")
    private suspend fun HttpResponse.moodleJson(): JsonElement {
        val element = try {
            json.parseToJsonElement(bodyAsText())
        } catch (e: SerializationException) {
            if (!status.isSuccess()) throw IOException("HTTP ${status.value}")
            throw e
        }
        if (element is JsonObject && ("exception" in element || "errorcode" in element)) {
            val error = json.decodeFromJsonElement<MoodleErrorDto>(element)
            throw MoodleException(error.errorcode ?: "unknown", error.message)
        }
        if (!status.isSuccess()) throw IOException("HTTP ${status.value}")
        return element
    }
}
