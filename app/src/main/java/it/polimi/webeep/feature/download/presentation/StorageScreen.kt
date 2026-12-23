package it.polimi.webeep.feature.download.presentation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import it.polimi.webeep.R
import it.polimi.webeep.core.common.FileUtils
import it.polimi.webeep.core.ui.components.EmptyStateView
import it.polimi.webeep.core.ui.components.GroupPosition
import it.polimi.webeep.core.ui.components.GroupedListGap
import it.polimi.webeep.core.ui.components.GroupedListItem
import it.polimi.webeep.core.ui.components.GroupedListSectionGap
import it.polimi.webeep.core.ui.components.LargeBackTopBar
import it.polimi.webeep.core.ui.components.SettingsRow
import it.polimi.webeep.core.ui.components.StateIllustration
import it.polimi.webeep.core.ui.components.groupPosition
import it.polimi.webeep.core.ui.theme.WeBeepSpacing
import it.polimi.webeep.core.ui.theme.WeBeepTheme
import it.polimi.webeep.core.ui.util.fileCountAndSize

private val StorageMaxWidth = 640.dp

/** The space the downloads take, course by course, and the ways to free it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StorageScreen(state: StorageUiState, onAction: (StorageAction) -> Unit, onBackClick: () -> Unit, modifier: Modifier = Modifier) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())
    val content = state.content

    if (content is StorageContent.Files && state.pendingDelete != null) {
        DeleteDownloadsDialog(
            target = state.pendingDelete,
            files = content,
            onConfirm = { onAction(StorageAction.ConfirmDelete) },
            onDismiss = { onAction(StorageAction.DismissDelete) }
        )
    }

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            LargeBackTopBar(title = stringResource(R.string.storage_title), scrollBehavior = scrollBehavior, onBack = onBackClick)
        }
    ) { innerPadding ->
        when (content) {
            // Nothing is claimed about the files until they have been counted.
            StorageContent.Loading -> Unit
            StorageContent.Empty -> EmptyStateView(
                illustration = StateIllustration.EmptyFolder,
                title = stringResource(R.string.storage_no_files),
                subtitle = stringResource(R.string.storage_empty_subtitle),
                modifier = Modifier.padding(innerPadding)
            )
            is StorageContent.Files -> StorageList(files = content, innerPadding = innerPadding, onAction = onAction)
        }
    }
}

@Composable
private fun StorageList(files: StorageContent.Files, innerPadding: PaddingValues, onAction: (StorageAction) -> Unit) {
    val parts = remember(files.courses) { storageBarParts(files.courses) }
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxHeight()
                .widthIn(max = StorageMaxWidth),
            contentPadding = PaddingValues(
                start = WeBeepSpacing.md,
                end = WeBeepSpacing.md,
                top = innerPadding.calculateTopPadding(),
                bottom = innerPadding.calculateBottomPadding() + WeBeepSpacing.xl
            ),
            verticalArrangement = Arrangement.spacedBy(GroupedListGap)
        ) {
            item(key = "total") {
                GroupedListItem(position = GroupPosition.SINGLE) {
                    Column {
                        SettingsRow(
                            icon = Icons.Rounded.Storage,
                            title = fileCountAndSize(files.fileCount, files.totalBytes),
                            subtitle = stringResource(R.string.storage_free_space, FileUtils.formatFileSize(files.freeBytes))
                        )
                        if (files.totalBytes > 0) {
                            StorageBar(
                                parts = parts,
                                totalBytes = files.totalBytes,
                                courseCount = files.courses.count { it.courseId != null },
                                modifier = Modifier.padding(start = WeBeepSpacing.md, end = WeBeepSpacing.md, bottom = WeBeepSpacing.md)
                            )
                        }
                    }
                }
            }
            itemsIndexed(files.courses, key = { _, course -> "course:${course.courseId}" }) { index, course ->
                CourseStorageRow(
                    course = course,
                    colorKey = course.artKey.takeIf { parts.any { part -> part.courseId == course.courseId } },
                    position = groupPosition(index, files.courses.size),
                    onDelete = { onAction(StorageAction.RequestDelete(DeleteTarget.Course(course.courseId))) },
                    modifier = Modifier.padding(top = if (index == 0) GroupedListSectionGap else 0.dp)
                )
            }
            item(key = "delete_all") {
                GroupedListItem(position = GroupPosition.SINGLE, modifier = Modifier.padding(top = GroupedListSectionGap)) {
                    SettingsRow(
                        icon = Icons.Rounded.Delete,
                        title = stringResource(R.string.storage_delete_all),
                        accent = MaterialTheme.colorScheme.error,
                        modifier = Modifier.clickable(role = Role.Button) { onAction(StorageAction.RequestDelete(DeleteTarget.All)) }
                    )
                }
            }
        }
    }
}

@Composable
private fun CourseStorageRow(
    course: CourseStorage,
    colorKey: String?,
    position: GroupPosition,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val title = course.title ?: stringResource(R.string.storage_other_files)
    val deleteDescription = course.title?.let { stringResource(R.string.cd_delete_course_files, it) }
        ?: stringResource(R.string.cd_delete_other_files)
    GroupedListItem(position = position, modifier = modifier) {
        SettingsRow(
            icon = Icons.Rounded.Book,
            title = title,
            subtitle = fileCountAndSize(course.fileCount, course.sizeBytes),
            subtitleMark = { StorageDot(colorKey) }
        ) {
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Rounded.Delete,
                    contentDescription = deleteDescription,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private val previewFiles = StorageContent.Files(
    fileCount = 3,
    totalBytes = 90_000_000L,
    freeBytes = 5_000_000_000L,
    courses = listOf(
        CourseStorage(
            courseId = 1,
            title = "Software Engineering 2",
            sizeBytes = 80_000_000L,
            localNames = listOf("a", "b"),
            artKey = "SE2"
        ),
        CourseStorage(courseId = null, title = null, sizeBytes = 10_000_000L, localNames = listOf("c"))
    )
)

@Composable
private fun PreviewScreen(state: StorageUiState) {
    WeBeepTheme {
        StorageScreen(state = state, onAction = {}, onBackClick = {})
    }
}

@Preview(name = "Files")
@Composable
private fun StorageScreenPreviewFiles() {
    PreviewScreen(StorageUiState(previewFiles))
}

@Preview(name = "Empty")
@Composable
private fun StorageScreenPreviewEmpty() {
    PreviewScreen(StorageUiState(StorageContent.Empty))
}

@Preview(name = "Delete a course")
@Composable
private fun StorageScreenPreviewDelete() {
    PreviewScreen(StorageUiState(previewFiles, DeleteTarget.Course(courseId = 1)))
}
