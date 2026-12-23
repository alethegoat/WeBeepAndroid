package it.polimi.webeep.feature.news.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import it.polimi.webeep.R
import it.polimi.webeep.core.ui.components.FileTypeIcon
import it.polimi.webeep.core.ui.components.GroupPosition
import it.polimi.webeep.core.ui.components.GroupedListItem
import it.polimi.webeep.core.ui.components.RowLabels
import it.polimi.webeep.core.ui.components.SettingsSectionTitle
import it.polimi.webeep.core.ui.components.fileIconAndColor
import it.polimi.webeep.core.ui.theme.WeBeepSpacing
import it.polimi.webeep.core.ui.theme.WeBeepTheme
import it.polimi.webeep.core.ui.util.dayText
import it.polimi.webeep.core.ui.util.timeText
import it.polimi.webeep.feature.news.presentation.NewsFile
import it.polimi.webeep.feature.news.presentation.changeLabel
import java.time.LocalDate
import java.time.ZoneId

private val UnseenDotSize = 10.dp

@Composable
internal fun NewsDayTitle(day: LocalDate, today: LocalDate, modifier: Modifier = Modifier) {
    SettingsSectionTitle(title = LocalContext.current.dayText(day, today), modifier = modifier.semantics { heading() })
}

@Composable
internal fun NewsCourseTitle(title: String, modifier: Modifier = Modifier) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = modifier
            .padding(start = WeBeepSpacing.md, end = WeBeepSpacing.md, top = WeBeepSpacing.sm, bottom = WeBeepSpacing.xs)
            .semantics { heading() }
    )
}

/** A file that changed; the dot at the end says that the user has not seen it before. */
@Composable
internal fun NewsFileRow(file: NewsFile, position: GroupPosition, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val (icon, color) = fileIconAndColor(file.filename, WeBeepTheme.colors)
    val time = LocalContext.current.timeText(file.detectedAt, ZoneId.systemDefault())
    val clickLabel = if (file.file == null) stringResource(R.string.news_open_course) else null
    GroupedListItem(position = position, modifier = modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClickLabel = clickLabel, onClick = onClick)
                .padding(horizontal = WeBeepSpacing.md, vertical = WeBeepSpacing.xs)
        ) {
            FileTypeIcon(icon = icon, tint = color)
            Spacer(modifier = Modifier.width(WeBeepSpacing.sm))
            RowLabels(
                title = file.filename,
                meta = if (file.file == null) "$time · ${stringResource(R.string.news_file_gone)}" else time,
                lead = changeLabel(file.change),
                modifier = Modifier.weight(1f)
            )
            if (file.isUnseen) UnseenDot(modifier = Modifier.padding(start = WeBeepSpacing.sm))
        }
    }
}

@Composable
private fun UnseenDot(modifier: Modifier = Modifier) {
    val description = stringResource(R.string.news_unseen)
    Box(
        modifier = modifier
            .size(UnseenDotSize)
            .background(MaterialTheme.colorScheme.primary, CircleShape)
            .semantics { contentDescription = description }
    )
}
