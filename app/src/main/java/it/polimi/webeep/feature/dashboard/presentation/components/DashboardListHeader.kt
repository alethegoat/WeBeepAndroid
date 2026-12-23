package it.polimi.webeep.feature.dashboard.presentation.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.unit.dp
import it.polimi.webeep.R
import it.polimi.webeep.core.ui.components.RefreshStatus
import it.polimi.webeep.core.ui.components.WeBeepSearchField
import it.polimi.webeep.core.ui.theme.WeBeepSpacing
import it.polimi.webeep.core.ui.util.RefreshProblem
import it.polimi.webeep.feature.dashboard.presentation.CourseFilter
import it.polimi.webeep.feature.dashboard.presentation.components.CourseCard

/** Search and filters never stretch wider than this. */
private val DashboardHeaderMaxWidth = 600.dp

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
    modifier: Modifier = Modifier
) {
    // Spans the whole grid row, but search and filters stay compact on tablets.
    Column(modifier = modifier.widthIn(max = DashboardHeaderMaxWidth)) {
        RefreshStatus(problem = refreshProblem, lastUpdatedAt = lastUpdatedAt, hasContent = hasCourses, onRetry = onRetry)

        WeBeepSearchField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            placeholder = stringResource(R.string.search_courses_placeholder),
            modifier = Modifier.padding(vertical = WeBeepSpacing.xxs)
        )

        CourseFilterBar(
            selected = courseFilter,
            onSelect = onFilterChange,
            modifier = Modifier.padding(vertical = WeBeepSpacing.xs)
        )

        if (showNotificationPrompt) {
            NotificationPromptCard(onEnable = onEnableNotifications, onDismiss = onDismissNotificationPrompt)
        }
    }
}
