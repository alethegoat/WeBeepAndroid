package it.polimi.webeep.feature.course.presentation.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import it.polimi.webeep.R
import it.polimi.webeep.core.ui.components.FileTypeIcon
import it.polimi.webeep.core.ui.components.GroupedListItem
import it.polimi.webeep.core.ui.components.RowLabels
import it.polimi.webeep.core.ui.components.fileIconAndColor
import it.polimi.webeep.core.ui.icons.FileKind
import it.polimi.webeep.core.ui.theme.WeBeepSpacing
import it.polimi.webeep.core.ui.theme.WeBeepTheme
import it.polimi.webeep.feature.course.presentation.CourseListItem
import it.polimi.webeep.feature.course.presentation.FileUiModel
import it.polimi.webeep.feature.download.domain.model.DownloadState
import it.polimi.webeep.feature.news.presentation.changeLabel
import it.polimi.webeep.feature.news.presentation.newsCountLabel

/** A file inside a multi-file module or a folder, indented by its [CourseListItem.File.depth]. */
@Composable
internal fun FileItemRow(
    item: CourseListItem.File,
    downloadState: DownloadState,
    onPreviewClick: (FileUiModel) -> Unit,
    onDownloadClick: (FileUiModel) -> Unit,
    onCancelClick: (FileUiModel) -> Unit,
    onOpenClick: (FileUiModel) -> Unit,
    modifier: Modifier = Modifier
) {
    val file = item.file
    val (fileIcon, fileColor) = fileIconAndColor(file.filename, WeBeepTheme.colors)
    val clickLabel = if (file.opensBrowser) stringResource(R.string.click_open_in_browser) else null
    GroupedListItem(position = item.position, modifier = modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClickLabel = clickLabel) { onPreviewClick(file) }
                .padding(
                    start = WeBeepSpacing.md + indentFor(item.depth),
                    end = WeBeepSpacing.xxs,
                    top = WeBeepSpacing.xxs,
                    bottom = WeBeepSpacing.xxs
                )
        ) {
            FileTypeIcon(icon = fileIcon, tint = fileColor)
            Spacer(modifier = Modifier.width(WeBeepSpacing.sm))
            RowLabels(
                title = file.filename,
                meta = fileMeta(file.meta, downloadState),
                lead = file.change?.let { changeLabel(it) },
                tabularFigures = downloadState is DownloadState.Downloading,
                modifier = Modifier.weight(1f)
            )
            if (file.opensBrowser) {
                OpensBrowserIcon()
            } else {
                FileActionButton(
                    state = downloadState,
                    onDownloadClick = { onDownloadClick(file) },
                    onCancelClick = { onCancelClick(file) },
                    onOpenClick = { onOpenClick(file) }
                )
            }
        }
    }
}

/** A sub-folder of a folder module; its content rows follow it when expanded. */
@Composable
internal fun SubfolderItemRow(item: CourseListItem.Subfolder, onToggleFolder: (String) -> Unit, modifier: Modifier = Modifier) {
    GroupedListItem(position = item.position, modifier = modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .expandable(expandLabels(item.isExpanded)) { onToggleFolder(item.folderKey) }
                .padding(
                    start = WeBeepSpacing.md + indentFor(item.depth),
                    end = WeBeepSpacing.xxs,
                    top = WeBeepSpacing.xxs,
                    bottom = WeBeepSpacing.xxs
                )
        ) {
            val (folderIcon, folderColor) = fileIconAndColor(FileKind.Folder, WeBeepTheme.colors)
            FileTypeIcon(icon = folderIcon, tint = folderColor)
            Spacer(modifier = Modifier.width(WeBeepSpacing.sm))
            RowLabels(title = item.name, meta = null, lead = newsCountLabel(item.newsCount), modifier = Modifier.weight(1f))
            ExpandChevron(expanded = item.isExpanded)
        }
    }
}
