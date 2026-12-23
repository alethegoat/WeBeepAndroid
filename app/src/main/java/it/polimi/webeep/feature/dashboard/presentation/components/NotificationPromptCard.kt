package it.polimi.webeep.feature.dashboard.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import it.polimi.webeep.R
import it.polimi.webeep.core.ui.theme.WeBeepSpacing

/** Explains what notifications are for before the system asks for the permission. */
@Composable
fun NotificationPromptCard(onEnable: () -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = modifier
            .fillMaxWidth()
            // TalkBack reads the text and both buttons together, before moving on to the courses.
            .semantics { isTraversalGroup = true }
    ) {
        Column(
            modifier = Modifier.padding(WeBeepSpacing.md),
            verticalArrangement = Arrangement.spacedBy(WeBeepSpacing.xs)
        ) {
            Column(
                modifier = Modifier.semantics(mergeDescendants = true) { heading() },
                verticalArrangement = Arrangement.spacedBy(WeBeepSpacing.xxs)
            ) {
                Text(text = stringResource(R.string.notification_prompt_title), style = MaterialTheme.typography.titleMedium)
                Text(text = stringResource(R.string.notification_prompt_body), style = MaterialTheme.typography.bodyMedium)
            }
            // Wraps the buttons onto two lines with large fonts.
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(WeBeepSpacing.xs, Alignment.End)
            ) {
                TextButton(
                    onClick = onDismiss,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSecondaryContainer),
                    modifier = Modifier.heightIn(min = WeBeepSpacing.touchTarget)
                ) {
                    Text(stringResource(R.string.notification_prompt_dismiss))
                }
                Button(onClick = onEnable, modifier = Modifier.heightIn(min = WeBeepSpacing.touchTarget)) {
                    Text(stringResource(R.string.notification_prompt_enable))
                }
            }
        }
    }
}
