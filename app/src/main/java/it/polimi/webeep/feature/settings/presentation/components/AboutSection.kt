package it.polimi.webeep.feature.settings.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import it.polimi.webeep.R
import it.polimi.webeep.core.ui.components.GroupPosition
import it.polimi.webeep.core.ui.components.GroupedListGap
import it.polimi.webeep.core.ui.components.GroupedListItem
import it.polimi.webeep.core.ui.components.SettingsRow
import it.polimi.webeep.core.ui.components.SettingsSectionTitle

/** Facts about the installed app. */
@Composable
fun AboutSection(versionName: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(GroupedListGap)) {
        SettingsSectionTitle(stringResource(R.string.settings_section_about))
        GroupedListItem(position = GroupPosition.SINGLE) {
            // Read as one item: nothing here can be tapped.
            SettingsRow(
                icon = Icons.Rounded.Info,
                title = stringResource(R.string.settings_version),
                subtitle = versionName,
                modifier = Modifier.semantics(mergeDescendants = true) {}
            )
        }
    }
}
