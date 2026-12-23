package it.polimi.webeep.core.ui.util

import android.app.Application
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class DayTextTest {

    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val rome = ZoneId.of("Europe/Rome")
    private val today = LocalDate.of(2027, 1, 2)

    private fun text(day: String) = context.dayText(LocalDate.parse(day), today)

    @Test
    @Config(qualifiers = "it")
    fun `Italian days`() {
        assertEquals("Oggi", text("2027-01-02"))
        assertEquals("Ieri", text("2027-01-01"))
        assertEquals("31 dicembre 2026", text("2026-12-31"))
    }

    @Test
    @Config(qualifiers = "en")
    fun `English days`() {
        assertEquals("Today", text("2027-01-02"))
        assertEquals("Yesterday", text("2027-01-01"))
        assertEquals("December 31, 2026", text("2026-12-31"))
    }

    @Test
    @Config(qualifiers = "it")
    fun `the year is left out when it is this one`() {
        assertEquals("28 febbraio", context.dayText(LocalDate.of(2027, 2, 28), LocalDate.of(2027, 3, 5)))
    }

    @Test
    fun `the time follows the clock of the device`() {
        val time = LocalDateTime.parse("2027-01-02T14:05").atZone(rome).toInstant().toEpochMilli()

        Settings.System.putString(context.contentResolver, Settings.System.TIME_12_24, "24")
        assertEquals("14:05", context.timeText(time, rome))

        Settings.System.putString(context.contentResolver, Settings.System.TIME_12_24, "12")
        assertEquals("2:05", context.timeText(time, rome).take(4))
    }
}
