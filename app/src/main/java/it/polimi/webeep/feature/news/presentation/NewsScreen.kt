package it.polimi.webeep.feature.news.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import it.polimi.webeep.R
import it.polimi.webeep.core.ui.components.EmptyStateView
import it.polimi.webeep.core.ui.components.GroupedListGap
import it.polimi.webeep.core.ui.components.LargeBackTopBar
import it.polimi.webeep.core.ui.components.StateIllustration
import it.polimi.webeep.core.ui.components.groupPosition
import it.polimi.webeep.core.ui.theme.WeBeepSpacing
import it.polimi.webeep.core.ui.theme.WeBeepTheme
import it.polimi.webeep.feature.course.domain.model.FileResource
import it.polimi.webeep.feature.news.presentation.components.NewsCourseTitle
import it.polimi.webeep.feature.news.presentation.components.NewsDayTitle
import it.polimi.webeep.feature.news.presentation.components.NewsFileRow
import it.polimi.webeep.feature.sync.domain.model.ChangeType
import java.time.LocalDate
import kotlinx.coroutines.flow.filterNotNull

private val NewsMaxWidth = 640.dp

/** The files added or updated in every course, by day and course. [today] tells how a day is called. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewsScreen(
    state: NewsUiState,
    today: LocalDate,
    onAction: (NewsAction) -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())
    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            LargeBackTopBar(title = stringResource(R.string.news_title), scrollBehavior = scrollBehavior, onBack = onBackClick) {
                if (state.hasUnseen) {
                    IconButton(onClick = { onAction(NewsAction.MarkAllSeen) }) {
                        Icon(imageVector = Icons.Rounded.DoneAll, contentDescription = stringResource(R.string.news_mark_all_seen))
                    }
                }
            }
        }
    ) { innerPadding ->
        when (val content = state.content) {
            // Nothing is claimed about the news until they have been read.
            NewsContent.Loading -> Unit
            NewsContent.Empty -> EmptyStateView(
                illustration = StateIllustration.EmptyFolder,
                title = stringResource(R.string.news_empty_title),
                subtitle = stringResource(R.string.news_empty_subtitle),
                modifier = Modifier.padding(innerPadding)
            )
            is NewsContent.Days -> NewsList(days = content.days, today = today, innerPadding = innerPadding, onAction = onAction)
        }
    }
}

@Composable
private fun NewsList(days: List<NewsDay>, today: LocalDate, innerPadding: PaddingValues, onAction: (NewsAction) -> Unit) {
    val listState = rememberLazyListState()
    ReportShownFiles(listState, onAction)
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxHeight()
                .widthIn(max = NewsMaxWidth),
            contentPadding = PaddingValues(
                start = WeBeepSpacing.md,
                end = WeBeepSpacing.md,
                top = innerPadding.calculateTopPadding(),
                bottom = innerPadding.calculateBottomPadding() + WeBeepSpacing.xl
            ),
            verticalArrangement = Arrangement.spacedBy(GroupedListGap)
        ) {
            days.forEach { day -> newsDay(day, today, onAction) }
        }
    }
}

private fun LazyListScope.newsDay(day: NewsDay, today: LocalDate, onAction: (NewsAction) -> Unit) {
    item(key = "day:${day.date}", contentType = "day") { NewsDayTitle(day = day.date, today = today) }
    day.courses.forEach { course ->
        item(key = "course:${day.date}:${course.courseId}", contentType = "course") { NewsCourseTitle(course.title) }
        // The id alone, which is how ReportShownFiles tells the files from the titles.
        itemsIndexed(course.files, key = { _, file -> file.id }, contentType = { _, _ -> "file" }) { index, file ->
            NewsFileRow(
                file = file,
                position = groupPosition(index, course.files.size),
                onClick = { onAction(NewsAction.OpenFile(file)) }
            )
        }
    }
}

/** Files that fly by while scrolling have not been seen: only those the list stops at are reported. */
@Composable
private fun ReportShownFiles(listState: LazyListState, onAction: (NewsAction) -> Unit) {
    val currentOnAction by rememberUpdatedState(onAction)
    LaunchedEffect(listState) {
        snapshotFlow {
            if (listState.isScrollInProgress) {
                null
            } else {
                listState.layoutInfo.visibleItemsInfo.mapNotNull { it.key as? Long }.toSet()
            }
        }
            .filterNotNull()
            .collect { ids -> if (ids.isNotEmpty()) currentOnAction(NewsAction.FilesShown(ids)) }
    }
}

private val previewDay = LocalDate.of(2026, 12, 23)

private fun previewFile(id: Long, name: String, change: ChangeType, isUnseen: Boolean, isInCourse: Boolean = true) = NewsFile(
    id = id,
    courseId = 1,
    filename = name,
    change = change,
    detectedAt = 0L,
    isUnseen = isUnseen,
    file = FileResource(name, "/", "https://webeep.polimi.it/$name", 0L, null, null).takeIf { isInCourse }
)

@Composable
private fun PreviewScreen(content: NewsContent) {
    WeBeepTheme {
        NewsScreen(state = NewsUiState(content), today = previewDay, onAction = {}, onBackClick = {})
    }
}

@Preview(name = "News")
@Composable
private fun NewsScreenPreviewDays() {
    PreviewScreen(
        NewsContent.Days(
            listOf(
                NewsDay(
                    previewDay,
                    listOf(
                        NewsCourse(
                            courseId = 1,
                            title = "Software Engineering 2",
                            files = listOf(
                                previewFile(1, "Lecture 12.pdf", ChangeType.ADDED, isUnseen = true),
                                previewFile(2, "Project rules.pdf", ChangeType.UPDATED, isUnseen = true)
                            )
                        )
                    )
                ),
                NewsDay(
                    previewDay.minusDays(1),
                    listOf(
                        NewsCourse(
                            courseId = 2,
                            title = "Databases",
                            files = listOf(previewFile(3, "Old exam.zip", ChangeType.ADDED, isUnseen = false, isInCourse = false))
                        )
                    )
                )
            )
        )
    )
}

@Preview(name = "Empty")
@Composable
private fun NewsScreenPreviewEmpty() {
    PreviewScreen(NewsContent.Empty)
}
