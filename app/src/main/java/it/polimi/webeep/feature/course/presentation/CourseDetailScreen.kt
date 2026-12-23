package it.polimi.webeep.feature.course.presentation

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import it.polimi.webeep.R
import it.polimi.webeep.core.common.DataError
import it.polimi.webeep.core.common.RefreshState
import it.polimi.webeep.core.ui.components.EmptyStateView
import it.polimi.webeep.core.ui.components.StateIllustration
import it.polimi.webeep.core.ui.components.WeBeepSnackbarHost
import it.polimi.webeep.core.ui.theme.WeBeepMotion
import it.polimi.webeep.core.ui.theme.WeBeepSpacing
import it.polimi.webeep.core.ui.theme.WeBeepTheme
import it.polimi.webeep.core.ui.util.HideKeyboardOnScroll
import it.polimi.webeep.core.ui.util.LocalReduceMotion
import it.polimi.webeep.core.ui.util.courseSharedBounds
import it.polimi.webeep.core.ui.util.errorIllustrationFor
import it.polimi.webeep.core.ui.util.hasScreenArrived
import it.polimi.webeep.core.ui.util.rasterizedInTransition
import it.polimi.webeep.core.ui.util.rememberNavTransitionRunning
import it.polimi.webeep.feature.course.presentation.components.BulkDownloadDialog
import it.polimi.webeep.feature.course.presentation.components.CourseContentList
import it.polimi.webeep.feature.course.presentation.components.CourseHeader
import it.polimi.webeep.feature.course.presentation.components.CourseSectionsSkeleton
import it.polimi.webeep.feature.course.presentation.components.CourseTopBar
import it.polimi.webeep.feature.course.presentation.components.MaxContentWidth
import it.polimi.webeep.feature.course.presentation.components.fallbackCourseTitle

/** Searchable list of the course's sections, folders and files, driven entirely by [state]. */
@Composable
fun CourseDetailScreen(
    state: CourseDetailUiState,
    onAction: (CourseDetailAction) -> Unit,
    onBackClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() }
) {
    val lazyListState = rememberLazyListState()
    HideKeyboardOnScroll(lazyListState)

    // Driven by the list itself (not nested-scroll offsets) so the bar is also
    // opaque when the list is restored already scrolled.
    val isContentScrolled by remember(lazyListState) {
        derivedStateOf {
            lazyListState.firstVisibleItemIndex > 0 || lazyListState.firstVisibleItemScrollOffset > 0
        }
    }
    // The bar takes the name over as soon as the title has gone behind it, while the labels may still show.
    var titleBottom by remember { mutableIntStateOf(Int.MAX_VALUE) }
    val isTitleHidden by remember(lazyListState) {
        derivedStateOf { lazyListState.firstVisibleItemIndex > 0 || lazyListState.firstVisibleItemScrollOffset >= titleBottom }
    }
    // The empty and error states scroll too, when large text does not let them fit.
    val stateScrollState = rememberScrollState()
    val isStateScrolled by remember(stateScrollState) { derivedStateOf { stateScrollState.value > 0 } }
    val showsList = state.content is CourseDetailContent.Content
    val showsScrollingState = state.content is CourseDetailContent.Empty || state.content is CourseDetailContent.Error

    state.bulkDownload?.let { prompt ->
        BulkDownloadDialog(
            prompt = prompt,
            onConfirm = { onAction(CourseDetailAction.ConfirmBulkDownload) },
            onDismiss = { onAction(CourseDetailAction.DismissBulkDownload) }
        )
    }

    Scaffold(
        // One stable, opaque container for the card -> screen transform, whatever the state.
        modifier = modifier
            .courseSharedBounds(state.courseId, isScreen = true)
            .rasterizedInTransition(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            CourseTopBar(
                title = (state.header?.title ?: fallbackCourseTitle()).name,
                showTitle = showsList && isTitleHidden,
                isScrolled = (showsList && isContentScrolled) || (showsScrollingState && isStateScrolled),
                onBackClick = onBackClick
            )
        },
        snackbarHost = { WeBeepSnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        CourseDetailContent(
            state = state,
            lazyListState = lazyListState,
            stateScrollState = stateScrollState,
            innerPadding = innerPadding,
            onAction = onAction,
            onTitleBottom = { titleBottom = it }
        )
    }
}

/** Empty and Content share a key: going from one to the other is a data change, not a stage change. */
private fun CourseDetailContent.stageKey(): Any = when (this) {
    CourseDetailContent.Empty, is CourseDetailContent.Content -> CourseDetailContent.Content::class
    else -> this::class
}

/**
 * [content], but what lands while the screen is still moving in waits for it to stop. A whole course takes several frames to
 * compose, and they would be missing from the middle of the movement.
 */
@Composable
private fun onceArrived(content: CourseDetailContent): CourseDetailContent {
    val startedLoading = remember { content == CourseDetailContent.Loading }
    return if (startedLoading && !hasScreenArrived()) CourseDetailContent.Loading else content
}

@Composable
private fun CourseDetailContent(
    state: CourseDetailUiState,
    lazyListState: LazyListState,
    stateScrollState: ScrollState,
    innerPadding: PaddingValues,
    onAction: (CourseDetailAction) -> Unit,
    onTitleBottom: (Int) -> Unit
) {
    val reduceMotion = LocalReduceMotion.current
    val isNavTransitionRunning = rememberNavTransitionRunning()
    val topPadding = innerPadding.calculateTopPadding()
    val background = MaterialTheme.colorScheme.background
    AnimatedContent(
        targetState = onceArrived(state.content),
        contentKey = { it.stageKey() },
        transitionSpec = {
            if (isNavTransitionRunning()) {
                // Contents landing mid navigation swap in at once: one animation at a time.
                EnterTransition.None togetherWith ExitTransition.None
            } else {
                // Every stage is opaque and has the same header: the old one stays under the new one as it fades in,
                // so the header does not dim on the way.
                fadeIn(WeBeepMotion.enter(reduceMotion = reduceMotion)) togetherWith ExitTransition.KeepUntilTransitionsFinished
            }
        },
        label = "course_state",
        modifier = Modifier.fillMaxSize()
    ) { content ->
        when (content) {
            CourseDetailContent.Loading -> Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxSize()
                    .background(background)
            ) {
                CourseHeader(header = state.header, topPadding = topPadding)
                CourseSectionsSkeleton(modifier = Modifier.widthIn(max = MaxContentWidth))
            }
            CourseDetailContent.Empty, is CourseDetailContent.Content -> RefreshableContents(
                isRefreshing = state.isRefreshing,
                topPadding = topPadding,
                onRefresh = { onAction(CourseDetailAction.Refresh) },
                modifier = Modifier.background(background)
            ) {
                if (content is CourseDetailContent.Content) {
                    CourseContentList(
                        content = content.list,
                        header = state.header,
                        searchQuery = state.searchQuery,
                        downloads = state.downloads,
                        refreshProblem = state.refreshProblem,
                        lastUpdatedAt = state.lastUpdatedAt,
                        lazyListState = lazyListState,
                        contentPadding = PaddingValues(
                            top = topPadding,
                            bottom = innerPadding.calculateBottomPadding() + WeBeepSpacing.lg
                        ),
                        onAction = onAction,
                        onTitleBottom = onTitleBottom
                    )
                } else {
                    HeaderedState(header = state.header, innerPadding = innerPadding, scrollState = stateScrollState) {
                        EmptyStateView(
                            illustration = StateIllustration.EmptyFolder,
                            title = stringResource(R.string.course_empty_title),
                            subtitle = stringResource(R.string.course_empty_subtitle),
                            actionLabel = stringResource(R.string.refresh),
                            onAction = { onAction(CourseDetailAction.Refresh) }
                        )
                    }
                }
            }
            is CourseDetailContent.Error -> HeaderedState(
                header = state.header,
                innerPadding = innerPadding,
                scrollState = stateScrollState,
                modifier = Modifier.background(background)
            ) {
                EmptyStateView(
                    illustration = errorIllustrationFor(content.messageRes),
                    title = stringResource(R.string.sync_error_title),
                    subtitle = stringResource(content.messageRes),
                    actionLabel = stringResource(R.string.retry),
                    onAction = { onAction(CourseDetailAction.Retry) }
                )
            }
        }
    }
}

