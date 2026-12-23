package it.polimi.webeep.navigation

import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.material3.adaptive.separatingVerticalHingeBounds
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import it.polimi.webeep.core.ui.util.WindowSize
import it.polimi.webeep.core.ui.util.WindowWidthClass
import it.polimi.webeep.core.ui.util.currentWindowSize

/** Below this a window is a phone on its side: two panes would leave a few rows to each. */
private val MinWindowHeight = 480.dp

/** A pane at least as wide as a small phone. */
private val MinPaneWidth = 320.dp

private val ListWidth = 360.dp
private val WideListWidth = 412.dp
private val WideWindow = 1200.dp

/** Course list and open course side by side: the list takes [listWidth], then [gap] is left empty for a hinge. */
internal data class PaneLayout(val listWidth: Dp, val gap: Dp = 0.dp)

/**
 * The two panes for a [window], or null where one screen at a time reads better. A [hinge] that divides the window decides
 * where they meet, also in windows that would otherwise be too narrow for two.
 */
internal fun paneLayoutFor(window: WindowSize, hinge: DpRect?): PaneLayout? = when {
    window.height < MinWindowHeight -> null
    hinge != null && hinge.left >= MinPaneWidth && window.width - hinge.right >= MinPaneWidth ->
        PaneLayout(listWidth = hinge.left, gap = hinge.right - hinge.left)
    window.widthClass != WindowWidthClass.EXPANDED -> null
    else -> PaneLayout(listWidth = if (window.width >= WideWindow) WideListWidth else ListWidth)
}

/** [paneLayoutFor] the current window; recomposes when it is resized, rotated or folded. */
@Composable
internal fun currentPaneLayout(): PaneLayout? {
    val hinge = currentWindowAdaptiveInfoV2().windowPosture.separatingVerticalHingeBounds.firstOrNull()
    val hingeInDp = hinge?.let {
        with(LocalDensity.current) { DpRect(it.left.toDp(), it.top.toDp(), it.right.toDp(), it.bottom.toDp()) }
    }
    return paneLayoutFor(currentWindowSize(), hingeInDp)
}
