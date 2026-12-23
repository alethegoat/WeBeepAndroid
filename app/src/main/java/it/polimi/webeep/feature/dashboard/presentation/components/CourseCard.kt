package it.polimi.webeep.feature.dashboard.presentation.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import it.polimi.webeep.R
import it.polimi.webeep.core.ui.components.courseArtKey
import it.polimi.webeep.core.ui.components.groupedListContainerColor
import it.polimi.webeep.core.ui.theme.WeBeepSpacing
import it.polimi.webeep.core.ui.util.bouncyClickable
import it.polimi.webeep.core.ui.util.courseSharedBounds
import it.polimi.webeep.feature.dashboard.presentation.CourseUiModel

/** Room the first line leaves to the star, on top of the padding of the text. */
private val StarInset = WeBeepSpacing.xl

/** An outline and not another fill: the texts of the card keep their contrast. */
private val ChosenBorder = 2.dp

/**
 * A course of the dashboard: its cover on the left, edge to edge, and its title and progress on the right.
 * [newsCount] files in it are news. [isChosen] marks the course open beside the list.
 */
@Composable
fun CourseCard(
    course: CourseUiModel,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    newsCount: Int = 0,
    isChosen: Boolean = false,
    onFavouriteClick: (() -> Unit)? = null
) {
    val openLabel = stringResource(R.string.cd_open_course)
    val text = remember(course.fullname, course.shortname, course.category) {
        course.toCardText()
    }
    val artKey = remember(course.fullname) { courseArtKey(course.fullname) }
    Card(
        modifier = modifier
            .fillMaxWidth()
            .courseSharedBounds(course.id, isScreen = false)
            .bouncyClickable(
                role = Role.Button,
                onClickLabel = openLabel
            ) { onClick() }
            .then(if (isChosen) Modifier.semantics { selected = true } else Modifier),
        shape = MaterialTheme.shapes.large,
        border = if (isChosen) BorderStroke(ChosenBorder, MaterialTheme.colorScheme.primary) else null,
        // Tonal only (no outline): same surface as the grouped lists elsewhere.
        colors = CardDefaults.cardColors(
            containerColor = groupedListContainerColor(),
            contentColor = MaterialTheme.colorScheme.onSurface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = CourseCardDimens.MinHeight)
                // The cover fills whatever height the text asks for.
                .height(IntrinsicSize.Min)
        ) {
            CourseCover(key = artKey, initials = text.initials, image = course.courseImage)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                CourseInfo(
                    text = text,
                    progress = course.progress,
                    newsCount = newsCount,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(WeBeepSpacing.md),
                    firstLineInset = if (onFavouriteClick != null) StarInset else 0.dp
                )
                // In the corner and not in a column of its own, so large titles keep the width of the card.
                if (onFavouriteClick != null) {
                    FavouriteButton(
                        isFavourite = course.isFavourite,
                        onClick = onFavouriteClick,
                        modifier = Modifier.align(Alignment.TopEnd)
                    )
                }
            }
        }
    }
}
