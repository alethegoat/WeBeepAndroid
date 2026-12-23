package it.polimi.webeep.feature.auth.presentation.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import it.polimi.webeep.core.ui.theme.WeBeepMotion
import it.polimi.webeep.core.ui.util.LocalReduceMotion

/**
 * Fades the content in once [visible] while it moves into place from [fromY] pixels away. Nothing is clipped on
 * the way, shadows included, which an animated visibility with a slide would do.
 */
@Composable
internal fun Modifier.loginEntrance(visible: Boolean, fromY: Float = 0f): Modifier {
    val progress by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = WeBeepMotion.enter(WeBeepMotion.LONG_MS, LocalReduceMotion.current),
        label = "login_entrance"
    )
    return graphicsLayer {
        alpha = progress
        translationY = (1f - progress) * fromY
        // The default draws a translucent layer off screen first, at its own size, which cuts the shadows.
        compositingStrategy = CompositingStrategy.ModulateAlpha
    }
}
