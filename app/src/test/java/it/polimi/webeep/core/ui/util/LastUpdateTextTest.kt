package it.polimi.webeep.core.ui.util

import android.app.Application
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class LastUpdateTextTest {

    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val rome = ZoneId.of("Europe/Rome")
    private val now = at("2026-12-23T18:00")

    private fun at(local: String) = LocalDateTime.parse(local).atZone(rome).toInstant().toEpochMilli()

    private fun text(updatedAt: String, offline: Boolean = false) = context.lastUpdateText(at(updatedAt), now, rome, offline)

    private fun useClock(hours: String) {
        Settings.System.putString(context.contentResolver, Settings.System.TIME_12_24, hours)
    }

    @Before
    fun setUp() = useClock("24")

    @Test
    @Config(qualifiers = "it")
    fun `Italian forms`() {
        assertEquals("Aggiornato alle 14:32", text("2026-12-23T14:32"))
        assertEquals("Aggiornato ieri alle 14:32", text("2026-12-22T14:32"))
        assertEquals("Aggiornato il 12 dic alle 14:32", text("2026-12-12T14:32"))
    }

    @Test
    @Config(qualifiers = "it")
    fun `the Italian article is elided before a vowel`() {
        assertEquals("Aggiornato l'1 dic alle 14:32", text("2026-12-01T14:32"))
        assertEquals("Aggiornato l'8 dic alle 14:32", text("2026-12-08T14:32"))
        assertEquals("Aggiornato l'11 dic alle 14:32", text("2026-12-11T14:32"))
    }

    @Test
    @Config(qualifiers = "it")
    fun `Italian offline forms`() {
        assertEquals("Sei offline. Dati aggiornati alle 14:32", text("2026-12-23T14:32", offline = true))
        assertEquals("Sei offline. Dati aggiornati ieri alle 14:32", text("2026-12-22T14:32", offline = true))
        assertEquals("Sei offline. Dati aggiornati il 12 dic alle 14:32", text("2026-12-12T14:32", offline = true))
    }

    @Test
    @Config(qualifiers = "en")
    fun `English forms`() {
        assertEquals("Updated at 14:32", text("2026-12-23T14:32"))
        assertEquals("Updated yesterday at 14:32", text("2026-12-22T14:32"))
        assertEquals("Updated on Dec 8 at 14:32", text("2026-12-08T14:32"))
        assertEquals("You are offline. Data updated on Dec 12 at 14:32", text("2026-12-12T14:32", offline = true))
    }

    @Test
    @Config(qualifiers = "en")
    fun `the time follows the 12 hour setting of the device`() {
        useClock("12")

        assertEquals("Updated at 2:32 PM", text("2026-12-23T14:32"))
    }

    @Test
    @Config(qualifiers = "fr")
    fun `the month is named in the language of the texts, not of the device`() {
        assertEquals("Aggiornato il 12 dic alle 14:32", text("2026-12-12T14:32"))
    }
}
