package it.polimi.webeep.feature.course.presentation.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import it.polimi.webeep.R
import it.polimi.webeep.core.ui.components.RowIconSize
import it.polimi.webeep.core.ui.theme.WeBeepMotion
import it.polimi.webeep.core.ui.theme.WeBeepSpacing
import it.polimi.webeep.core.ui.util.LocalReduceMotion
import it.polimi.webeep.feature.download.domain.model.DownloadState

internal const val OPENS_BROWSER_TAG = "opens_browser"

/** Indentation added for every nested folder level. */
private val FolderIndentStep = WeBeepSpacing.sm

/** Deeper levels stop indenting so long file names stay readable. */
private const val MAX_VISUAL_INDENT_LEVELS = 3

internal fun indentFor(depth: Int): Dp = FolderIndentStep * depth.coerceIn(0, MAX_VISUAL_INDENT_LEVELS)

/** The second line of a file row: what the file is and, when there is something to say, where its download stands. */
@Composable
internal fun fileMeta(meta: String, state: DownloadState): String {
    val status = when (state) {
        DownloadState.Queued -> stringResource(R.string.download_status_queued)
        is DownloadState.Downloading -> state.percent?.let { stringResource(R.string.download_status_percent, it) }
        DownloadState.UpdateAvailable -> stringResource(R.string.download_status_update)
        is DownloadState.Failed ->
            stringResource(if (state.outOfSpace) R.string.download_status_no_space else R.string.download_status_failed)
        DownloadState.NotStarted, DownloadState.Completed -> null
    }
    return listOfNotNull(meta.ifBlank { null }, status).joinToString(" · ")
}

/** What screen readers say of a row that opens and closes what follows it. */
internal data class ExpandLabels(val state: String, val click: String)

@Composable
internal fun expandLabels(expanded: Boolean) = ExpandLabels(
    state = stringResource(if (expanded) R.string.state_expanded else R.string.state_collapsed),
    click = stringResource(if (expanded) R.string.click_collapse else R.string.click_expand)
)

/** Makes a row open and close, saying through [labels] which of the two it is and what a tap does. */
internal fun Modifier.expandable(labels: ExpandLabels, onClick: () -> Unit): Modifier =
    clickable(role = Role.Button, onClickLabel = labels.click, onClick = onClick)
        .semantics { stateDescription = labels.state }

/** Ends the row of a link that leaves the app, in the column of the other actions; the row's click label says the same. */
@Composable
internal fun OpensBrowserIcon(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(WeBeepSpacing.touchTarget)
            .testTag(OPENS_BROWSER_TAG),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(RowIconSize)
        )
    }
}

/** Chevron that rotates when [expanded] changes, instant when reduce-motion is on. Decorative: see [expandable]. */
@Composable
internal fun ExpandChevron(expanded: Boolean, modifier: Modifier = Modifier) {
    val reduceMotion = LocalReduceMotion.current
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = WeBeepMotion.smooth(reduceMotion = reduceMotion),
        label = "chevron_rotation"
    )
    Box(
        modifier = modifier.size(WeBeepSpacing.touchTarget),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.ExpandMore,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .size(RowIconSize)
                .graphicsLayer { rotationZ = rotation }
        )
    }
}
