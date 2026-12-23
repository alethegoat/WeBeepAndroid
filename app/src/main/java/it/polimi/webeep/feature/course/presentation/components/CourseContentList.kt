package it.polimi.webeep.feature.course.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import it.polimi.webeep.R
import it.polimi.webeep.core.ui.components.EmptyStateView
import it.polimi.webeep.core.ui.components.GroupPosition
import it.polimi.webeep.core.ui.components.GroupedListGap
import it.polimi.webeep.core.ui.components.GroupedListSectionGap
import it.polimi.webeep.core.ui.components.RefreshStatus
import it.polimi.webeep.core.ui.components.StateIllustration
import it.polimi.webeep.core.ui.theme.WeBeepMotion
import it.polimi.webeep.core.ui.theme.WeBeepSpacing
import it.polimi.webeep.core.ui.util.LocalReduceMotion
import it.polimi.webeep.core.ui.util.RefreshProblem
import it.polimi.webeep.feature.course.presentation.BulkAction
import it.polimi.webeep.feature.course.presentation.CourseDetailAction
import it.polimi.webeep.feature.course.presentation.CourseHeaderUiModel
import it.polimi.webeep.feature.course.presentation.CourseListContent
import it.polimi.webeep.feature.course.presentation.CourseListItem
import it.polimi.webeep.feature.course.presentation.FileUiModel
import it.polimi.webeep.feature.course.presentation.ModuleKind
import it.polimi.webeep.feature.course.presentation.bulkActionFor
import it.polimi.webeep.feature.download.domain.model.DownloadSnapshot
import it.polimi.webeep.feature.download.domain.model.DownloadState
import it.polimi.webeep.feature.download.domain.model.DownloadableFile

internal val MaxContentWidth = 840.dp
private val EmptySearchHeight = 320.dp

/**
 * Header, search field and the flattened rows of the course, in one lazy column. The column is as wide as the window,
 * for the cover; what follows it is no wider than [MaxContentWidth].
 */
@Composable
internal fun CourseContentList(
    content: CourseListContent,
    header: CourseHeaderUiModel?,
    searchQuery: String,
    downloads: DownloadSnapshot,
    refreshProblem: RefreshProblem?,
    lastUpdatedAt: Long?,
    lazyListState: LazyListState,
    contentPadding: PaddingValues,
    onAction: (CourseDetailAction) -> Unit,
    modifier: Modifier = Modifier,
    onTitleBottom: (Int) -> Unit = {}
) {
    val onSearchQueryChange = { query: String -> onAction(CourseDetailAction.SearchQueryChange(query)) }
    val topPadding = contentPadding.calculateTopPadding()
    LazyColumn(
        state = lazyListState,
        modifier = modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(GroupedListGap),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item(key = "course_header", contentType = "course_header") {
            // One item, so that there is no extra gap when there is nothing to say about the refresh.
            CourseHeader(
                header = header,
                topPadding = topPadding,
                modifier = Modifier.startAtScreenTop(topPadding),
                onTitleBottom = onTitleBottom
            ) {
                RefreshStatus(
                    problem = refreshProblem,
                    lastUpdatedAt = lastUpdatedAt,
                    hasContent = true,
                    onRetry = { onAction(CourseDetailAction.Refresh) },
                    modifier = Modifier.padding(top = WeBeepSpacing.xxs)
                )
            }
        }
        item(key = "course_search", contentType = "course_search") {
            CourseSearchBar(query = searchQuery, onQueryChange = onSearchQueryChange, modifier = contentWidth)
        }
        if (content.noMatches) {
            noMatchesItem(onReset = { onSearchQueryChange("") })
        } else {
            courseRows(content.items, downloads, onAction)
        }
    }
}

private val contentWidth = Modifier
    .widthIn(max = MaxContentWidth)
    .fillMaxWidth()

/** Draws the item up into the list's top padding, so that the cover starts at the top of the screen, behind the app bar. */
private fun Modifier.startAtScreenTop(topPadding: Dp) = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val up = topPadding.roundToPx()
    layout(placeable.width, (placeable.height - up).coerceAtLeast(0)) { placeable.place(0, -up) }
}

