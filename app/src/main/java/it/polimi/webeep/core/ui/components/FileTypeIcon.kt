package it.polimi.webeep.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import it.polimi.webeep.core.ui.icons.FileIcons
import it.polimi.webeep.core.ui.icons.FileKind
import it.polimi.webeep.core.ui.icons.fileKindOf
import it.polimi.webeep.core.ui.theme.WeBeepColors

/** Size of the tinted square that hosts a file-type icon. */
val FileIconContainerSize = 40.dp

/** Standard Material icon size used inside rows and icon buttons. */
val RowIconSize = 24.dp

private const val FILE_ICON_BACKGROUND_ALPHA = 0.14f

fun fileIconAndColor(filename: String, colors: WeBeepColors): Pair<ImageVector, Color> = fileIconAndColor(fileKindOf(filename), colors)

fun fileIconAndColor(kind: FileKind, colors: WeBeepColors): Pair<ImageVector, Color> = when (kind) {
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

/** Tinted rounded square with a file-type glyph, decorative. */
@Composable
fun FileTypeIcon(icon: ImageVector, tint: Color, modifier: Modifier = Modifier) {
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
