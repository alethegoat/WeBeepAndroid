package it.polimi.webeep.feature.course.presentation.components

import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import it.polimi.webeep.R
import it.polimi.webeep.core.ui.components.DownloadProgressButton
import it.polimi.webeep.core.ui.theme.WeBeepSpacing
import it.polimi.webeep.feature.course.presentation.BulkAction
import it.polimi.webeep.feature.course.presentation.CourseDetailAction

/** "Download all" or "stop all" for the section or folder [name]; takes no space when there is neither to offer. */
@Composable
internal fun BulkActionButton(action: BulkAction, name: String, onAction: (CourseDetailAction) -> Unit, modifier: Modifier = Modifier) {
    when (action) {
        BulkAction.None -> Unit
        is BulkAction.Download -> IconButton(
            onClick = { onAction(CourseDetailAction.RequestBulkDownload(action.files)) },
            modifier = modifier.size(WeBeepSpacing.touchTarget)
        ) {
            Icon(
                imageVector = Icons.Rounded.DownloadForOffline,
                contentDescription = stringResource(R.string.cd_download_all, name),
                tint = MaterialTheme.colorScheme.primary
            )
        }
        is BulkAction.Cancel -> DownloadProgressButton(
            percent = null,
            onCancel = { onAction(CourseDetailAction.CancelBulkDownload(action.files)) },
            modifier = modifier,
            description = stringResource(R.string.cd_cancel_all_downloads, name)
        )
    }
}
