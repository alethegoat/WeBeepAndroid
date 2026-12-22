package it.polimi.webeep.feature.settings.presentation.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import it.polimi.webeep.R
import it.polimi.webeep.core.ui.components.GroupPosition
import it.polimi.webeep.core.ui.components.GroupedListGap
import it.polimi.webeep.core.ui.components.GroupedListItem
import it.polimi.webeep.core.ui.components.SettingsRow
import it.polimi.webeep.core.ui.components.SettingsSectionTitle
import it.polimi.webeep.core.ui.util.fileCountAndSize
import it.polimi.webeep.feature.settings.presentation.StorageSummary

/** The space the downloads take; opens the screen that deletes them. [summary] is null until it is known. */
@Composable
fun StorageSection(summary: StorageSummary?, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(GroupedListGap)) {
        SettingsSectionTitle(stringResource(R.string.settings_section_storage))
        GroupedListItem(position = GroupPosition.SINGLE) {
            SettingsRow(
                icon = Icons.Rounded.Folder,
                title = stringResource(R.string.storage_title),
                subtitle = summary?.let {
                    if (it.fileCount == 0) stringResource(R.string.storage_no_files) else fileCountAndSize(it.fileCount, it.totalBytes)
                },
                modifier = Modifier.clickable(role = Role.Button, onClick = onClick)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
