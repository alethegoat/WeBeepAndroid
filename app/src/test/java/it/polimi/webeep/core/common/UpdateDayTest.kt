package it.polimi.webeep.core.common

import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Test

class UpdateDayTest {

    private val rome = ZoneId.of("Europe/Rome")

    private fun at(local: String, offsetHours: Int) = LocalDateTime.parse(local).toInstant(ZoneOffset.ofHours(offsetHours)).toEpochMilli()

    @Test
    fun `the same day is today, at any hour`() {
        assertEquals(UpdateDay.TODAY, updateDayOf(at("2026-12-23T00:00", 1), at("2026-12-23T23:59", 1), rome))
    }

    @Test
    fun `two minutes across midnight are yesterday`() {
        assertEquals(UpdateDay.YESTERDAY, updateDayOf(at("2026-12-22T23:59", 1), at("2026-12-23T00:01", 1), rome))
    }

    @Test
    fun `two days before is a date, also across the year`() {
        assertEquals(UpdateDay.EARLIER, updateDayOf(at("2026-12-21T23:59", 1), at("2026-12-23T00:01", 1), rome))
        assertEquals(UpdateDay.YESTERDAY, updateDayOf(at("2026-12-31T12:00", 1), at("2027-01-01T12:00", 1), rome))
    }

    @Test
    fun `the short night of spring is still a new day`() {
        // Three hours apart: clocks jump from 2 to 3.
        assertEquals(UpdateDay.YESTERDAY, updateDayOf(at("2026-03-28T23:30", 1), at("2026-03-29T03:30", 2), rome))
    }

    @Test
    fun `the 25 hour day of autumn is still one day`() {
        assertEquals(UpdateDay.TODAY, updateDayOf(at("2026-10-25T00:00", 2), at("2026-10-25T23:59", 1), rome))
        assertEquals(UpdateDay.YESTERDAY, updateDayOf(at("2026-10-24T23:59", 2), at("2026-10-25T23:59", 1), rome))
    }

    @Test
    fun `the zone decides which day it is`() {
        val updated = at("2026-12-22T23:30", 0)
        val now = at("2026-12-23T08:00", 0)

        assertEquals(UpdateDay.YESTERDAY, updateDayOf(updated, now, ZoneOffset.UTC))
        assertEquals(UpdateDay.TODAY, updateDayOf(updated, now, rome))
    }

    @Test
    fun `a clock set back does not turn a later day into today`() {
        assertEquals(UpdateDay.EARLIER, updateDayOf(at("2026-12-24T10:00", 1), at("2026-12-23T10:00", 1), rome))
    }
}
