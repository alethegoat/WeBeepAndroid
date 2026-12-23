package it.polimi.webeep.feature.dashboard.presentation.components

import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import it.polimi.webeep.R
import it.polimi.webeep.core.ui.components.HighlightCard
import it.polimi.webeep.core.ui.theme.WeBeepSpacing

/** Explains what notifications are for before the system asks for the permission. */
@Composable
fun NotificationPromptCard(onEnable: () -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    HighlightCard(
        title = stringResource(R.string.notification_prompt_title),
        body = stringResource(R.string.notification_prompt_body),
        modifier = modifier,
        icon = Icons.Outlined.Notifications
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
