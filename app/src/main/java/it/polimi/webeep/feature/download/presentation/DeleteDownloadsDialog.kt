package it.polimi.webeep.feature.download.presentation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import it.polimi.webeep.R
import it.polimi.webeep.core.common.FileUtils

/** Asks before deleting [target], saying how much goes. */
@Composable
internal fun DeleteDownloadsDialog(
    target: DeleteTarget,
    files: StorageContent.Files,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val course = (target as? DeleteTarget.Course)?.let { asked -> files.courses.firstOrNull { it.courseId == asked.courseId } }
    val count = course?.fileCount ?: files.fileCount
    val size = FileUtils.formatFileSize(course?.sizeBytes ?: files.totalBytes)
    val what = pluralStringResource(R.plurals.storage_delete_message, count, count, size)
    val title = when {
        target == DeleteTarget.All -> stringResource(R.string.storage_delete_all_title)
        course?.title != null -> stringResource(R.string.storage_delete_course_title, course.title)
        else -> stringResource(R.string.storage_delete_other_title)
    }
    val message = if (target == DeleteTarget.All) "$what ${stringResource(R.string.storage_delete_all_running)}" else what
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = modifier,
        icon = { Icon(imageVector = Icons.Rounded.Delete, contentDescription = null) },
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
            ) {
                Text(stringResource(R.string.delete))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}
