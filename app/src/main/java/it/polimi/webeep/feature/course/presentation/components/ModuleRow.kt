package it.polimi.webeep.feature.course.presentation.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import it.polimi.webeep.R
import it.polimi.webeep.core.ui.components.FileIconContainerSize
import it.polimi.webeep.core.ui.components.FileTypeIcon
import it.polimi.webeep.core.ui.components.GroupedListItem
import it.polimi.webeep.core.ui.components.RowLabels
import it.polimi.webeep.core.ui.components.activityIconAndColor
import it.polimi.webeep.core.ui.components.activityNameRes
import it.polimi.webeep.core.ui.components.fileIconAndColor
import it.polimi.webeep.core.ui.icons.FileKind
import it.polimi.webeep.core.ui.theme.WeBeepColors
import it.polimi.webeep.core.ui.theme.WeBeepSpacing
import it.polimi.webeep.core.ui.theme.WeBeepTheme
import it.polimi.webeep.feature.course.presentation.BulkAction
import it.polimi.webeep.feature.course.presentation.CourseDetailAction
import it.polimi.webeep.feature.course.presentation.CourseListItem
import it.polimi.webeep.feature.course.presentation.FileUiModel
import it.polimi.webeep.feature.course.presentation.ModuleKind
import it.polimi.webeep.feature.course.presentation.ModuleUiModel
import it.polimi.webeep.feature.course.presentation.folderRootKey
import it.polimi.webeep.feature.download.domain.model.DownloadState
import it.polimi.webeep.feature.download.domain.model.DownloadableFile
import it.polimi.webeep.feature.news.presentation.changeLabel
import it.polimi.webeep.feature.news.presentation.newsCountLabel

/** Start inset that lines text up with row labels (after the file-type icon). */
private val RowTextInset = WeBeepSpacing.md + FileIconContainerSize + WeBeepSpacing.sm

/**
 * One module: a folder (tap toggles it), a single file (tap previews it), a link or an activity
 * (tap opens it) or a multi-file resource whose files follow as their own rows.
 */
@Composable
internal fun ModuleItemRow(
    item: CourseListItem.Module,
    downloadState: DownloadState,
    bulkAction: BulkAction,
    onAction: (CourseDetailAction) -> Unit,
    onToggleFolder: (String) -> Unit,
    onPreviewClick: (FileUiModel) -> Unit,
    onDownloadClick: (FileUiModel) -> Unit,
    onCancelClick: (FileUiModel) -> Unit,
    onOpenClick: (FileUiModel) -> Unit,
    modifier: Modifier = Modifier
) {
    val module = item.module
    val opensPage = (item.kind == ModuleKind.LINK || item.kind == ModuleKind.ACTIVITY) && !module.url.isNullOrBlank()
    val clickLabel = when {
        item.kind == ModuleKind.ACTIVITY -> stringResource(R.string.click_open_in_webeep)
        item.browserHost() != null -> stringResource(R.string.click_open_in_browser)
        else -> null
    }
    val (moduleIcon, moduleColor) = moduleIconAndColor(item.kind, module, WeBeepTheme.colors)
    val onClick: (() -> Unit)? = when {
        item.kind == ModuleKind.FOLDER -> {
            { onToggleFolder(folderRootKey(module.id)) }
        }
        item.kind == ModuleKind.SINGLE_FILE -> {
            { onPreviewClick(module.files.first()) }
        }
        opensPage -> {
            { onPreviewClick(module.toLinkPreview()) }
        }
        else -> null
    }

    val folderLabels = expandLabels(item.isFolderExpanded)
    val clickModifier = when {
        onClick == null -> Modifier
        item.kind == ModuleKind.FOLDER -> Modifier.expandable(folderLabels, onClick)
        else -> Modifier.clickable(role = Role.Button, onClickLabel = clickLabel, onClick = onClick)
    }
    GroupedListItem(position = item.position, modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(clickModifier)
        ) {
            ModuleMainRow(
                item = item,
                downloadState = downloadState,
                bulkAction = bulkAction,
                onAction = onAction,
                icon = moduleIcon,
                tint = moduleColor,
                onDownloadClick = onDownloadClick,
                onCancelClick = onCancelClick,
                onOpenClick = onOpenClick
            )
            if (module.description != null) {
                Text(
                    text = module.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = RowTextInset, end = WeBeepSpacing.md, bottom = WeBeepSpacing.sm)
                )
            }
        }
    }
}

