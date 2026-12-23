package it.polimi.webeep.feature.fileviewer.presentation.components.pdf

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PdfZoomRegionsTest {

    private val regions = PdfZoomRegions<String>()
    private val rendered = mutableListOf<Int>()

    private fun region(left: Float = 0f) = PageRegion(PageRect(left, 0f, 1f, 1f), 100, 100)

    private suspend fun render(targets: Map<Int, PageRegion>, scale: Float = 2f) =
        regions.render(targets, scale) { page, _ -> "bitmap $page".also { rendered.add(page) } }

    @Test
    fun `regions are rendered only when zoomed and still`() {
        assertFalse(shouldRenderRegions(scale = 1f, moving = false))
        assertFalse(shouldRenderRegions(scale = 1.2f, moving = false))
        assertFalse(shouldRenderRegions(scale = 2f, moving = true))
        assertTrue(shouldRenderRegions(scale = 2f, moving = false))
    }

    @Test
    fun `each page gets one region which is not rendered twice`() = runTest {
        render(mapOf(0 to region(), 1 to region()))
        render(mapOf(0 to region(), 1 to region(left = 0.5f)))

        assertEquals(listOf(0, 1, 1), rendered)
        assertEquals(region(left = 0.5f), regions[1]?.region)
    }

    @Test
    fun `a page leaving the screen loses its region`() = runTest {
        render(mapOf(0 to region(), 1 to region()))

        regions.prune(visiblePages = setOf(1), scale = 2f)

        assertNull(regions[0])
        assertNotNull(regions[1])
    }

    @Test
    fun `a zoom change over one percent drops the region`() = runTest {
        render(mapOf(0 to region()))

        regions.prune(setOf(0), scale = 2.01f)
        assertNotNull(regions[0])

        regions.prune(setOf(0), scale = 2.05f)
        assertNull(regions[0])
    }

    @Test
    fun `a failed render leaves what was there`() = runTest {
        render(mapOf(0 to region()))

        regions.render(mapOf(0 to region(left = 0.5f), 1 to region()), 2f) { _, _ -> null }

        assertEquals(region(), regions[0]?.region)
        assertNull(regions[1])
    }
}
