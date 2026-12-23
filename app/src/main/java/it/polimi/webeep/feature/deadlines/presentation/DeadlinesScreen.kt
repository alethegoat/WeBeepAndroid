package it.polimi.webeep.feature.deadlines.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import it.polimi.webeep.R
import it.polimi.webeep.core.common.RefreshState
import it.polimi.webeep.core.ui.components.EmptyStateView
import it.polimi.webeep.core.ui.components.GroupedListGap
import it.polimi.webeep.core.ui.components.LargeBackTopBar
import it.polimi.webeep.core.ui.components.LoadingIndicator
import it.polimi.webeep.core.ui.components.RefreshStatus
import it.polimi.webeep.core.ui.components.SettingsSectionTitle
import it.polimi.webeep.core.ui.components.StateIllustration
import it.polimi.webeep.core.ui.components.groupPosition
import it.polimi.webeep.core.ui.theme.WeBeepSpacing
import it.polimi.webeep.core.ui.theme.WeBeepTheme
import it.polimi.webeep.core.ui.util.errorIllustrationFor
import it.polimi.webeep.feature.deadlines.presentation.components.DeadlineRow
import java.time.ZoneId
import java.util.concurrent.TimeUnit

private val DeadlinesMaxWidth = 640.dp

/** What the user has to do in every course, from the most urgent. [now], in epoch milliseconds, tells how far each one is. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeadlinesScreen(
    state: DeadlinesUiState,
    now: Long,
    onAction: (DeadlinesAction) -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())
    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            LargeBackTopBar(title = stringResource(R.string.deadlines_title), scrollBehavior = scrollBehavior, onBack = onBackClick)
        }
    ) { innerPadding ->
        when (val content = state.content) {
            DeadlinesContent.Loading -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) { LoadingIndicator(size = WeBeepSpacing.xl) }
            is DeadlinesContent.Items -> if (content.deadlines.isEmpty()) {
                EmptyStateView(
                    illustration = StateIllustration.EmptyFolder,
                    title = stringResource(R.string.deadlines_empty_title),
                    subtitle = stringResource(R.string.deadlines_empty_subtitle),
                    actionLabel = stringResource(R.string.refresh),
                    onAction = { onAction(DeadlinesAction.Refresh) },
                    modifier = Modifier.padding(innerPadding)
                )
            } else {
                DeadlineList(state = state, deadlines = content.deadlines, now = now, innerPadding = innerPadding, onAction = onAction)
            }
            is DeadlinesContent.Error -> EmptyStateView(
                illustration = errorIllustrationFor(content.messageRes),
                title = stringResource(R.string.deadlines_error_title),
                subtitle = stringResource(content.messageRes),
                actionLabel = stringResource(R.string.retry),
                onAction = { onAction(DeadlinesAction.Retry) },
                modifier = Modifier.padding(innerPadding)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DeadlineList(
    state: DeadlinesUiState,
    deadlines: List<DeadlineUiModel>,
    now: Long,
    innerPadding: PaddingValues,
    onAction: (DeadlinesAction) -> Unit
) {
    val zone = ZoneId.systemDefault()
    val groups = remember(deadlines, now, zone) { groupDeadlines(deadlines, now, zone) }
    PullToRefreshBox(
        isRefreshing = state.isRefreshing,
        onRefresh = { onAction(DeadlinesAction.Refresh) },
        modifier = Modifier
            .fillMaxSize()
            .padding(top = innerPadding.calculateTopPadding())
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxHeight()
                    .widthIn(max = DeadlinesMaxWidth),
                contentPadding = PaddingValues(
                    start = WeBeepSpacing.md,
                    end = WeBeepSpacing.md,
                    bottom = innerPadding.calculateBottomPadding() + WeBeepSpacing.xl
                ),
                verticalArrangement = Arrangement.spacedBy(GroupedListGap)
            ) {
                item(key = "status", contentType = "status") {
                    RefreshStatus(
                        problem = state.refreshProblem,
                        lastUpdatedAt = state.lastUpdatedAt,
                        hasContent = true,
                        onRetry = { onAction(DeadlinesAction.Refresh) }
                    )
                }
                groups.forEach { group -> deadlineGroup(group, now, zone, onAction) }
            }
        }
    }
}

private fun LazyListScope.deadlineGroup(group: DeadlineGroup, now: Long, zone: ZoneId, onAction: (DeadlinesAction) -> Unit) {
    item(key = group.period, contentType = "title") {
        SettingsSectionTitle(title = stringResource(group.period.titleRes), modifier = Modifier.semantics { heading() })
    }
    itemsIndexed(group.deadlines, key = { _, deadline -> deadline.id }, contentType = { _, _ -> "deadline" }) { index, deadline ->
        DeadlineRow(
            deadline = deadline,
            period = group.period,
            now = now,
            zone = zone,
            position = groupPosition(index, group.deadlines.size),
            onClick = { onAction(DeadlinesAction.OpenDeadline(deadline)) }
        )
    }
}

private const val PREVIEW_NOW = 1_800_000_000_000L

private fun previewDeadline(id: Long, name: String, modName: String, hours: Long) = DeadlineUiModel(
    id = id,
    name = name,
    courseTitle = "Software Engineering 2",
    modName = modName,
    dueAt = PREVIEW_NOW + TimeUnit.HOURS.toMillis(hours),
    url = "https://webeep.polimi.it/mod/$modName/view.php?id=$id"
)

@Composable
private fun PreviewScreen(state: DeadlinesUiState) {
    WeBeepTheme { DeadlinesScreen(state = state, now = PREVIEW_NOW, onAction = {}, onBackClick = {}) }
}

@Preview(name = "Deadlines")
@Composable
private fun DeadlinesScreenPreviewItems() {
    val deadlines = listOf(
        previewDeadline(1, "Homework 1", "assign", hours = -20),
        previewDeadline(2, "Self-assessment", "quiz", hours = 3),
        previewDeadline(3, "Project proposal", "assign", hours = 30),
        previewDeadline(4, "Peer review", "workshop", hours = 400)
    )
    PreviewScreen(DeadlinesUiState(content = DeadlinesContent.Items(deadlines), refresh = RefreshState.Done))
}

@Preview(name = "Nothing to do")
@Composable
private fun DeadlinesScreenPreviewEmpty() {
    PreviewScreen(DeadlinesUiState(content = DeadlinesContent.Items(emptyList()), refresh = RefreshState.Done))
}

@Preview(name = "Error")
@Composable
private fun DeadlinesScreenPreviewError() {
    PreviewScreen(DeadlinesUiState(content = DeadlinesContent.Error(R.string.error_data_network), refresh = RefreshState.Offline))
}
