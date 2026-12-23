package it.polimi.webeep.navigation

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import it.polimi.webeep.core.ui.util.WindowSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PaneLayoutTest {

    private fun layout(width: Dp, height: Dp, hinge: DpRect? = null) = paneLayoutFor(WindowSize(width, height), hinge)

    private fun verticalHinge(left: Dp, right: Dp) = DpRect(left, 0.dp, right, 900.dp)

    @Test
    fun `tablets on their side have two panes`() {
        assertEquals(PaneLayout(360.dp), layout(840.dp, 1100.dp))
        assertEquals(PaneLayout(412.dp), layout(1280.dp, 800.dp))
    }

    @Test
    fun `phones and narrow tablets have one, however they are held`() {
        assertNull(layout(400.dp, 860.dp))
        assertNull(layout(915.dp, 412.dp))
        assertNull(layout(600.dp, 960.dp))
        assertNull(layout(800.dp, 1280.dp))
    }

    @Test
    fun `a hinge that divides the window is where the panes meet`() {
        assertEquals(PaneLayout(336.dp), layout(673.dp, 841.dp, verticalHinge(336.dp, 336.dp)))
        assertEquals(PaneLayout(540.dp, gap = 34.dp), layout(1114.dp, 720.dp, verticalHinge(540.dp, 574.dp)))
    }

    @Test
    fun `a hinge near an edge leaves no room for a pane`() {
        assertNull(layout(673.dp, 841.dp, verticalHinge(200.dp, 210.dp)))
        assertEquals(PaneLayout(360.dp), layout(900.dp, 841.dp, verticalHinge(700.dp, 710.dp)))
    }
}