/** The site a tap on the row opens in the browser, or null when it stays in the app. */
private fun CourseListItem.Module.browserHost(): String? = when (kind) {
    ModuleKind.LINK -> module.browserHost
    ModuleKind.SINGLE_FILE -> module.files.first().takeIf { it.opensBrowser }?.meta
    else -> null
}

private fun moduleIconAndColor(kind: ModuleKind, module: ModuleUiModel, colors: WeBeepColors): Pair<ImageVector, Color> = when (kind) {
    ModuleKind.FOLDER -> fileIconAndColor(FileKind.Folder, colors)
    ModuleKind.LINK -> fileIconAndColor(FileKind.Link, colors)
    ModuleKind.ACTIVITY -> activityIconAndColor(module.type, colors)
    ModuleKind.SINGLE_FILE -> fileIconAndColor(module.files.first().filename, colors)
    ModuleKind.MULTI_FILE, ModuleKind.OTHER -> fileIconAndColor(FileKind.Generic, colors)
}

@Composable
private fun ModuleMainRow(
    item: CourseListItem.Module,
    downloadState: DownloadState,
    bulkAction: BulkAction,
    onAction: (CourseDetailAction) -> Unit,
    icon: ImageVector,
    tint: Color,
    onDownloadClick: (FileUiModel) -> Unit,
    onCancelClick: (FileUiModel) -> Unit,
    onOpenClick: (FileUiModel) -> Unit
) {
    val module = item.module
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = WeBeepSpacing.md,
                end = WeBeepSpacing.xxs,
                top = WeBeepSpacing.xxs,
                bottom = WeBeepSpacing.xxs
            )
            // Rows without a button are as tall as the others.
            .heightIn(min = WeBeepSpacing.touchTarget)
    ) {
        FileTypeIcon(icon = icon, tint = tint)
        Spacer(modifier = Modifier.width(WeBeepSpacing.sm))
        RowLabels(
            title = module.name,
            meta = moduleMeta(item, downloadState),
            lead = moduleNews(item),
            tabularFigures = item.kind == ModuleKind.SINGLE_FILE && downloadState is DownloadState.Downloading,
            modifier = Modifier.weight(1f)
        )
        // Only folders have files to act on together.
        BulkActionButton(action = bulkAction, name = module.name, onAction = onAction)
        ModuleTrailing(
            item = item,
            downloadState = downloadState,
            onDownloadClick = onDownloadClick,
            onCancelClick = onCancelClick,
            onOpenClick = onOpenClick
        )
    }
}

/** The second line of a module row: the type of an activity, the site of a link that leaves the app or what the file is. */
@Composable
private fun moduleMeta(item: CourseListItem.Module, downloadState: DownloadState): String? = when (item.kind) {
    ModuleKind.ACTIVITY -> stringResource(activityNameRes(item.module.type))
    ModuleKind.SINGLE_FILE -> item.browserHost() ?: fileMeta(item.module.files.first().meta, downloadState)
    else -> item.browserHost()
}

/** The files of a module that has more than one, and is not a folder, are listed under it and say it themselves. */
@Composable
private fun moduleNews(item: CourseListItem.Module): String? = when (item.kind) {
    ModuleKind.FOLDER -> newsCountLabel(item.newsCount)
    ModuleKind.SINGLE_FILE -> item.module.files.first().change?.let { changeLabel(it) }
    else -> null
}

@Composable
private fun ModuleTrailing(
    item: CourseListItem.Module,
    downloadState: DownloadState,
    onDownloadClick: (FileUiModel) -> Unit,
    onCancelClick: (FileUiModel) -> Unit,
    onOpenClick: (FileUiModel) -> Unit
) {
    when {
        item.kind == ModuleKind.FOLDER -> ExpandChevron(expanded = item.isFolderExpanded)
        item.kind == ModuleKind.ACTIVITY || item.browserHost() != null -> OpensBrowserIcon()
        item.kind == ModuleKind.SINGLE_FILE -> {
            val file = item.module.files.first()
            FileActionButton(
                state = downloadState,
                onDownloadClick = { onDownloadClick(file) },
                onCancelClick = { onCancelClick(file) },
                onOpenClick = { onOpenClick(file) }
            )
        }
    }
}

private fun ModuleUiModel.toLinkPreview(): FileUiModel = FileUiModel(
    filename = name,
    filepath = "/",
    download = DownloadableFile.of(url.orEmpty(), name),
    fileUrl = url.orEmpty(),
    fileSize = 0L,
    mimeType = "text/html",
    meta = ""
)
