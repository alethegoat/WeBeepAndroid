package it.polimi.webeep.feature.course.presentation.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import it.polimi.webeep.R
import it.polimi.webeep.core.common.FileUtils
import it.polimi.webeep.feature.course.presentation.BulkDownloadPrompt

/** Says how much "download all" takes before it starts, or that it does not fit. */
@Composable
internal fun BulkDownloadDialog(prompt: BulkDownloadPrompt, onConfirm: () -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    val count = prompt.files.size
    val size = FileUtils.formatFileSize(prompt.knownBytes)
    val title = if (prompt.notEnoughSpace) {
        stringResource(R.string.bulk_download_no_space_title)
    } else {
        pluralStringResource(R.plurals.bulk_download_title, count, count)
    }
    val message = when {
        prompt.notEnoughSpace -> stringResource(
            if (prompt.hasUnknownSizes) R.string.bulk_download_no_space_at_least else R.string.bulk_download_no_space_about,
            size,
            FileUtils.formatFileSize(prompt.freeBytes)
        )
        prompt.knownBytes == 0L -> stringResource(R.string.bulk_download_message_unknown)
        prompt.hasUnknownSizes -> stringResource(R.string.bulk_download_message_at_least, size)
        else -> stringResource(R.string.bulk_download_message_about, size)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = modifier,
        icon = { Icon(imageVector = Icons.Rounded.DownloadForOffline, contentDescription = null) },
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            if (prompt.notEnoughSpace) {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) }
            } else {
                TextButton(onClick = onConfirm) { Text(stringResource(R.string.file_viewer_download)) }
            }
        },
        dismissButton = if (prompt.notEnoughSpace) {
            null
        } else {
            { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
        }
    )
}
