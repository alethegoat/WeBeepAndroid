package it.polimi.webeep.feature.deadlines.presentation

import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class DeadlineGroupsTest {

    private val rome = ZoneId.of("Europe/Rome")

    private fun at(time: String) = LocalDateTime.parse(time).atZone(rome).toInstant().toEpochMilli()

    private fun row(id: Long, time: String) = DeadlineUiModel(id, "Homework $id", "Analisi", "assign", at(time), null)

    private fun groups(now: String, vararg times: String): Map<DeadlinePeriod, List<Long>> =
        groupDeadlines(times.mapIndexed { index, time -> row(index + 1L, time) }, at(now), rome)
            .associate { group -> group.period to group.deadlines.map { it.id } }

    @Test
    fun `each deadline is in the group of its day, soonest first`() {
        assertEquals(
            mapOf(
                DeadlinePeriod.OVERDUE to listOf(1L),
                DeadlinePeriod.TODAY to listOf(3L, 2L),
                DeadlinePeriod.TOMORROW to listOf(4L),
                DeadlinePeriod.NEXT_DAYS to listOf(5L, 6L),
                DeadlinePeriod.LATER to listOf(7L)
            ),
            groups(
                now = "2026-12-23T12:00",
                "2026-12-23T11:00",
                "2026-12-23T23:59",
                "2026-12-23T18:00",
                "2026-12-24T00:00",
                "2026-12-25T00:00",
                "2026-12-30T23:59",
                "2026-12-31T00:00"
            )
        )
    }

    @Test
    fun `the groups come from the most urgent and empty ones are left out`() {
        val groups = groupDeadlines(listOf(row(1, "2027-02-01T10:00"), row(2, "2026-12-01T10:00")), at("2026-12-23T12:00"), rome)

        assertEquals(listOf(DeadlinePeriod.OVERDUE, DeadlinePeriod.LATER), groups.map { it.period })
    }

    @Test
    fun `a deadline is over at its very time, not before`() {
        assertEquals(setOf(DeadlinePeriod.OVERDUE), groups(now = "2026-12-23T12:00", "2026-12-23T12:00").keys)
        assertEquals(setOf(DeadlinePeriod.TODAY), groups(now = "2026-12-23T12:00", "2026-12-23T12:01").keys)
    }

    @Test
    fun `just before midnight what is due an hour later is due tomorrow`() {
        assertEquals(setOf(DeadlinePeriod.TOMORROW), groups(now = "2026-12-23T23:30", "2026-12-24T00:30").keys)
    }

    @Test
    fun `days are counted on the calendar when the clocks change`() {
        // The night of 28 March 2027 has 23 hours, the one of 31 October 25.
        assertEquals(setOf(DeadlinePeriod.TOMORROW), groups(now = "2027-03-27T23:30", "2027-03-28T23:59").keys)
        assertEquals(setOf(DeadlinePeriod.NEXT_DAYS), groups(now = "2027-03-27T00:10", "2027-04-03T23:59").keys)
        assertEquals(setOf(DeadlinePeriod.TODAY), groups(now = "2027-10-31T00:10", "2027-10-31T23:59").keys)
    }
}
