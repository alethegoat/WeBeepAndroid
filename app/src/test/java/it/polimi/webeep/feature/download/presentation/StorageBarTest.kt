package it.polimi.webeep.feature.download.presentation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val WIDTH = 300f
private const val GAP = 2f
private const val MINIMUM = 4f
private const val DELTA = 0.01f

class StorageBarTest {

    private fun widths(vararg sizes: Long) = storageBarWidths(sizes.toList(), WIDTH, GAP, MINIMUM)

    private fun used(widths: List<Float>) = widths.sum() + GAP * (widths.count { it > 0f } - 1).coerceAtLeast(0)

    private fun course(id: Int, size: Long) = CourseStorage(id, "Course $id", size, listOf("$id"), artKey = "KEY$id")

    @Test
    fun `nothing to show takes no width`() {
        assertEquals(emptyList<Float>(), widths())
        assertEquals(listOf(0f, 0f), widths(0L, 0L))
    }

    @Test
    fun `one part fills the bar`() {
        assertEquals(listOf(WIDTH), widths(123L))
    }

    @Test
    fun `parts follow their sizes, with a gap between them`() {
        val result = widths(200L, 100L)

        assertEquals(298f * 2 / 3, result[0], DELTA)
        assertEquals(298f / 3, result[1], DELTA)
    }

    @Test
    fun `an empty part has no width and no gap`() {
        val result = widths(100L, 0L, 100L)

        assertEquals(listOf(149f, 0f, 149f), result)
    }

    @Test
    fun `one huge part leaves the tiny ones visible`() {
        val result = widths(1_000_000_000L, 1L, 1L, 1L, 1L, 1L)

        result.drop(1).forEach { assertEquals(MINIMUM, it, DELTA) }
        assertEquals(WIDTH, used(result), DELTA)
    }

    @Test
    fun `forty parts fit the bar`() {
        val result = storageBarWidths(List(40) { (it + 1L) * (it + 1L) }, WIDTH, GAP, MINIMUM)

        assertTrue(result.all { it >= MINIMUM - DELTA })
        assertEquals(WIDTH, used(result), DELTA)
    }

    @Test
    fun `without room for the minimum the parts share what there is`() {
        val result = storageBarWidths(List(4) { 10L }, 18f, GAP, MINIMUM)

        assertEquals(listOf(3f, 3f, 3f, 3f), result)
    }

    @Test
    fun `the first five known courses have a part and the rest share one`() {
        val courses = (1..40).map { course(it, size = 100L - it) } + CourseStorage(null, null, 7L, listOf("x"))

        val parts = storageBarParts(courses)

        assertEquals(listOf(1, 2, 3, 4, 5, null), parts.map { it.courseId })
        assertEquals(courses.sumOf { it.sizeBytes }, parts.sumOf { it.sizeBytes })
        assertEquals(null, parts.last().artKey)
    }

    @Test
    fun `files of unknown courses are never a course of their own`() {
        val parts = storageBarParts(listOf(course(1, 10L), CourseStorage(null, null, 20L, listOf("x"))))

        assertEquals(listOf(StorageBarPart(1, "KEY1", 10L), StorageBarPart(null, null, 20L)), parts)
    }

    @Test
    fun `with up to five known courses there is no part for the others`() {
        assertEquals(listOf(1, 2), storageBarParts(listOf(course(1, 20L), course(2, 10L))).map { it.courseId })
    }
}
