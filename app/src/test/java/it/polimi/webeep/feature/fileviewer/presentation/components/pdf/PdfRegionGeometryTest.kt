package it.polimi.webeep.feature.fileviewer.presentation.components.pdf

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PdfRegionGeometryTest {

    private val page = PageBounds(left = 0f, top = 0f, width = 1000f, height = 2000f)

    private fun region(scale: Float, offsetX: Float = 0f, offsetY: Float = 0f, bounds: PageBounds = page) =
        visiblePageRegion(1000, 2000, scale, offsetX, offsetY, bounds)

    private fun assertRect(expected: PageRect, actual: PageRect) {
        assertEquals(expected.left, actual.left, DELTA)
        assertEquals(expected.top, actual.top, DELTA)
        assertEquals(expected.right, actual.right, DELTA)
        assertEquals(expected.bottom, actual.bottom, DELTA)
    }

    @Test
    fun `at 1x the whole page is visible`() {
        val region = region(scale = 1f)!!

        assertRect(PageRect(0f, 0f, 1f, 1f), region.rect)
        assertEquals(1000 to 2000, region.width to region.height)
    }

    @Test
    fun `a centred zoom shows the middle`() {
        val region = region(scale = 2f)!!

        assertRect(PageRect(0.25f, 0.25f, 0.75f, 0.75f), region.rect)
        assertEquals(1000 to 2000, region.width to region.height)
    }

    @Test
    fun `panning fully to each corner shows that corner`() {
        // At 2x the offset reaches half the viewport: positive shows the top left.
        assertRect(PageRect(0f, 0f, 0.5f, 0.5f), region(2f, 500f, 1000f)!!.rect)
        assertRect(PageRect(0.5f, 0f, 1f, 0.5f), region(2f, -500f, 1000f)!!.rect)
        assertRect(PageRect(0f, 0.5f, 0.5f, 1f), region(2f, 500f, -1000f)!!.rect)
        assertRect(PageRect(0.5f, 0.5f, 1f, 1f), region(2f, -500f, -1000f)!!.rect)
    }

    @Test
    fun `two visible pages each get their own part`() {
        val upper = region(2f, bounds = PageBounds(0f, 0f, 1000f, 990f))!!
        val lower = region(2f, bounds = PageBounds(0f, 1010f, 1000f, 990f))!!

        assertEquals(1f, upper.rect.bottom, DELTA)
        assertEquals(500f / 990f, upper.rect.top, DELTA)
        assertEquals(0f, lower.rect.top, DELTA)
        assertEquals(490f / 990f, lower.rect.bottom, DELTA)
        assertTrue(upper.height + lower.height <= 2000)
    }

    @Test
    fun `a page narrower than the viewport is bounded by its own edges`() {
        val region = region(1.25f, bounds = PageBounds(left = 200f, top = 0f, width = 600f, height = 2000f))!!

        assertRect(PageRect(0f, 0.1f, 1f, 0.9f), region.rect)
        assertEquals(750 to 2000, region.width to region.height)
    }

    @Test
    fun `a page off screen has no region`() {
        assertNull(region(2f, bounds = PageBounds(0f, 1600f, 1000f, 400f)))
        assertNull(region(1f, bounds = PageBounds(0f, 2000f, 1000f, 400f)))
    }

    @Test
    fun `no side of the bitmap goes past the limit`() {
        val region = visiblePageRegion(10_000, 5_000, 1f, 0f, 0f, PageBounds(0f, 0f, 10_000f, 5_000f))

        assertNotNull(region)
        assertEquals(MAX_REGION_SIDE to MAX_REGION_SIDE / 2, region!!.width to region.height)
    }

    private companion object {
        const val DELTA = 0.0001f
    }
}
