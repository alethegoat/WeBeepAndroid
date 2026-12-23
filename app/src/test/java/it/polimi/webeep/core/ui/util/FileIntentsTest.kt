package it.polimi.webeep.core.ui.util

import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import it.polimi.webeep.BuildConfig
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class FileIntentsTest {

    /** FileProvider remembers the directories of the first caller, and Robolectric gives every test new ones. */
    @Before
    fun forgetProviderPaths() {
        val cache = FileProvider::class.java.getDeclaredField("sCache").apply { isAccessible = true }
        (cache.get(null) as MutableMap<*, *>).clear()
    }

    @Test
    fun `the content uri exposes the title as display name instead of the hashed file name`() {
        val context = RuntimeEnvironment.getApplication()
        val file = File(context.cacheDir, "viewer/0f1e2d3c4b5a.pdf").apply {
            parentFile?.mkdirs()
            writeText("pdf")
        }

        val uri = context.fileProviderUri(file, "Lecture notes")

        val name = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)!!.use {
            it.moveToFirst()
            it.getString(0)
        }
        assertEquals("Lecture notes.pdf", name)
    }

    @Test
    fun `the content uri uses the provider declared under the id of the installed build`() {
        val context = RuntimeEnvironment.getApplication()
        val file = File(context.cacheDir, "viewer/0f1e2d3c4b5a.pdf").apply {
            parentFile?.mkdirs()
            writeText("pdf")
        }

        val authority = context.fileProviderUri(file, "notes").authority!!

        assertEquals("${BuildConfig.APPLICATION_ID}.fileprovider", authority)
        assertNotNull(context.packageManager.resolveContentProvider(authority, 0))
    }

    @Test
    fun `opening is possible only when some app takes the file`() {
        val context = RuntimeEnvironment.getApplication()
        val file = File(context.cacheDir, "viewer/0f1e2d3c4b5a.zip").apply {
            parentFile?.mkdirs()
            writeText("zip")
        }
        assertFalse(canOpenWithExternalApp(context, file, "application/zip", "notes"))

        val component = ComponentName("com.example.zip", "com.example.zip.OpenActivity")
        val packages = shadowOf(context.packageManager)
        packages.addActivityIfNotPresent(component)
        packages.addIntentFilterForActivity(
            component,
            IntentFilter(Intent.ACTION_VIEW).apply {
                addCategory(Intent.CATEGORY_DEFAULT)
                addDataScheme("content")
                addDataType("application/zip")
            }
        )

        assertTrue(canOpenWithExternalApp(context, file, "application/zip", "notes"))
    }
}
