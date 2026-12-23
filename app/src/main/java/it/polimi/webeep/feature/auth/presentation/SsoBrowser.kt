package it.polimi.webeep.feature.auth.presentation

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.result.ActivityResultLauncher
import androidx.browser.auth.AuthTabIntent
import androidx.browser.customtabs.CustomTabsClient
import androidx.browser.customtabs.CustomTabsIntent
import androidx.browser.customtabs.CustomTabsService
import it.polimi.webeep.feature.auth.domain.LoginUseCase

/** How the sign-in page is opened. */
internal enum class SsoLaunch { AUTH_TAB, CUSTOM_TAB, BROWSER }

/**
 * An Auth Tab only where the browser that would show the page declares it and the caller accepts it: elsewhere it would
 * open as a tab that never answers. A plain browser when nothing installed has Custom Tabs.
 */
internal fun chooseSsoLaunch(hasCustomTabs: Boolean, authTabSupported: Boolean, authTabAllowed: Boolean): SsoLaunch = when {
    !hasCustomTabs -> SsoLaunch.BROWSER
    authTabSupported && authTabAllowed -> SsoLaunch.AUTH_TAB
    else -> SsoLaunch.CUSTOM_TAB
}

/** Where the server sent the Auth Tab, or null when it closed for any other reason. */
internal fun AuthTabIntent.AuthResult.redirectOrNull(): String? = resultUri?.takeIf { resultCode == AuthTabIntent.RESULT_OK }?.toString()

/**
 * Opens Polimi SSO in Chrome (or the default browser).
 * An Auth Tab gives the redirect straight back to the app, so that no other app claiming the same scheme can receive it.
 * Custom Tabs must be allowed to hand off to the CIE ID app, otherwise
 * "Entra con CIE" stays stuck on the web page.
 */
object SsoBrowser {

    private val CHROME_PACKAGES = listOf(
        "com.android.chrome",
        "com.google.android.apps.chrome",
        "com.chrome.beta",
        "com.chrome.dev"
    )

    /**
     * Opens [url], preferring an Auth Tab answering to [authTabLauncher], then a Chrome Custom Tab, then a plain browser intent.
     * A null launcher asks for no Auth Tab. Returns false when nothing could handle the link (no browser installed), so the
     * caller can tell the user instead of crashing.
     */
    fun open(context: Context, url: String, authTabLauncher: ActivityResultLauncher<Intent>? = null): Boolean {
        val uri = Uri.parse(url)
        val pinned = resolveCustomTabsPackage(context)
        // With nothing pinned the Custom Tab goes to the default browser: the Auth Tab must go to the same one, for its
        // cookies and its hand-off to the CIE ID app.
        val browser = pinned ?: CustomTabsClient.getPackageName(context, emptyList())
        val choice = chooseSsoLaunch(
            hasCustomTabs = browser != null || hasCustomTabsService(context.packageManager),
            authTabSupported = browser != null && CustomTabsClient.isAuthTabSupported(context, browser),
            authTabAllowed = authTabLauncher != null
        )
        return when (choice) {
            SsoLaunch.AUTH_TAB ->
                launchAuthTab(requireNotNull(authTabLauncher), uri, requireNotNull(browser)) || open(context, url)
            SsoLaunch.CUSTOM_TAB -> launchCustomTab(context, uri, pinned) || launchBrowser(context, uri)
            SsoLaunch.BROWSER -> launchBrowser(context, uri)
        }
    }

    // Unfiltered, as androidx asks: a browser need not put CATEGORY_DEFAULT on its Custom Tabs service.
    private fun hasCustomTabsService(pm: PackageManager): Boolean =
        pm.queryIntentServices(Intent(CustomTabsService.ACTION_CUSTOM_TABS_CONNECTION), 0).isNotEmpty()

    // No FLAG_ACTIVITY_NEW_TASK: an activity started in another task cannot return a result.
    private fun launchAuthTab(launcher: ActivityResultLauncher<Intent>, uri: Uri, browser: String): Boolean = try {
        val authTab = AuthTabIntent.Builder().build()
        authTab.intent.setPackage(browser)
        authTab.launch(launcher, uri, LoginUseCase.FORCED_URL_SCHEME)
        true
    } catch (_: Exception) {
        false
    }

    private fun launchBrowser(context: Context, uri: Uri): Boolean {
        val viewIntent = Intent(Intent.ACTION_VIEW, uri).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(viewIntent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        }
    }

    private fun launchCustomTab(context: Context, uri: Uri, browser: String?): Boolean = try {
        val customTabs = CustomTabsIntent.Builder()
            .setShareState(CustomTabsIntent.SHARE_STATE_OFF)
            .setShowTitle(true)
            .setInstantAppsEnabled(true)
            .setSendToExternalDefaultHandlerEnabled(true)
            .build()
        customTabs.intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        browser?.let { customTabs.intent.setPackage(it) }
        customTabs.launchUrl(context, uri)
        true
    } catch (_: Exception) {
        false
    }

    private fun resolveCustomTabsPackage(context: Context): String? {
        val pm = context.packageManager
        CHROME_PACKAGES.firstOrNull { isInstalled(pm, it) && supportsCustomTabs(pm, it) }?.let { return it }

        val serviceIntent = Intent(CustomTabsService.ACTION_CUSTOM_TABS_CONNECTION)
        val resolved = pm.queryIntentServices(serviceIntent, PackageManager.MATCH_DEFAULT_ONLY)
        return resolved.firstOrNull()?.serviceInfo?.packageName
    }

    private fun isInstalled(pm: PackageManager, packageName: String): Boolean = try {
        pm.getPackageInfo(packageName, 0)
        true
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }

    private fun supportsCustomTabs(pm: PackageManager, packageName: String): Boolean {
        val serviceIntent = Intent(CustomTabsService.ACTION_CUSTOM_TABS_CONNECTION).setPackage(packageName)
        return pm.queryIntentServices(serviceIntent, PackageManager.MATCH_DEFAULT_ONLY).isNotEmpty()
    }
}
