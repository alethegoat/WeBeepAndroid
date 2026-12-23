package it.polimi.webeep.feature.auth.presentation

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import androidx.browser.customtabs.CustomTabsService
import org.robolectric.Shadows.shadowOf

/**
 * Installs a browser in Robolectric's package manager. Its Custom Tabs service is declared as Chromium declares it,
 * without `CATEGORY_DEFAULT`, unless [defaultCategory] asks for it.
 */
internal fun Context.installBrowser(packageName: String, authTab: Boolean = true, defaultCategory: Boolean = false) {
    val packages = shadowOf(packageManager)

    val activity = ComponentName(packageName, "$packageName.Browser")
    packages.addActivityIfNotPresent(activity)
    packages.addIntentFilterForActivity(
        activity,
        IntentFilter(Intent.ACTION_VIEW).apply {
            addCategory(Intent.CATEGORY_DEFAULT)
            addCategory(Intent.CATEGORY_BROWSABLE)
            addDataScheme("http")
            addDataScheme("https")
        }
    )

    val service = ComponentName(packageName, "$packageName.CustomTabs")
    packages.addOrUpdateService(
        ServiceInfo().apply {
            this.packageName = packageName
            name = service.className
        }
    )
    packages.addIntentFilterForService(
        service,
        IntentFilter(CustomTabsService.ACTION_CUSTOM_TABS_CONNECTION).apply {
            if (authTab) addCategory("androidx.browser.auth.category.AuthTab")
            if (defaultCategory) addCategory(Intent.CATEGORY_DEFAULT)
        }
    )
}
