package it.polimi.webeep.feature.settings.presentation

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.util.Log

/** Opens the system's notification settings of this app, or its details page on systems that have no such screen. */
internal fun openNotificationSettings(context: Context) {
    val notifications = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    val details = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
    if (!context.tryStartActivity(notifications) && !context.tryStartActivity(details)) {
        Log.w("NotificationSettings", "No screen to manage notifications")
    }
}

private fun Context.tryStartActivity(intent: Intent): Boolean = try {
    startActivity(intent)
    true
} catch (e: ActivityNotFoundException) {
    Log.d("NotificationSettings", "Not available type=${e::class.simpleName}")
    false
}
