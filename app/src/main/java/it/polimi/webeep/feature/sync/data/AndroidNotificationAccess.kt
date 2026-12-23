package it.polimi.webeep.feature.sync.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import it.polimi.webeep.feature.sync.domain.NotificationAccess
import javax.inject.Inject

/** [NotificationAccess] from the runtime permission (Android 13+) and the app's notification switch. */
class AndroidNotificationAccess @Inject constructor(@ApplicationContext private val context: Context) : NotificationAccess {

    override fun isEnabled(): Boolean {
        val permissionGranted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        return permissionGranted && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }
}
