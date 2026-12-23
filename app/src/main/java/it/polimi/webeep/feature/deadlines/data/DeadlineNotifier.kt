package it.polimi.webeep.feature.deadlines.data

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import it.polimi.webeep.MainActivity
import it.polimi.webeep.R
import it.polimi.webeep.core.common.CourseTitleParser
import it.polimi.webeep.core.ui.util.dayOf
import it.polimi.webeep.core.ui.util.shortDateText
import it.polimi.webeep.core.ui.util.timeText
import it.polimi.webeep.feature.deadlines.domain.DeadlineExtras
import it.polimi.webeep.feature.deadlines.domain.DeadlineNotifications
import it.polimi.webeep.feature.deadlines.domain.model.Deadline
import it.polimi.webeep.feature.sync.domain.NotificationAccess
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Posts one notification per deadline. It gives the date and not the time left, which would be wrong by the time it is
 * read, and the lock screen gets no names.
 */
@Singleton
class DeadlineNotifier @Inject constructor(
    @ApplicationContext private val context: Context,
    private val notificationAccess: NotificationAccess
) : DeadlineNotifications {

    override fun remind(deadlines: List<Deadline>) {
        if (deadlines.isEmpty() || !notificationAccess.isEnabled()) return

        val manager = NotificationManagerCompat.from(context)
        createChannel(manager)
        try {
            // The tag, and not the id, tells them apart: the ids are those of the courses in the sync notifications.
            deadlines.forEach { manager.notify(tagOf(it.eventId), NOTIFICATION_ID, build(it)) }
        } catch (e: SecurityException) {
            // Permission revoked between the check and the post.
            Log.w("DeadlineNotifier", "Notification permission revoked type=${e::class.simpleName}")
        }
    }

    override fun cancelAll() {
        val manager = NotificationManagerCompat.from(context)
        context.getSystemService(NotificationManager::class.java)
            ?.activeNotifications
            ?.filter { it.notification.channelId == CHANNEL_ID }
            ?.forEach { manager.cancel(it.tag, it.id) }
    }

    private fun createChannel(manager: NotificationManagerCompat) {
        val name = context.getString(R.string.deadline_channel_name)
        val channel = NotificationChannel(CHANNEL_ID, name, NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = context.getString(R.string.deadline_channel_desc)
        }
        manager.createNotificationChannel(channel)
    }

    private fun build(deadline: Deadline): Notification {
        val zone = ZoneId.systemDefault()
        val date = context.shortDateText(dayOf(deadline.dueAt, zone), today = LocalDate.now(zone))
        val due = context.getString(R.string.deadline_due_at, date, context.timeText(deadline.dueAt, zone))
        val text = listOf(due, CourseTitleParser.parse(deadline.courseName).name).filter { it.isNotBlank() }.joinToString(" · ")
        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_notify)
            .setContentTitle(deadline.name.ifBlank { context.getString(R.string.deadline_notification_title) })
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(openDeadlinesIntent())
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(buildPublicVersion())
            .setAutoCancel(true)
            .build()
    }

    /** Lock-screen variant: no course or activity names. */
    private fun buildPublicVersion() = NotificationCompat.Builder(context, CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_stat_notify)
        .setContentTitle(context.getString(R.string.deadline_notification_title))
        .build()

    private fun openDeadlinesIntent(): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(DeadlineExtras.OPEN_DEADLINES, true)
        }
        return PendingIntent.getActivity(context, REQUEST_CODE, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun tagOf(eventId: Long) = "deadline:$eventId"

    /** Channel id and notification constants. */
    companion object {
        /** Notification channel id; changing it would orphan the channel settings users have already tuned. */
        const val CHANNEL_ID = "webeep_deadline_channel"
        private const val NOTIFICATION_ID = 1

        /** Not one of those of the sync notifications, which open other screens. */
        private const val REQUEST_CODE = -3
    }
}
