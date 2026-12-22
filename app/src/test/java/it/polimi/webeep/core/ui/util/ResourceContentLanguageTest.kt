package it.polimi.webeep.core.ui.util

import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class ResourceContentLanguageTest {

    private fun currentLanguage() = ResourceContentLanguage(ApplicationProvider.getApplicationContext()).current()

    @Test
    @Config(qualifiers = "en")
    fun `an English UI reads Moodle texts in English`() {
        assertEquals("en", currentLanguage())
    }

    @Test
    @Config(qualifiers = "it")
    fun `an Italian UI reads Moodle texts in Italian`() {
        assertEquals("it", currentLanguage())
    }

    @Test
    @Config(qualifiers = "de")
    fun `an unsupported language falls back to Italian like the rest of the UI`() {
        assertEquals("it", currentLanguage())
    }
}
