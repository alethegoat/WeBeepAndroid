package it.polimi.webeep.feature.dashboard.presentation.components

import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import it.polimi.webeep.R
import it.polimi.webeep.core.ui.components.HighlightCard
import it.polimi.webeep.core.ui.theme.WeBeepSpacing
import it.polimi.webeep.core.ui.util.dueText
import it.polimi.webeep.core.ui.util.rememberCurrentTime
import it.polimi.webeep.feature.dashboard.presentation.NextDeadline
import java.time.ZoneId

/** Says what is due next and leads to all the deadlines. */
@Composable
fun DeadlineCard(deadline: NextDeadline, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val due = LocalContext.current.dueText(deadline.dueAt, rememberCurrentTime(), ZoneId.systemDefault())
    HighlightCard(
        title = deadline.name.ifBlank { stringResource(R.string.deadline_notification_title) },
        body = listOf(due, deadline.courseTitle).filter { it.isNotBlank() }.joinToString(" · "),
        modifier = modifier,
        icon = Icons.Rounded.Event
    ) {
        Button(onClick = onClick, modifier = Modifier.heightIn(min = WeBeepSpacing.touchTarget)) {
            Text(stringResource(R.string.deadline_card_action))
        }
    }
}
