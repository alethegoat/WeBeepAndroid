package it.polimi.webeep.core.datastore

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import java.io.File
import java.security.KeyStoreException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Only the file is covered: the Keystore master key cleanup needs the real Android Keystore.
 */
@RunWith(RobolectricTestRunner::class)
// The real application would start with the test and run the same cleanup in the background, racing with it.
@Config(application = Application::class)
class LegacySecurePrefsCleanupTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val prefsName = "webeep_secure_prefs"
    private val prefsFile = File(context.dataDir, "shared_prefs/$prefsName.xml")

    @Before
    fun cleanPrefs() {
        context.deleteSharedPreferences(prefsName)
    }

    @Test
    fun `run removes the legacy prefs file`() {
        context.getSharedPreferences(prefsName, Context.MODE_PRIVATE).edit().putString("k", "v").commit()
        assertTrue(prefsFile.exists())

        LegacySecurePrefsCleanup.run(context)

        assertFalse(prefsFile.exists())
    }

    @Test
    fun `run is harmless when nothing exists`() {
        LegacySecurePrefsCleanup.run(context)

        assertFalse(prefsFile.exists())
    }

    @Test
    fun `runOnce does nothing after a run that succeeded`() {
        var keyDeletions = 0
        LegacySecurePrefsCleanup.runOnce(context) { keyDeletions++ }
        writeLegacyPrefs()

        LegacySecurePrefsCleanup.runOnce(context) { keyDeletions++ }

        assertEquals(1, keyDeletions)
        assertTrue(prefsFile.exists())
    }

    @Test
    fun `runOnce tries again after a step failed`() {
        var keyDeletions = 0
        LegacySecurePrefsCleanup.runOnce(context) {
            keyDeletions++
            throw KeyStoreException("unavailable")
        }

        LegacySecurePrefsCleanup.runOnce(context) { keyDeletions++ }
        LegacySecurePrefsCleanup.runOnce(context) { keyDeletions++ }

        assertEquals(2, keyDeletions)
    }

    @Test
    fun `run repeats even after a success, and its failure is tried again`() {
        var keyDeletions = 0
        LegacySecurePrefsCleanup.run(context) { keyDeletions++ }
        writeLegacyPrefs()

        LegacySecurePrefsCleanup.run(context) {
            keyDeletions++
            throw KeyStoreException("unavailable")
        }
        LegacySecurePrefsCleanup.runOnce(context) { keyDeletions++ }

        assertFalse(prefsFile.exists())
        assertEquals(3, keyDeletions)
    }

    private fun writeLegacyPrefs() {
        context.getSharedPreferences(prefsName, Context.MODE_PRIVATE).edit().putString("k", "v").commit()
    }
}
