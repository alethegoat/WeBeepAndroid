package it.polimi.webeep.core.ui.util

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ZoomStateTest {

    private fun zoomedTo(scale: Float, maxScale: Float = 5f) = ZoomState(maxScale).apply {
        onSizeChanged(IntSize(100, 200))
        applyGesture(centroid = center(), zoom = scale, pan = Offset.Zero)
    }

    @Test
    fun `from each step the next one up and down is chosen`() {
        val steps = listOf(1f, 1.5f, 2f, 3f, 5f)

        steps.zipWithNext().forEach { (lower, upper) ->
            assertEquals(upper, zoomedTo(lower).stepIn())
            assertEquals(lower, zoomedTo(upper).stepOut())
        }
    }

    @Test
    fun `from between two steps each button goes to the nearer side of its own`() {
        val zoom = zoomedTo(2.5f)

        assertEquals(3f, zoom.stepIn())
        assertEquals(2f, zoom.stepOut())
    }

    @Test
    fun `a scale a hair away from a step counts as that step`() {
        assertEquals(2f, zoomedTo(1.499f).stepIn())
        assertEquals(1f, zoomedTo(1.501f).stepOut())
    }

    @Test
    fun `at the ends there is nowhere further to go`() {
        val original = zoomedTo(1f)
        val largest = zoomedTo(5f)

        assertEquals(1f, original.stepOut())
        assertFalse(original.isZoomed)
        assertTrue(original.canZoomIn)
        assertEquals(5f, largest.stepIn())
        assertFalse(largest.canZoomIn)
        assertTrue(largest.isZoomed)
    }

    @Test
    fun `steps stay within the maximum scale`() {
        assertEquals(2.5f, zoomedTo(2f, maxScale = 2.5f).stepIn())
        assertEquals(2f, zoomedTo(2.5f, maxScale = 2.5f).stepOut())
    }
}
