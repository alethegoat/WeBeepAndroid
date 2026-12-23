package it.polimi.webeep.feature.course.presentation.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import it.polimi.webeep.R
import it.polimi.webeep.core.ui.icons.FileIcons
import it.polimi.webeep.core.ui.icons.FileKind
import it.polimi.webeep.core.ui.icons.fileKindOf
import it.polimi.webeep.core.ui.theme.WeBeepColors
import it.polimi.webeep.core.ui.theme.WeBeepMotion
import it.polimi.webeep.core.ui.theme.WeBeepSpacing
import it.polimi.webeep.core.ui.util.LocalReduceMotion
import it.polimi.webeep.feature.download.domain.model.DownloadState

/** Size of the tinted square that hosts a file-type icon. */
internal val FileIconContainerSize = 40.dp

/** Standard Material icon size used inside rows and icon buttons. */
internal val RowIconSize = 24.dp

/** Indentation added for every nested folder level. */
private val FolderIndentStep = WeBeepSpacing.sm

/** Deeper levels stop indenting so long file names stay readable. */
private const val MAX_VISUAL_INDENT_LEVELS = 3

private const val FILE_ICON_BACKGROUND_ALPHA = 0.14f

internal fun indentFor(depth: Int): Dp = FolderIndentStep * depth.coerceIn(0, MAX_VISUAL_INDENT_LEVELS)

internal fun fileIconAndColor(filename: String, colors: WeBeepColors): Pair<ImageVector, Color> =
    fileIconAndColor(fileKindOf(filename), colors)

internal fun fileIconAndColor(kind: FileKind, colors: WeBeepColors): Pair<ImageVector, Color> = when (kind) {
    FileKind.Pdf -> FileIcons.Pdf to colors.filePdf
    FileKind.Document -> FileIcons.Document to colors.fileWord
    FileKind.Sheet -> FileIcons.Sheet to colors.fileExcel
    FileKind.Slides -> FileIcons.Slides to colors.filePowerPoint
    FileKind.Archive -> FileIcons.Archive to colors.fileZip
    FileKind.Image -> FileIcons.Image to colors.fileMedia
    FileKind.Video -> FileIcons.Video to colors.fileMedia
    FileKind.Audio -> FileIcons.Audio to colors.fileMedia
    FileKind.Code -> FileIcons.Code to colors.fileCode
    FileKind.Text -> FileIcons.Text to colors.fileGeneric
    FileKind.Generic -> FileIcons.Generic to colors.fileGeneric
    FileKind.Link -> FileIcons.Link to colors.fileLink
    FileKind.Folder -> FileIcons.Folder to colors.fileFolder
}

/** The second line of a file row: its size and, when there is something to say, where its download stands. */
@Composable
internal fun fileMeta(formattedSize: String, state: DownloadState): String {
    val status = when (state) {
        DownloadState.Queued -> stringResource(R.string.download_status_queued)
        is DownloadState.Downloading -> state.percent?.let { stringResource(R.string.download_status_percent, it) }
        DownloadState.UpdateAvailable -> stringResource(R.string.download_status_update)
        is DownloadState.Failed ->
            stringResource(if (state.outOfSpace) R.string.download_status_no_space else R.string.download_status_failed)
        DownloadState.NotStarted, DownloadState.Completed -> null
    }
    return listOfNotNull(formattedSize.ifBlank { null }, status).joinToString(" · ")
}

/** Tinted rounded square with a file-type glyph; decorative unless it has a [contentDescription]. */
@Composable
internal fun FileTypeIcon(icon: ImageVector, tint: Color, modifier: Modifier = Modifier, contentDescription: String? = null) {
    Box(
        modifier = modifier
            .size(FileIconContainerSize)
            .clip(MaterialTheme.shapes.small)
            .background(tint.copy(alpha = FILE_ICON_BACKGROUND_ALPHA)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(RowIconSize)
        )
    }
}

/** Chevron that rotates when [expanded] changes, instant when reduce-motion is on. */
@Composable
internal fun ExpandChevron(expanded: Boolean, contentDescription: String?, modifier: Modifier = Modifier) {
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
            contentDescription = contentDescription,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .size(RowIconSize)
                .graphicsLayer { rotationZ = rotation }
        )
    }
}

/** Name (max 2 lines) plus optional metadata line, shared by module and file rows. */
@Composable
internal fun RowLabels(title: String, meta: String?, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        if (!meta.isNullOrBlank()) {
            Text(
                text = meta,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
