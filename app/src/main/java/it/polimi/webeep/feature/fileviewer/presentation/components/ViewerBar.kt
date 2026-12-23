package it.polimi.webeep.feature.fileviewer.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import it.polimi.webeep.R
import it.polimi.webeep.core.ui.theme.MEDIA_BAR_SCRIM_ALPHA
import it.polimi.webeep.core.ui.theme.WeBeepMotion
import it.polimi.webeep.core.ui.theme.WeBeepSpacing
import it.polimi.webeep.core.ui.theme.WeBeepTheme
import it.polimi.webeep.core.ui.util.LocalReduceMotion
import it.polimi.webeep.core.ui.util.ZoomState
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/** Room under the content for the floating bar, so that it never covers the end of a document. */
internal val ViewerBarClearance = 72.dp

/** The widest zoom level, whose room the zoom readout always takes. */
private const val WIDEST_ZOOM_PERCENT = 500

/** Above the navigation bar and clear of the cutouts, also while the system bars are hidden. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Modifier.floatingAtBottom(): Modifier = windowInsetsPadding(
    WindowInsets.navigationBarsIgnoringVisibility
        .union(WindowInsets.displayCutout)
        .only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
).padding(bottom = WeBeepSpacing.md)

/**
 * The floating toolbar of the viewer: zoom out, [middle], zoom in. It is shown and hidden with the top bar.
 */
@Composable
internal fun ViewerZoomBar(visible: Boolean, zoomState: ZoomState, modifier: Modifier = Modifier, middle: @Composable () -> Unit) {
    val reduceMotion = LocalReduceMotion.current
    val coroutineScope = rememberCoroutineScope()
    // Derived, so that a pinch recomposes the bar only when a button changes.
    val canZoomOut by remember(zoomState) { derivedStateOf { zoomState.isZoomed } }
    val canZoomIn by remember(zoomState) { derivedStateOf { zoomState.canZoomIn } }
    val zoomTo = { scale: Float ->
        coroutineScope.launch { zoomState.animateTo(scale, zoomState.center(), WeBeepMotion.smooth(reduceMotion = reduceMotion)) }
    }
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(WeBeepMotion.enter(reduceMotion = reduceMotion)) +
            slideInVertically(WeBeepMotion.enter(reduceMotion = reduceMotion)) { it / 2 },
        exit = fadeOut(WeBeepMotion.exit(reduceMotion = reduceMotion)) +
            slideOutVertically(WeBeepMotion.exit(reduceMotion = reduceMotion)) { it / 2 },
        modifier = modifier.floatingAtBottom()
    ) {
        Surface(
            shape = CircleShape,
            color = WeBeepTheme.colors.mediaScrim.copy(alpha = MEDIA_BAR_SCRIM_ALPHA),
            contentColor = WeBeepTheme.colors.onMedia,
            // Taps that miss an enabled button stop here instead of hiding the chrome.
            modifier = Modifier.pointerInput(Unit) { detectTapGestures { } }
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { zoomTo(zoomState.stepOut()) }, enabled = canZoomOut) {
                    Icon(Icons.Rounded.Remove, contentDescription = stringResource(R.string.file_viewer_zoom_out))
                }
                middle()
                IconButton(onClick = { zoomTo(zoomState.stepIn()) }, enabled = canZoomIn) {
                    Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.file_viewer_zoom_in))
                }
            }
        }
    }
}

/** "3 / 12" in the middle of the bar; [onClick] asks for a page. [currentPage] is zero-based. */
@Composable
internal fun BarPageButton(currentPage: Int, pageCount: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val description = stringResource(R.string.cd_file_viewer_page, currentPage + 1, pageCount)
    BarMiddleButton(
        text = pageLabel(currentPage, pageCount),
        widest = pageLabel(pageCount - 1, pageCount),
        onClick = onClick,
        modifier = modifier.semantics { contentDescription = description }
    )
}

/** The zoom level in the middle of the bar; [onClick] goes back to the original size. */
@Composable
internal fun BarZoomButton(zoomState: ZoomState, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val percent by remember(zoomState) { derivedStateOf { (zoomState.scale * 100).roundToInt() } }
    val value = stringResource(R.string.file_viewer_zoom_value, percent)
    val description = stringResource(R.string.file_viewer_original_size)
    BarMiddleButton(
        text = value,
        widest = stringResource(R.string.file_viewer_zoom_value, WIDEST_ZOOM_PERCENT),
        onClick = onClick,
        modifier = modifier.semantics {
            contentDescription = description
            stateDescription = value
        }
    )
}

/** A button as wide as its [widest] text, with figures of one width, so that the bar does not move as [text] changes. */
@Composable
private fun BarMiddleButton(text: String, widest: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum")
    Box(
        modifier = modifier
            .heightIn(min = WeBeepSpacing.touchTarget)
            .widthIn(min = WeBeepSpacing.touchTarget)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = WeBeepSpacing.xs),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = widest,
            style = style,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier
                .alpha(0f)
                .clearAndSetSemantics { }
        )
        Text(text = text, style = style, color = LocalContentColor.current, maxLines = 1, softWrap = false)
    }
}

/** The page number left on screen while the bar is hidden. It takes no taps and is not read out. */
@Composable
internal fun PagePill(visible: Boolean, currentPage: Int, pageCount: Int, modifier: Modifier = Modifier) {
    val reduceMotion = LocalReduceMotion.current
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(WeBeepMotion.enter(reduceMotion = reduceMotion)),
        exit = fadeOut(WeBeepMotion.exit(reduceMotion = reduceMotion)),
        modifier = modifier.floatingAtBottom()
    ) {
        // A plain box: a Surface would swallow the taps meant for the document.
        Text(
            text = pageLabel(currentPage, pageCount),
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
            color = WeBeepTheme.colors.onMedia,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier
                .background(WeBeepTheme.colors.mediaScrim.copy(alpha = MEDIA_BAR_SCRIM_ALPHA), CircleShape)
                .padding(horizontal = WeBeepSpacing.sm, vertical = WeBeepSpacing.xs)
                .semantics { hideFromAccessibility() }
        )
    }
}

private fun pageLabel(currentPage: Int, pageCount: Int): String = "${currentPage + 1} / $pageCount"
