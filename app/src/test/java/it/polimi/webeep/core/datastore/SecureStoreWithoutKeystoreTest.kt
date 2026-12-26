package it.polimi.webeep.core.datastore

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import java.io.File
import java.security.GeneralSecurityException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Robolectric has no Android Keystore, which is what a device with a broken one looks like to the store. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class SecureStoreWithoutKeystoreTest {

    @Test
    fun `credentials are refused and never written in clear`() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val store = SecureStore(context)

        assertThrows(GeneralSecurityException::class.java) { store.replaceAll(mapOf("ws_token" to "SECRET")) }

        assertTrue(store.readAll().isEmpty())
        // Neither the token nor a keyset without protection, which Tink would write by itself.
        val exposed = context.dataDir.walkTopDown().filter(File::isFile).filter { file ->
            val content = file.readBytes().toString(Charsets.ISO_8859_1)
            "SECRET" in content || "webeep_secure_keyset" in content
        }
        assertEquals(emptyList<File>(), exposed.toList())
    }
}