/**
 * The header with [content] centred in the room left under it. It all scrolls when it does not fit, which is also what
 * lets the empty course be pulled.
 */
@Composable
private fun HeaderedState(
    header: CourseHeaderUiModel?,
    innerPadding: PaddingValues,
    scrollState: ScrollState,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(scrollState)
                .heightIn(min = maxHeight)
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            CourseHeader(header = header, topPadding = innerPadding.calculateTopPadding())
            Spacer(modifier = Modifier.weight(1f))
            content()
            Spacer(modifier = Modifier.weight(1f))
        }
    }
}

/** Pull-to-refresh with the indicator coming out from under the top bar, which the list scrolls behind. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RefreshableContents(
    isRefreshing: Boolean,
    topPadding: Dp,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val pullState = rememberPullToRefreshState()
    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        state = pullState,
        modifier = modifier.fillMaxSize(),
        indicator = {
            PullToRefreshDefaults.Indicator(
                state = pullState,
                isRefreshing = isRefreshing,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = topPadding)
            )
        },
        content = content
    )
}

@Composable
private fun PreviewScreen(state: CourseDetailUiState) {
    WeBeepTheme {
        CourseDetailScreen(state = state, onAction = {}, onBackClick = {})
    }
}

@Preview(name = "Loading")
@Composable
private fun CourseDetailScreenPreviewLoading() {
    PreviewScreen(previewCourseState(CourseDetailContent.Loading))
}

@Preview(name = "Content with expanded folders")
@Composable
private fun CourseDetailScreenPreviewContent() {
    val folders = previewExpandedFolders
    PreviewScreen(previewCourseState(CourseDetailContent.Content(previewList(folders = folders)), folders = folders))
}

@Preview(name = "Search without results")
@Composable
private fun CourseDetailScreenPreviewNoResults() {
    val query = "thermodynamics"
    PreviewScreen(previewCourseState(CourseDetailContent.Content(previewList(query = query)), query = query))
}

@Preview(name = "Empty course")
@Composable
private fun CourseDetailScreenPreviewEmpty() {
    PreviewScreen(previewCourseState(CourseDetailContent.Empty))
}

@Preview(name = "Error")
@Composable
private fun CourseDetailScreenPreviewError() {
    PreviewScreen(previewCourseState(CourseDetailContent.Error(R.string.error_data_unknown)))
}

@Preview(name = "Refresh failed with cache")
@Composable
private fun CourseDetailScreenPreviewRefreshFailed() {
    PreviewScreen(
        previewCourseState(CourseDetailContent.Content(previewList()))
            .copy(refresh = RefreshState.Failed(DataError.Network), lastUpdatedAt = 0L)
    )
}

@Preview(name = "Offline")
@Composable
private fun CourseDetailScreenPreviewOffline() {
    // Offline with nothing cached: the network error is the only thing to show.
    PreviewScreen(previewCourseState(CourseDetailContent.Error(R.string.error_data_network)))
}