private fun LazyListScope.noMatchesItem(onReset: () -> Unit) {
    item(key = "course_no_results", contentType = "course_no_results") {
        EmptyStateView(
            illustration = StateIllustration.NoResults,
            title = stringResource(R.string.no_materials_found),
            subtitle = stringResource(R.string.try_changing_filters),
            actionLabel = stringResource(R.string.reset_filters),
            onAction = onReset,
            modifier = contentWidth.heightIn(min = EmptySearchHeight)
        )
    }
}

private fun LazyListScope.courseRows(rows: List<CourseListItem>, downloads: DownloadSnapshot, onAction: (CourseDetailAction) -> Unit) {
    items(
        items = rows,
        key = { it.key },
        contentType = { it.contentType }
    ) { item ->
        val reduceMotion = LocalReduceMotion.current
        val startsGroup = item.position == GroupPosition.TOP || item.position == GroupPosition.SINGLE
        val rowModifier = Modifier
            .then(
                if (reduceMotion) {
                    Modifier
                } else {
                    // Expanding/collapsing inserts or removes rows: they fade, the rest glide.
                    Modifier.animateItem(
                        fadeInSpec = WeBeepMotion.enter(),
                        fadeOutSpec = WeBeepMotion.exit(),
                        placementSpec = WeBeepMotion.spatialSpring()
                    )
                }
            )
            .then(contentWidth)
            .padding(horizontal = WeBeepSpacing.md)
            .padding(top = if (startsGroup) GroupedListSectionGap else 0.dp)
        CourseListRow(
            item = item,
            downloadState = item.downloadableFile()?.let { downloads.stateOf(it.download) } ?: DownloadState.NotStarted,
            bulkAction = bulkActionFor(item.bulkFiles(), downloads),
            onAction = onAction,
            modifier = rowModifier
        )
    }
}

/** The file a row can download, if it shows one. */
private fun CourseListItem.downloadableFile(): FileUiModel? = when (this) {
    is CourseListItem.File -> file
    is CourseListItem.Module -> module.files.firstOrNull().takeIf { kind == ModuleKind.SINGLE_FILE }
    else -> null
}

/** The files a row can act on together: those of a folder, or of an open section. */
private fun CourseListItem.bulkFiles(): List<DownloadableFile> = when (this) {
    is CourseListItem.SectionHeader -> downloads.takeIf { isExpanded }.orEmpty()
    is CourseListItem.Module -> downloads
    else -> emptyList()
}

@Composable
private fun CourseListRow(
    item: CourseListItem,
    downloadState: DownloadState,
    bulkAction: BulkAction,
    onAction: (CourseDetailAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val onToggleFolder = { key: String -> onAction(CourseDetailAction.ToggleFolder(key)) }
    val onPreview = { file: FileUiModel -> onAction(CourseDetailAction.PreviewFile(file)) }
    val onDownload = { file: FileUiModel -> onAction(CourseDetailAction.DownloadFile(file)) }
    val onCancel = { file: FileUiModel -> onAction(CourseDetailAction.CancelDownload(file)) }
    val onOpen = { file: FileUiModel -> onAction(CourseDetailAction.OpenFile(file)) }
    when (item) {
        is CourseListItem.SectionHeader -> SectionHeaderRow(
            item = item,
            bulkAction = bulkAction,
            onAction = onAction,
            modifier = modifier
        )
        is CourseListItem.SectionEmpty -> SectionEmptyRow(item = item, modifier = modifier)
        is CourseListItem.Module -> ModuleItemRow(
            item = item,
            downloadState = downloadState,
            bulkAction = bulkAction,
            onAction = onAction,
            onToggleFolder = onToggleFolder,
            onPreviewClick = onPreview,
            onDownloadClick = onDownload,
            onCancelClick = onCancel,
            onOpenClick = onOpen,
            modifier = modifier
        )
        is CourseListItem.Subfolder -> SubfolderItemRow(item = item, onToggleFolder = onToggleFolder, modifier = modifier)
        is CourseListItem.File -> FileItemRow(
            item = item,
            downloadState = downloadState,
            onPreviewClick = onPreview,
            onDownloadClick = onDownload,
            onCancelClick = onCancel,
            onOpenClick = onOpen,
            modifier = modifier
        )
    }
}
