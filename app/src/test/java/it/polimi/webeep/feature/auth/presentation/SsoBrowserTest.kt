package it.polimi.webeep.feature.auth.presentation

import android.app.Activity
import android.app.Application
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContract
import androidx.browser.auth.AuthTabIntent
import androidx.browser.customtabs.CustomTabsIntent
import androidx.core.app.ActivityOptionsCompat
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class SsoBrowserTest {

    private val context: Application = ApplicationProvider.getApplicationContext()
    private val url = "https://example.com/login"

    /** Mimics a device where no activity resolves any intent, which is what throws in production. */
    private class NoBrowserContext(base: Context) : ContextWrapper(base) {
        override fun startActivity(intent: Intent?) = throw ActivityNotFoundException()

        override fun startActivity(intent: Intent?, options: Bundle?) = throw ActivityNotFoundException()
    }

    private class FakeLauncher(private val failure: RuntimeException? = null) : ActivityResultLauncher<Intent>() {
        var launched: Intent? = null

        override val contract: ActivityResultContract<Intent, *> = AuthTabIntent.AuthenticateUserResultContract()

        override fun launch(input: Intent, options: ActivityOptionsCompat?) {
            failure?.let { throw it }
            launched = input
        }

        override fun unregister() = Unit
    }

    private fun started(): Intent? = shadowOf(context).nextStartedActivity

    @Test
    fun `every combination picks one way to open the page`() {
        val expected = mapOf(
            Triple(true, true, true) to SsoLaunch.AUTH_TAB,
            Triple(true, true, false) to SsoLaunch.CUSTOM_TAB,
            Triple(true, false, true) to SsoLaunch.CUSTOM_TAB,
            Triple(true, false, false) to SsoLaunch.CUSTOM_TAB,
            Triple(false, true, true) to SsoLaunch.BROWSER,
            Triple(false, true, false) to SsoLaunch.BROWSER,
            Triple(false, false, true) to SsoLaunch.BROWSER,
            Triple(false, false, false) to SsoLaunch.BROWSER
        )

        expected.forEach { (input, launch) ->
            val (hasCustomTabs, supported, allowed) = input
            assertEquals("$input", launch, chooseSsoLaunch(hasCustomTabs, supported, allowed))
        }
    }

    @Test
    fun `the default browser gets an Auth Tab waiting for the scheme the server forces`() {
        context.installBrowser("org.example.browser")
        val launcher = FakeLauncher()

        assertTrue(SsoBrowser.open(context, url, launcher))

        val intent = launcher.launched!!
        assertEquals("org.example.browser", intent.`package`)
        assertEquals(Uri.parse(url), intent.data)
        assertTrue(intent.getBooleanExtra(AuthTabIntent.EXTRA_LAUNCH_AUTH_TAB, false))
        assertEquals("moodlemobile", intent.getStringExtra(AuthTabIntent.EXTRA_REDIRECT_SCHEME))
        assertEquals("A new task would cancel the result", 0, intent.flags and Intent.FLAG_ACTIVITY_NEW_TASK)
        assertNull(started())
    }

    @Test
    fun `Chrome is still chosen over the default browser`() {
        context.installBrowser("org.example.browser")
        context.installBrowser("com.android.chrome", defaultCategory = true)
        val launcher = FakeLauncher()

        SsoBrowser.open(context, url, launcher)

        assertEquals("com.android.chrome", launcher.launched!!.`package`)
    }

    // Robolectric resolves a web link to the first package by name, which plays the default browser in these two.
    @Test
    fun `an app that only offers Custom Tabs never takes the page from the default browser`() {
        context.installBrowser("org.example.browser")
        context.installBrowser("zz.other.app", defaultCategory = true)
        val launcher = FakeLauncher()

        SsoBrowser.open(context, url, launcher)
        SsoBrowser.open(context, url)

        assertEquals("org.example.browser", launcher.launched!!.`package`)
        assertNull("Left to the system, which knows the default browser", started()!!.`package`)
    }

    @Test
    fun `nor from a Chrome whose service has no default category`() {
        context.installBrowser("com.android.chrome")
        context.installBrowser("zz.other.app", defaultCategory = true)
        val launcher = FakeLauncher()

        SsoBrowser.open(context, url, launcher)

        assertEquals("com.android.chrome", launcher.launched!!.`package`)
    }

    @Test
    fun `a browser that does not declare Auth Tab gets a Custom Tab`() {
        context.installBrowser("org.example.browser", authTab = false)
        val launcher = FakeLauncher()

        assertTrue(SsoBrowser.open(context, url, launcher))

        assertNull(launcher.launched)
        val intent = started()!!
        assertTrue(intent.hasExtra(CustomTabsIntent.EXTRA_SHARE_STATE))
        assertFalse(intent.hasExtra(AuthTabIntent.EXTRA_LAUNCH_AUTH_TAB))
    }

    @Test
    fun `without a launcher the page opens in a Custom Tab`() {
        context.installBrowser("org.example.browser")

        assertTrue(SsoBrowser.open(context, url))

        assertFalse(started()!!.hasExtra(AuthTabIntent.EXTRA_LAUNCH_AUTH_TAB))
    }

    @Test
    fun `an Auth Tab that cannot be launched falls back to a Custom Tab`() {
        context.installBrowser("org.example.browser")
        val failures = listOf(ActivityNotFoundException(), SecurityException(), IllegalStateException())

        failures.forEach { failure ->
            assertTrue(SsoBrowser.open(context, url, FakeLauncher(failure)))

            val intent = started()!!
            assertEquals(Uri.parse(url), intent.data)
            assertTrue(intent.hasExtra(CustomTabsIntent.EXTRA_SHARE_STATE))
        }
    }

    @Test
    fun `without any Custom Tabs browser a plain browser intent is used`() {
        assertTrue(SsoBrowser.open(context, url, FakeLauncher()))

        val intent = started()!!
        assertEquals(Intent.ACTION_VIEW, intent.action)
        assertFalse(intent.hasExtra(CustomTabsIntent.EXTRA_SHARE_STATE))
    }

    @Test
    fun `open reports failure when no browser can handle the link`() {
        assertFalse(SsoBrowser.open(NoBrowserContext(context), url))
    }

    @Test
    fun `open reports success when an activity is launched`() {
        assertTrue(SsoBrowser.open(context, url))
    }

    @Test
    fun `only a successful result carries a redirect`() {
        val contract = AuthTabIntent.AuthenticateUserResultContract()
        val answer = Intent().setData(Uri.parse("moodlemobile://token=abc"))

        assertEquals("moodlemobile://token=abc", contract.parseResult(Activity.RESULT_OK, answer).redirectOrNull())
        assertNull(contract.parseResult(Activity.RESULT_OK, Intent()).redirectOrNull())
        listOf(
            Activity.RESULT_CANCELED,
            AuthTabIntent.RESULT_VERIFICATION_FAILED,
            AuthTabIntent.RESULT_VERIFICATION_TIMED_OUT,
            AuthTabIntent.RESULT_UNKNOWN_CODE
        ).forEach { code -> assertNull("$code", contract.parseResult(code, answer).redirectOrNull()) }
    }
}
