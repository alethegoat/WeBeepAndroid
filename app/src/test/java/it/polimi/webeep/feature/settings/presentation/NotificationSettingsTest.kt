package it.polimi.webeep.feature.settings.presentation

import android.app.Application
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class NotificationSettingsTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val started = mutableListOf<Intent>()

    private fun context(unavailable: Set<String> = emptySet()) = object : ContextWrapper(context) {
        override fun startActivity(intent: Intent) {
            started += intent
            if (intent.action in unavailable) throw ActivityNotFoundException()
        }
    }

    @Test
    fun `opens the notification settings of the app`() {
        openNotificationSettings(context())

        val intent = started.single()
        assertEquals(Settings.ACTION_APP_NOTIFICATION_SETTINGS, intent.action)
        assertEquals(context.packageName, intent.getStringExtra(Settings.EXTRA_APP_PACKAGE))
    }

    @Test
    fun `falls back to the app details page`() {
        openNotificationSettings(context(unavailable = setOf(Settings.ACTION_APP_NOTIFICATION_SETTINGS)))

        assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, started.last().action)
        assertEquals("package:${context.packageName}", started.last().dataString)
    }

    @Test
    fun `does not crash when neither screen exists`() {
        openNotificationSettings(
            context(unavailable = setOf(Settings.ACTION_APP_NOTIFICATION_SETTINGS, Settings.ACTION_APPLICATION_DETAILS_SETTINGS))
        )

        assertEquals(2, started.size)
    }
}
