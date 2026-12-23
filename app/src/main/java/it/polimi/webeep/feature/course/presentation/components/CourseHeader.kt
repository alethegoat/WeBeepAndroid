package it.polimi.webeep.feature.course.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import it.polimi.webeep.R
import it.polimi.webeep.core.common.CourseTitle
import it.polimi.webeep.core.ui.components.CourseArt
import it.polimi.webeep.core.ui.components.CourseImage
import it.polimi.webeep.core.ui.theme.WeBeepSpacing
import it.polimi.webeep.feature.course.presentation.CourseHeaderUiModel

internal const val COURSE_ART_TAG = "course_art"
internal const val COURSE_SCRIM_TAG = "course_status_bar_scrim"
internal const val COURSE_TITLE_TAG = "course_title"

/** How far the cover reaches below the app bar. */
private val CoverBelowBar = 40.dp

/** Where the cover starts to fade into the page, as a fraction of its height. */
private const val COVER_FADE_START = 0.6f

/** Opacity of the page colour behind the top of the status bar icons, over a photo. */
private const val SCRIM_ALPHA = 0.6f

/**
 * The cover of the course, edge to edge and behind the status and app bars, then its name and labels, then [content].
 * The same in every state of the screen, so that nothing moves from one to the other. [topPadding] is the height of the
 * bars, and a null [header] keeps the line of the title free. [onTitleBottom] gets how far the title ends below the bars,
 * in pixels, while nothing is scrolled.
 */
@Composable
internal fun CourseHeader(
    header: CourseHeaderUiModel?,
    topPadding: Dp,
    modifier: Modifier = Modifier,
    onTitleBottom: (Int) -> Unit = {},
    content: @Composable () -> Unit = {}
) {
    val aboveTitle = with(LocalDensity.current) { CoverBelowBar.roundToPx() + WeBeepSpacing.xs.roundToPx() }
    Column(modifier = modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        CourseCover(
            artKey = header?.artKey,
            imageUrl = header?.imageUrl,
            modifier = Modifier
                .fillMaxWidth()
                .height(topPadding + CoverBelowBar)
        )
        Column(
            modifier = Modifier
                .widthIn(max = MaxContentWidth)
                .fillMaxWidth()
                .padding(horizontal = WeBeepSpacing.md)
                .padding(top = WeBeepSpacing.xs)
        ) {
            val title = header?.let { it.title ?: fallbackCourseTitle() }
            CourseName(name = title?.name, modifier = Modifier.onSizeChanged { onTitleBottom(aboveTitle + it.height) })
            if (title != null) CourseLabels(title)
            content()
        }
    }
}

/** What stands for the name of a course that is not cached. */
@Composable
internal fun fallbackCourseTitle(): CourseTitle {
    val name = stringResource(R.string.course_content_title)
    return remember(name) { CourseTitle(code = null, name = name, teacher = null, academicYear = null) }
}

/** Generated art with the photo of the course over it once loaded, so a photo that fails leaves the art. */
@Composable
private fun CourseCover(artKey: String?, imageUrl: String?, modifier: Modifier = Modifier) {
    val background = MaterialTheme.colorScheme.background
    var photoShown by remember(imageUrl) { mutableStateOf(false) }
    Box(modifier = modifier) {
        if (artKey != null) {
            CourseArt(
                key = artKey,
                modifier = Modifier
                    .matchParentSize()
                    .testTag(COURSE_ART_TAG)
            )
        }
        if (imageUrl != null) {
            CourseImage(url = imageUrl, modifier = Modifier.matchParentSize(), onShow = { photoShown = true })
        }
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(Brush.verticalGradient(COVER_FADE_START to background.copy(alpha = 0f), 1f to background))
        )
        // Only over a photo: the colours of the art already suit the icons of both themes.
        if (photoShown) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsTopHeight(WindowInsets.statusBars)
                    .background(Brush.verticalGradient(listOf(background.copy(alpha = SCRIM_ALPHA), background.copy(alpha = 0f))))
                    .testTag(COURSE_SCRIM_TAG)
            )
        }
    }
}

/** As many lines as it takes: the name of a course is never cut. */
@Composable
private fun CourseName(name: String?, modifier: Modifier = Modifier) {
    Text(
        text = name.orEmpty(),
        style = MaterialTheme.typography.headlineSmall,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = modifier
            .testTag(COURSE_TITLE_TAG)
            .then(if (name != null) Modifier.semantics { heading() } else Modifier)
    )
}

/** A wrapping row of labels for code, teacher and academic year. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CourseLabels(title: CourseTitle, modifier: Modifier = Modifier) {
    if (title.code == null && title.teacher == null && title.academicYear == null) return
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(WeBeepSpacing.xs),
        verticalArrangement = Arrangement.spacedBy(WeBeepSpacing.xs),
        modifier = modifier
            .fillMaxWidth()
            .padding(top = WeBeepSpacing.sm)
    ) {
        title.code?.let { code ->
            MetaLabel(
                icon = Icons.Rounded.Tag,
                text = code,
                description = stringResource(R.string.course_meta_code, code)
            )
        }
        title.teacher?.let { teacher ->
            MetaLabel(
                icon = Icons.Rounded.Person,
                text = teacher,
                description = stringResource(R.string.course_meta_teacher, teacher)
            )
        }
        title.academicYear?.let { year ->
            MetaLabel(
                icon = Icons.Rounded.DateRange,
                text = year,
                description = stringResource(R.string.course_meta_year, year)
            )
        }
    }
}

/** Non-interactive assist-style label (not a chip: it has no click action). */
@Composable
private fun MetaLabel(icon: ImageVector, text: String, description: String, modifier: Modifier = Modifier) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.clearAndSetSemantics { contentDescription = description }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(WeBeepSpacing.xs),
            modifier = Modifier.padding(horizontal = WeBeepSpacing.sm, vertical = WeBeepSpacing.xs)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(AssistChipDefaults.IconSize)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
