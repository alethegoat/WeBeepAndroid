package it.polimi.webeep.feature.deadlines.data

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import it.polimi.webeep.R
import it.polimi.webeep.core.ui.util.dayOf
import it.polimi.webeep.core.ui.util.shortDateText
import it.polimi.webeep.core.ui.util.timeText
import it.polimi.webeep.feature.deadlines.DAY
import it.polimi.webeep.feature.deadlines.deadline
import it.polimi.webeep.feature.deadlines.domain.DeadlineExtras
import it.polimi.webeep.feature.sync.data.AndroidNotificationAccess
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class DeadlineNotifierTest {

    private val app: Application = ApplicationProvider.getApplicationContext()
    private val manager = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    private val notifier = DeadlineNotifier(app, AndroidNotificationAccess(app))
    private val dueAt = System.currentTimeMillis() + DAY

    @Before
    fun setUp() {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
    }

    private fun Notification.text(key: String) = extras.getCharSequence(key).toString()

    @Test
    fun `each deadline has its notification, with the date and the course`() {
        notifier.remind(listOf(deadline(1, dueAt), deadline(2, dueAt)))

        assertEquals(setOf("deadline:1", "deadline:2"), manager.activeNotifications.map { it.tag }.toSet())
        val notification = manager.activeNotifications.first { it.tag == "deadline:1" }.notification
        val zone = ZoneId.systemDefault()
        val date = app.shortDateText(dayOf(dueAt, zone), LocalDate.now(zone))
        assertEquals("Homework 1", notification.text(Notification.EXTRA_TITLE))
        assertEquals(
            app.getString(R.string.deadline_due_at, date, app.timeText(dueAt, zone)) + " · Analisi",
            notification.text(Notification.EXTRA_TEXT)
        )
        assertEquals(DeadlineNotifier.CHANNEL_ID, notification.channelId)
        assertEquals(app.getString(R.string.deadline_channel_name), manager.getNotificationChannel(DeadlineNotifier.CHANNEL_ID).name)
    }

    @Test
    fun `the lock screen gets no names`() {
        notifier.remind(listOf(deadline(1, dueAt)))

        val notification = manager.activeNotifications.single().notification
        assertEquals(Notification.VISIBILITY_PRIVATE, notification.visibility)
        val texts = notification.publicVersion.extras.let { extras -> extras.keySet().map { extras.get(it).toString() } }
        assertFalse(texts.any { "Homework" in it || "Analisi" in it })
    }

    @Test
    fun `tapping it opens the deadlines`() {
        notifier.remind(listOf(deadline(1, dueAt)))

        val intent = shadowOf(manager.activeNotifications.single().notification.contentIntent).savedIntent
        assertTrue(intent.getBooleanExtra(DeadlineExtras.OPEN_DEADLINES, false))
    }

    @Test
    fun `nothing is posted without the permission`() {
        shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)

        notifier.remind(listOf(deadline(1, dueAt)))

        assertEquals(0, manager.activeNotifications.size)
    }

    @Test
    fun `cancelling leaves the other notifications`() {
        notifier.remind(listOf(deadline(1, dueAt), deadline(2, dueAt)))
        manager.notify(7, Notification.Builder(app, "another").setSmallIcon(R.drawable.ic_stat_notify).build())

        notifier.cancelAll()

        assertEquals(listOf(7), manager.activeNotifications.map { it.id })
    }
}
