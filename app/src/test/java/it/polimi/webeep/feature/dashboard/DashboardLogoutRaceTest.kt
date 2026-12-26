package it.polimi.webeep.feature.dashboard

import android.app.Application
import io.mockk.coEvery
import io.mockk.mockk
import it.polimi.webeep.core.database.dao.DaoTestBase
import it.polimi.webeep.core.datastore.TokenProvider
import it.polimi.webeep.core.network.MoodleApiService
import it.polimi.webeep.core.network.dto.CourseDto
import it.polimi.webeep.feature.dashboard.data.DashboardRepositoryImpl
import it.polimi.webeep.util.fakes.FakeTokenProvider
import kotlin.concurrent.thread
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Uses the real database: what is tested is that a wipe cannot fall between the last look at the session and the write. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class DashboardLogoutRaceTest : DaoTestBase() {

    /** Logs out, and starts emptying the tables, right after the second look at the token has found it still there. */
    private inner class LogoutAfterCheck(private val session: FakeTokenProvider) : TokenProvider by session {
        private var looks = 0
        var wipe: Thread? = null

        override suspend fun getToken(): String? {
            val current = session.token
            if (++looks == 2) {
                session.token = null
                // It either ends now, before the write, or waits for the transaction.
                wipe = thread { db.clearAllTables() }.apply { join(RACE_MS) }
            }
            return current
        }
    }

    @Test
    fun `a logout between the token check and the write leaves no course behind`() = runBlocking {
        val api = mockk<MoodleApiService> { coEvery { getEnrolledCourses(userId = 1) } returns listOf(courseDto()) }
        val tokens = LogoutAfterCheck(
            FakeTokenProvider().apply {
                token = "token-a"
                userId = 1
            }
        )
        val repository = DashboardRepositoryImpl(api, db.courseDao(), tokens, { "it" }, mockk(), Dispatchers.Unconfined)

        repository.syncCourses()
        tokens.wipe!!.join()

        assertTrue(db.courseDao().getCoursesOnce().isEmpty())
    }

    private fun courseDto() = CourseDto(
        id = 1,
        shortname = "AN1",
        fullname = "Analisi 1",
        displayname = "Analisi 1",
        summary = null,
        summaryformat = 1,
        startdate = 0L,
        enddate = 0L,
        visible = 1,
        progress = null,
        completed = false,
        isfavourite = false,
        hidden = false,
        enrolledusercount = 1,
        lastaccess = 0L,
        overviewfiles = emptyList(),
        category = 1
    )

    private companion object {
        const val RACE_MS = 500L
    }
}
