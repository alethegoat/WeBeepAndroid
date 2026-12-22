package it.polimi.webeep.core.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import org.junit.Assert.assertEquals
import org.junit.Test

class AuroraPositionTest {

    @Test
    fun `on the reference phone the glows stay where they were tuned`() {
        assertEquals(Offset(280f, 220f), auroraCenter(280f, 220f, Size(1080f, 2400f)))
        assertEquals(Offset(-180f, 1400f), auroraCenter(-180f, 1400f, Size(1080f, 2400f)))
    }

    @Test
    fun `on a landscape tablet the glows keep their relative place`() {
        val center = auroraCenter(860f, 960f, Size(2560f, 1600f))

        assertEquals(860f / 1080f * 2560f, center.x, 0.01f)
        assertEquals(640f, center.y, 0.01f)
    }
}
