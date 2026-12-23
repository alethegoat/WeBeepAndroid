package it.polimi.webeep.feature.dashboard.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import it.polimi.webeep.R
import it.polimi.webeep.core.ui.components.CourseArt
import it.polimi.webeep.core.ui.components.courseCoverColors
import it.polimi.webeep.core.ui.theme.WeBeepMotion
import it.polimi.webeep.core.ui.theme.WeBeepSpacing
import it.polimi.webeep.core.ui.theme.WeBeepTheme
import it.polimi.webeep.core.ui.util.LocalReduceMotion

/** Absorbs the binary rounding of `n / 100f * 100f`, which would turn 53% into 52%. */
private const val PERCENT_TOLERANCE = 0.0001f

/**
 * The side cover. The generated art is always there; the photo of the course, if any, is drawn over it
 * and takes the place of the initials once loaded, so the card is never an empty box while loading or on failure.
 */
@Composable
internal fun CourseCover(key: String, initials: String, image: String?, modifier: Modifier = Modifier) {
    val content = courseCoverColors(key).content
    var photoShown by remember(image) { mutableStateOf(false) }
    Box(
        modifier = modifier
            .width(CourseCardDimens.CoverWidth)
            .fillMaxHeight(),
        contentAlignment = Alignment.Center
    ) {
        CourseArt(key = key, modifier = Modifier.matchParentSize())
        // Not behind a photo: a logo with a transparent background would show the letters through it.
        if (!photoShown) CourseInitials(initials = initials, color = content)
        if (!image.isNullOrBlank()) {
            val context = LocalContext.current
            val fadeMillis = WeBeepMotion.duration(WeBeepMotion.SHORT_MS, LocalReduceMotion.current)
            AsyncImage(
                model = remember(context, image, fadeMillis) {
                    ImageRequest.Builder(context).data(image).crossfade(fadeMillis).build()
                },
                contentDescription = null,
                // Takes the size of the cover without having a say in it.
                modifier = Modifier.matchParentSize(),
                contentScale = ContentScale.Crop,
                onSuccess = { photoShown = true }
            )
        }
    }
}

/** Decorative: the title next to it already says which course this is. An icon stands in for missing initials. */
@Composable
private fun CourseInitials(initials: String, color: Color, modifier: Modifier = Modifier) {
    val decorative = modifier.semantics { hideFromAccessibility() }
    if (initials.isNotEmpty()) {
        Text(
            text = initials,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = color,
            maxLines = 1,
            modifier = decorative
        )
    } else {
        Icon(imageVector = Icons.Outlined.School, contentDescription = null, tint = color, modifier = decorative)
    }
}

@Composable
internal fun CourseInfo(text: CourseCardText, progress: Float?, modifier: Modifier = Modifier, firstLineInset: Dp = 0.dp) {
    // No line limits: with large fonts the card grows instead of cutting the title.
    Column(modifier = modifier) {
        if (text.code.isNotBlank()) {
            Text(
                text = text.code,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(end = firstLineInset)
            )
            Spacer(modifier = Modifier.height(WeBeepSpacing.xxs))
        }
        Text(
            text = text.name,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(end = if (text.code.isBlank()) firstLineInset else 0.dp)
        )
        if (text.subtitle.isNotBlank()) {
            Spacer(modifier = Modifier.height(WeBeepSpacing.xxs))
            Text(
                text = text.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (progress != null) {
            Spacer(modifier = Modifier.height(WeBeepSpacing.sm))
            CourseProgress(progress = progress)
        }
    }
}

/** Bar and percentage, read by screen readers as a single phrase. */
@Composable
private fun CourseProgress(progress: Float, modifier: Modifier = Modifier) {
    // Rounded down: a course is not "100%" until it is complete.
    val percent = (progress * 100 + PERCENT_TOLERANCE).toInt()
    val spoken = stringResource(R.string.course_progress_description, percent)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = spoken },
        horizontalArrangement = Arrangement.spacedBy(WeBeepSpacing.xs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .weight(1f)
                .clearAndSetSemantics {}
                .clip(CircleShape),
            color = MaterialTheme.colorScheme.secondary,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            drawStopIndicator = {}
        )
        Text(
            text = stringResource(R.string.course_progress_value, percent),
            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.semantics { hideFromAccessibility() }
        )
    }
}

@Composable
internal fun FavouriteButton(isFavourite: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(onClick = onClick, modifier = modifier) {
        Icon(
            imageVector = if (isFavourite) Icons.Rounded.Star else Icons.Outlined.StarOutline,
            contentDescription = if (isFavourite) {
                stringResource(R.string.cd_remove_fav)
            } else {
                stringResource(R.string.cd_add_fav)
            },
            tint = if (isFavourite) WeBeepTheme.colors.favourite else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
