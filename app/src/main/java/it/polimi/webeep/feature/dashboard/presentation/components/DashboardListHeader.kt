package it.polimi.webeep.feature.dashboard.presentation.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ManageSearch
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import it.polimi.webeep.R
import it.polimi.webeep.core.ui.components.RefreshStatus
import it.polimi.webeep.core.ui.components.WeBeepSearchField
import it.polimi.webeep.core.ui.theme.WeBeepSpacing
import it.polimi.webeep.core.ui.util.RefreshProblem
import it.polimi.webeep.feature.dashboard.presentation.CourseFilter
import it.polimi.webeep.feature.dashboard.presentation.NextDeadline

/** Search, filters and the highlight card never stretch wider than this. */
private val DashboardHeaderMaxWidth = 600.dp

/**
 * The header spans a whole grid row, whose width it gets as a minimum: that minimum has to be
 * released for the limit to apply on large screens, where the header sits in the middle.
 */
internal fun Modifier.dashboardHeaderWidth(): Modifier = fillMaxWidth()
    .wrapContentWidth()
    .widthIn(max = DashboardHeaderMaxWidth)
    .fillMaxWidth()

@Composable
fun DashboardListHeader(
    refreshProblem: RefreshProblem?,
    lastUpdatedAt: Long?,
    hasCourses: Boolean,
    onRetry: () -> Unit,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    courseFilter: CourseFilter,
    onFilterChange: (CourseFilter) -> Unit,
    showNotificationPrompt: Boolean,
    onEnableNotifications: () -> Unit,
    onDismissNotificationPrompt: () -> Unit,
    nextDeadline: NextDeadline?,
    onDeadlinesClick: () -> Unit,
    unseenNews: Map<Int, Int>,
    onNewsClick: () -> Unit,
    onSearchClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.dashboardHeaderWidth()) {
        RefreshStatus(problem = refreshProblem, lastUpdatedAt = lastUpdatedAt, hasContent = hasCourses, onRetry = onRetry)

        // One card at a time, or the courses would start below the fold: first what cannot wait, then the news, which go away
        // once they are read and are counted in the bar all the same.
        if (nextDeadline != null) {
            DeadlineCard(deadline = nextDeadline, onClick = onDeadlinesClick, modifier = Modifier.padding(vertical = WeBeepSpacing.xxs))
        } else if (unseenNews.isNotEmpty()) {
            NewsCard(
                fileCount = unseenNews.values.sum(),
                courseCount = unseenNews.size,
                onClick = onNewsClick,
                modifier = Modifier.padding(vertical = WeBeepSpacing.xxs)
            )
        } else if (showNotificationPrompt) {
            NotificationPromptCard(
                onEnable = onEnableNotifications,
                onDismiss = onDismissNotificationPrompt,
                modifier = Modifier.padding(vertical = WeBeepSpacing.xxs)
            )
        }

        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = WeBeepSpacing.xxs)) {
            WeBeepSearchField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = stringResource(R.string.search_courses_placeholder),
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onSearchClick, modifier = Modifier.padding(start = WeBeepSpacing.xxs)) {
                Icon(
                    imageVector = Icons.Rounded.ManageSearch,
                    contentDescription = stringResource(R.string.search_all_title),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }

        CourseFilterBar(selected = courseFilter, onSelect = onFilterChange)
    }
}
