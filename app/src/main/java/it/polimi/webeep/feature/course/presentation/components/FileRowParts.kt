package it.polimi.webeep.feature.course.presentation.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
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

internal const val OPENS_BROWSER_TAG = "opens_browser"

/** Indentation added for every nested folder level. */
private val FolderIndentStep = WeBeepSpacing.sm

/** Deeper levels stop indenting so long file names stay readable. */
private const val MAX_VISUAL_INDENT_LEVELS = 3

/** Only a very long site name reaches it. */
private const val MAX_META_LINES = 5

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

/** Tinted rounded square with a file-type glyph, decorative. */
@Composable
internal fun FileTypeIcon(icon: ImageVector, tint: Color, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(FileIconContainerSize)
            .clip(MaterialTheme.shapes.small)
            .background(tint.copy(alpha = FILE_ICON_BACKGROUND_ALPHA)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(RowIconSize)
        )
    }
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

/**
 * Name (max 2 lines) plus optional metadata, shared by module and file rows. The metadata ends with the state of the
 * download, so it gets the lines that takes with large text. [tabularFigures] keeps it still while a percentage changes.
 */
@Composable
internal fun RowLabels(title: String, meta: String?, modifier: Modifier = Modifier, tabularFigures: Boolean = false) {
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
                style = MaterialTheme.typography.bodySmall.let { if (tabularFigures) it.copy(fontFeatureSettings = "tnum") else it },
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = MAX_META_LINES,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
