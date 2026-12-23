package it.polimi.webeep.feature.course.presentation.components

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Update
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import it.polimi.webeep.R
import it.polimi.webeep.core.ui.components.DownloadProgressButton
import it.polimi.webeep.core.ui.components.RowIconSize
import it.polimi.webeep.core.ui.theme.WeBeepMotion
import it.polimi.webeep.core.ui.theme.WeBeepTheme
import it.polimi.webeep.core.ui.util.LocalReduceMotion
import it.polimi.webeep.feature.download.domain.model.DownloadState

private const val CHECK_GROW_MS = 150

/**
 * Compact download / cancel / open action: 48dp touch target, 24dp icon, no filled circle.
 * A plain switch, not a crossfade: every visible file row has one, and the state
 * changes rarely.
 */
@Composable
internal fun FileActionButton(
    state: DownloadState,
    onDownloadClick: () -> Unit,
    onCancelClick: () -> Unit,
    onOpenClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Only a row that watched the download sees its check grow in; one that was complete from the start just has it.
    var sawDownload by remember { mutableStateOf(false) }
    if (state is DownloadState.Queued || state is DownloadState.Downloading) SideEffect { sawDownload = true }
    val reduceMotion = LocalReduceMotion.current
    when (state) {
        DownloadState.NotStarted -> FileActionIcon(
            icon = Icons.Rounded.Download,
            tint = MaterialTheme.colorScheme.primary,
            contentDescription = stringResource(R.string.cd_download_resource),
            onClick = onDownloadClick,
            modifier = modifier
        )
        DownloadState.Queued -> DownloadProgressButton(percent = null, onCancel = onCancelClick, modifier = modifier)
        is DownloadState.Downloading -> DownloadProgressButton(percent = state.percent, onCancel = onCancelClick, modifier = modifier)
        DownloadState.Completed -> CompletedAction(grows = sawDownload && !reduceMotion, onClick = onOpenClick, modifier = modifier)
        DownloadState.UpdateAvailable -> FileActionIcon(
            icon = Icons.Rounded.Update,
            tint = MaterialTheme.colorScheme.primary,
            contentDescription = stringResource(R.string.cd_update_file),
            onClick = onDownloadClick,
            modifier = modifier
        )
        is DownloadState.Failed -> FileActionIcon(
            icon = Icons.Rounded.ErrorOutline,
            tint = MaterialTheme.colorScheme.error,
            contentDescription = stringResource(R.string.cd_error_retry),
            onClick = onDownloadClick,
            modifier = modifier
        )
    }
}

/** The check of a file on the device; with [grows] it scales up from nothing, leaving the touch target as it is. */
@Composable
private fun CompletedAction(grows: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val scale = remember { Animatable(if (grows) 0f else 1f) }
    LaunchedEffect(scale) { scale.animateTo(1f, WeBeepMotion.enter(CHECK_GROW_MS)) }
    FileActionIcon(
        icon = Icons.Rounded.CheckCircle,
        tint = WeBeepTheme.colors.success,
        contentDescription = stringResource(R.string.cd_open_file),
        onClick = onClick,
        modifier = modifier,
        iconModifier = Modifier.graphicsLayer {
            scaleX = scale.value
            scaleY = scale.value
        }
    )
}

@Composable
private fun FileActionIcon(
    icon: ImageVector,
    tint: Color,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconModifier: Modifier = Modifier
) {
    IconButton(onClick = onClick, modifier = modifier) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = iconModifier.size(RowIconSize)
        )
    }
}
