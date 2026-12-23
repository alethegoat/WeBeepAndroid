package it.polimi.webeep.feature.search.presentation.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import it.polimi.webeep.R
import it.polimi.webeep.core.ui.components.FileTypeIcon
import it.polimi.webeep.core.ui.components.GroupPosition
import it.polimi.webeep.core.ui.components.GroupedListItem
import it.polimi.webeep.core.ui.components.RowIconSize
import it.polimi.webeep.core.ui.components.RowLabels
import it.polimi.webeep.core.ui.components.activityIconAndColor
import it.polimi.webeep.core.ui.components.activityNameRes
import it.polimi.webeep.core.ui.components.fileIconAndColor
import it.polimi.webeep.core.ui.icons.FileKind
import it.polimi.webeep.core.ui.theme.WeBeepColors
import it.polimi.webeep.core.ui.theme.WeBeepSpacing
import it.polimi.webeep.core.ui.theme.WeBeepTheme
import it.polimi.webeep.feature.course.presentation.components.OpensBrowserIcon
import it.polimi.webeep.feature.course.presentation.components.fileMeta
import it.polimi.webeep.feature.download.domain.model.DownloadState
import it.polimi.webeep.feature.search.domain.model.SearchTarget
import it.polimi.webeep.feature.search.presentation.CourseRow
import it.polimi.webeep.feature.search.presentation.EntryRow
import it.polimi.webeep.feature.search.presentation.MarkedText

private const val SEPARATOR = " · "

/** A course; a tap opens it. */
@Composable
internal fun CourseResultRow(row: CourseRow, position: GroupPosition, onClick: () -> Unit, modifier: Modifier = Modifier) {
    ResultRow(
        icon = Icons.Rounded.School to MaterialTheme.colorScheme.primary,
        title = row.title,
        meta = row.details.annotated(),
        clickLabel = stringResource(R.string.news_open_course),
        position = position,
        onClick = onClick,
        modifier = modifier
    )
}

/** A file, folder, link or activity; the end of the row says when a tap leaves the app and which files are on the device. */
@Composable
internal fun EntryResultRow(row: EntryRow, position: GroupPosition, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val opensPage = row.target is SearchTarget.Activity
    val activityName = (row.target as? SearchTarget.Activity)?.let { stringResource(activityNameRes(it.modName)) }
    val clickLabel = when {
        opensPage -> R.string.click_open_in_webeep
        row.browserHost != null -> R.string.click_open_in_browser
        row.target == SearchTarget.Folder -> R.string.news_open_course
        else -> null
    }
    ResultRow(
        icon = entryIcon(row, WeBeepTheme.colors),
        title = row.title,
        meta = row.details.annotated(before = activityName ?: row.browserHost, after = fileMeta(meta = "", state = row.download)),
        clickLabel = clickLabel?.let { stringResource(it) },
        position = position,
        onClick = onClick,
        modifier = modifier
    ) {
        when {
            opensPage || row.browserHost != null -> OpensBrowserIcon()
            row.download == DownloadState.Completed -> Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = stringResource(R.string.file_viewer_downloaded),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .padding(horizontal = WeBeepSpacing.sm)
                    .size(RowIconSize)
            )
        }
    }
}

@Composable
private fun ResultRow(
    icon: Pair<ImageVector, Color>,
    title: MarkedText,
    meta: AnnotatedString,
    clickLabel: String?,
    position: GroupPosition,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: @Composable RowScope.() -> Unit = {}
) {
    GroupedListItem(position = position, modifier = modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClickLabel = clickLabel, onClick = onClick)
                .padding(
                    start = WeBeepSpacing.md,
                    end = WeBeepSpacing.xxs,
                    top = WeBeepSpacing.xs,
                    bottom = WeBeepSpacing.xs
                )
                .heightIn(min = WeBeepSpacing.touchTarget)
        ) {
            FileTypeIcon(icon = icon.first, tint = icon.second)
            Spacer(modifier = Modifier.width(WeBeepSpacing.sm))
            RowLabels(
                title = title.annotated(),
                meta = meta,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = WeBeepSpacing.xs)
            )
            trailing()
        }
    }
}

private fun entryIcon(row: EntryRow, colors: WeBeepColors): Pair<ImageVector, Color> = when (val target = row.target) {
    is SearchTarget.Activity -> activityIconAndColor(target.modName, colors)
    SearchTarget.Folder -> fileIconAndColor(FileKind.Folder, colors)
    is SearchTarget.Link -> fileIconAndColor(FileKind.Link, colors)
    is SearchTarget.File ->
        if (row.browserHost != null) fileIconAndColor(FileKind.Link, colors) else fileIconAndColor(target.file.filename, colors)
}

/** The text with what the query found in bold, between [before] and [after]. */
private fun MarkedText.annotated(before: String? = null, after: String = ""): AnnotatedString = buildAnnotatedString {
    if (before != null) append(before)
    if (!before.isNullOrEmpty() && text.isNotEmpty()) append(SEPARATOR)
    val start = length
    append(text)
    marks.forEach { addStyle(SpanStyle(fontWeight = FontWeight.Bold), start + it.first, start + it.last + 1) }
    if (after.isNotEmpty()) append(if (length > 0) "$SEPARATOR$after" else after)
}
