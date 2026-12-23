package it.polimi.webeep.feature.search.presentation

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import it.polimi.webeep.R
import it.polimi.webeep.core.ui.components.EmptyStateView
import it.polimi.webeep.core.ui.components.GroupPosition
import it.polimi.webeep.core.ui.components.GroupedListGap
import it.polimi.webeep.core.ui.components.LoadingIndicator
import it.polimi.webeep.core.ui.components.SettingsSectionTitle
import it.polimi.webeep.core.ui.components.StateIllustration
import it.polimi.webeep.core.ui.components.groupPosition
import it.polimi.webeep.core.ui.theme.WeBeepSpacing
import it.polimi.webeep.core.ui.theme.WeBeepTheme
import it.polimi.webeep.core.ui.util.HideKeyboardOnScroll
import it.polimi.webeep.feature.search.domain.model.SearchTarget
import it.polimi.webeep.feature.search.presentation.components.CourseResultRow
import it.polimi.webeep.feature.search.presentation.components.EntryResultRow
import it.polimi.webeep.feature.search.presentation.components.SearchTopBar

private val SearchMaxWidth = 640.dp

/** Search over the names of everything the courses hold, answered from the device. */
@Composable
fun SearchScreen(state: SearchUiState, onAction: (SearchAction) -> Unit, onBackClick: () -> Unit, modifier: Modifier = Modifier) {
    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            SearchTopBar(query = state.query, onQueryChange = { onAction(SearchAction.QueryChange(it)) }, onBack = onBackClick)
        }
    ) { innerPadding ->
        // Below the list too: what the keyboard covers can be scrolled into view.
        Box(modifier = Modifier.fillMaxSize().imePadding(), contentAlignment = Alignment.TopCenter) {
            when (val content = state.content) {
                SearchContent.Idle -> SearchMessage(
                    illustration = StateIllustration.EmptyFolder,
                    title = stringResource(R.string.search_all_title),
                    subtitle = stringResource(R.string.search_idle_subtitle),
                    missingCourses = state.missingCourses,
                    innerPadding = innerPadding
                )
                SearchContent.Loading -> Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) { LoadingIndicator(size = WeBeepSpacing.xl) }
                SearchContent.NoMatches -> SearchMessage(
                    illustration = StateIllustration.NoResults,
                    title = stringResource(R.string.search_none_title),
                    subtitle = stringResource(R.string.search_none_subtitle),
                    missingCourses = state.missingCourses,
                    innerPadding = innerPadding
                )
                is SearchContent.Found -> SearchResultList(content, state.missingCourses, innerPadding, onAction)
            }
        }
    }
}

@Composable
private fun SearchMessage(
    illustration: StateIllustration,
    title: String,
    subtitle: String,
    missingCourses: Int,
    innerPadding: PaddingValues
) {
    val missing = if (missingCourses > 0) missingCoursesText(missingCourses) else null
    EmptyStateView(
        illustration = illustration,
        title = title,
        subtitle = listOfNotNull(subtitle, missing).joinToString("\n\n"),
        modifier = Modifier.padding(innerPadding)
    )
}

@Composable
private fun missingCoursesText(count: Int) = pluralStringResource(R.plurals.search_missing_courses, count, count)

@Composable
private fun SearchResultList(
    content: SearchContent.Found,
    missingCourses: Int,
    innerPadding: PaddingValues,
    onAction: (SearchAction) -> Unit
) {
    val listState = rememberLazyListState()
    HideKeyboardOnScroll(listState)
    // The best matches of a new query are at the top; coming back to the same one keeps the place.
    var shownQuery by rememberSaveable { mutableStateOf(content.query) }
    LaunchedEffect(content.query) {
        if (shownQuery != content.query) listState.scrollToItem(0)
        shownQuery = content.query
    }
    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxHeight()
            .padding(top = innerPadding.calculateTopPadding())
            .widthIn(max = SearchMaxWidth),
        contentPadding = PaddingValues(
            start = WeBeepSpacing.md,
            end = WeBeepSpacing.md,
            bottom = innerPadding.calculateBottomPadding() + WeBeepSpacing.xl
        ),
        verticalArrangement = Arrangement.spacedBy(GroupedListGap)
    ) {
        resultGroup(R.string.search_group_courses, content.courses, key = { "course:${it.courseId}" }) { row, position ->
            CourseResultRow(row, position, onClick = { onAction(SearchAction.OpenCourse(row)) })
        }
        resultGroup(R.string.search_group_materials, content.materials, key = { it.id }) { row, position ->
            EntryResultRow(row, position, onClick = { onAction(SearchAction.OpenEntry(row)) })
        }
        resultGroup(R.string.search_group_activities, content.activities, key = { it.id }) { row, position ->
            EntryResultRow(row, position, onClick = { onAction(SearchAction.OpenEntry(row)) })
        }
        if (missingCourses > 0) {
            item(key = "missing", contentType = "note") { SearchNote(missingCoursesText(missingCourses)) }
        }
    }
}

private fun <T> LazyListScope.resultGroup(
    @StringRes titleRes: Int,
    group: SearchGroup<T>,
    key: (T) -> Any,
    row: @Composable (T, GroupPosition) -> Unit
) {
    if (group.rows.isEmpty()) return
    item(key = titleRes, contentType = "title") {
        SettingsSectionTitle(title = stringResource(titleRes), modifier = Modifier.semantics { heading() })
    }
    itemsIndexed(group.rows, key = { _, item -> key(item) }, contentType = { _, _ -> "result" }) { index, item ->
        row(item, groupPosition(index, group.rows.size))
    }
    if (group.moreCount > 0) {
        item(key = "more:$titleRes", contentType = "note") {
            SearchNote(pluralStringResource(R.plurals.search_more, group.moreCount, group.moreCount))
        }
    }
}

@Composable
private fun SearchNote(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = WeBeepSpacing.md, vertical = WeBeepSpacing.sm)
    )
}

@Composable
private fun PreviewScreen(state: SearchUiState) {
    WeBeepTheme { SearchScreen(state = state, onAction = {}, onBackClick = {}) }
}

@Preview(name = "Results")
@Composable
private fun SearchScreenPreviewResults() {
    val url = "https://webeep.polimi.it/mod/quiz/view.php?id=1"
    val content = SearchContent.Found(
        query = "ana",
        courses = SearchGroup(
            listOf(CourseRow(1, MarkedText("Mathematical Analysis 1", listOf(13..15)), MarkedText("097683 · Rossi Mario")))
        ),
        materials = SearchGroup(
            listOf(
                EntryRow("folder", 1, MarkedText("Analisi", listOf(0..2)), MarkedText("Mathematical Analysis 1"), SearchTarget.Folder)
            ),
            moreCount = 12
        ),
        activities = SearchGroup(
            listOf(
                EntryRow("quiz", 1, MarkedText("Quiz analisi", listOf(5..7)), MarkedText("Analysis 1"), SearchTarget.Activity("quiz", url))
            )
        )
    )
    PreviewScreen(SearchUiState(query = "ana", content = content, missingCourses = 2))
}

@Preview(name = "Nothing typed")
@Composable
private fun SearchScreenPreviewIdle() {
    PreviewScreen(SearchUiState())
}

@Preview(name = "No results")
@Composable
private fun SearchScreenPreviewNothing() {
    PreviewScreen(SearchUiState(query = "xyz", content = SearchContent.NoMatches))
}
