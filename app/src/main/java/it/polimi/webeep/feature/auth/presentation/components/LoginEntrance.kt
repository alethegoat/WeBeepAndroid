package it.polimi.webeep.feature.auth.presentation.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import it.polimi.webeep.core.ui.theme.WeBeepMotion
import it.polimi.webeep.core.ui.util.LocalReduceMotion

/** Room around the content for its shadows, larger than the deepest one. */
private val ShadowRoom = 48.dp

/**
 * Fades the content in once [visible] while it moves into place from [fromY] pixels away. The content and its shadows
 * fade as one picture: drawn one by one, the shadows would show through what is still translucent above them.
 */
@Composable
internal fun Modifier.loginEntrance(visible: Boolean, fromY: Float = 0f): Modifier {
    val progress by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = WeBeepMotion.enter(WeBeepMotion.LONG_MS, LocalReduceMotion.current),
        label = "login_entrance"
    )
    // A translucent layer is drawn off screen at its own size, which must then include the shadows.
    return bleed(ShadowRoom)
        .graphicsLayer {
            alpha = progress
            translationY = (1f - progress) * fromY
        }
        .padding(ShadowRoom)
}

/** Lets what follows be [room] larger on every side without taking more space in the layout. */
private fun Modifier.bleed(room: Dp) = layout { measurable, constraints ->
    val extra = room.roundToPx()
    val placeable = measurable.measure(constraints.offset(horizontal = 2 * extra, vertical = 2 * extra))
    layout(placeable.width - 2 * extra, placeable.height - 2 * extra) { placeable.place(-extra, -extra) }
}
