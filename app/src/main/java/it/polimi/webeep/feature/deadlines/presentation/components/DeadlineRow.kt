package it.polimi.webeep.feature.deadlines.presentation.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import it.polimi.webeep.R
import it.polimi.webeep.core.ui.components.FileTypeIcon
import it.polimi.webeep.core.ui.components.GroupPosition
import it.polimi.webeep.core.ui.components.GroupedListItem
import it.polimi.webeep.core.ui.components.RowLabels
import it.polimi.webeep.core.ui.components.activityIconAndColor
import it.polimi.webeep.core.ui.components.activityNameRes
import it.polimi.webeep.core.ui.theme.WeBeepSpacing
import it.polimi.webeep.core.ui.theme.WeBeepTheme
import it.polimi.webeep.feature.deadlines.presentation.DeadlinePeriod
import it.polimi.webeep.feature.deadlines.presentation.DeadlineUiModel
import it.polimi.webeep.feature.deadlines.presentation.rowDateText
import it.polimi.webeep.feature.deadlines.presentation.timeLeftText
import java.time.ZoneId

/** What to do, by when and in which course. The time left stands out when it is less than a day, the date otherwise. */
@Composable
internal fun DeadlineRow(
    deadline: DeadlineUiModel,
    period: DeadlinePeriod,
    now: Long,
    zone: ZoneId,
    position: GroupPosition,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (icon, color) = activityIconAndColor(deadline.modName, WeBeepTheme.colors)
    val date = LocalContext.current.rowDateText(deadline.dueAt, period, now, zone)
    val timeLeft = LocalResources.current.timeLeftText(deadline.dueAt, now)
    val openLabel = stringResource(R.string.click_open_in_webeep)
    // One element for screen readers also when there is no page to open.
    val behaviour = if (deadline.url != null) {
        Modifier.clickable(role = Role.Button, onClickLabel = openLabel, onClick = onClick)
    } else {
        Modifier.semantics(mergeDescendants = true) {}
    }
    GroupedListItem(position = position, modifier = modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .then(behaviour)
                .padding(horizontal = WeBeepSpacing.md, vertical = WeBeepSpacing.xs)
        ) {
            FileTypeIcon(icon = icon, tint = color)
            Spacer(modifier = Modifier.width(WeBeepSpacing.sm))
            RowLabels(
                title = deadline.name.ifBlank { stringResource(activityNameRes(deadline.modName)) },
                lead = timeLeft ?: date,
                meta = listOfNotNull(date.takeIf { timeLeft != null }, deadline.courseTitle.ifBlank { null }).joinToString(" · "),
                modifier = Modifier.weight(1f)
            )
        }
    }
}
