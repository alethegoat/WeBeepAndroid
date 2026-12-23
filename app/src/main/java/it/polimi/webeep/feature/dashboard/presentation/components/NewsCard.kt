package it.polimi.webeep.feature.dashboard.presentation.components

import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import it.polimi.webeep.R
import it.polimi.webeep.core.ui.components.HighlightCard
import it.polimi.webeep.core.ui.theme.WeBeepSpacing

/** Says how many files changed since the user last looked, in how many courses, and leads to them. */
@Composable
fun NewsCard(fileCount: Int, courseCount: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    HighlightCard(
        title = pluralStringResource(R.plurals.news_card_title, fileCount, fileCount),
        body = pluralStringResource(R.plurals.news_card_body, courseCount, courseCount),
        modifier = modifier,
        icon = Icons.Rounded.Notifications
    ) {
        Button(onClick = onClick, modifier = Modifier.heightIn(min = WeBeepSpacing.touchTarget)) {
            Text(stringResource(R.string.news_card_action))
        }
    }
}
