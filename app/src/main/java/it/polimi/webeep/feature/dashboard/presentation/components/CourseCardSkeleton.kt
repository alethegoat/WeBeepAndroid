package it.polimi.webeep.feature.dashboard.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import it.polimi.webeep.core.ui.components.ShimmerStyle
import it.polimi.webeep.core.ui.components.groupedListContainerColor
import it.polimi.webeep.core.ui.components.rememberShimmerStyle
import it.polimi.webeep.core.ui.components.shimmerPlaceholder
import it.polimi.webeep.core.ui.theme.WeBeepSpacing
import it.polimi.webeep.core.ui.theme.WeBeepTheme
import it.polimi.webeep.feature.dashboard.presentation.TestTags

/** Skeleton line and chip sizes; the card's own sizes come from [CourseCardDimens] to stay in sync. */
private val CodeLineWidth = 56.dp
private val SmallLineHeight = 12.dp
private val TitleLineHeight = 18.dp
private val ChipHeight = 32.dp
private val ChipWidths = listOf(104.dp, 88.dp, 72.dp)

@Composable
fun CourseCardSkeleton(modifier: Modifier = Modifier, style: ShimmerStyle = rememberShimmerStyle()) {
    val small = MaterialTheme.shapes.extraSmall
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = groupedListContainerColor()
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = CourseCardDimens.MinHeight)
                .height(IntrinsicSize.Min)
        ) {
            Box(
                modifier = Modifier
                    .width(CourseCardDimens.CoverWidth)
                    .fillMaxHeight()
                    .shimmerPlaceholder(style, RectangleShape)
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(WeBeepSpacing.md)
            ) {
                Box(
                    modifier = Modifier
                        .width(CodeLineWidth)
                        .height(SmallLineHeight)
                        .shimmerPlaceholder(style, small)
                )
                Spacer(modifier = Modifier.height(WeBeepSpacing.xs))
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.9f)
                        .height(TitleLineHeight)
                        .shimmerPlaceholder(style, small)
                )
                Spacer(modifier = Modifier.height(WeBeepSpacing.xxs))
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.6f)
                        .height(TitleLineHeight)
                        .shimmerPlaceholder(style, small)
                )
                Spacer(modifier = Modifier.height(WeBeepSpacing.xs))
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.45f)
                        .height(SmallLineHeight)
                        .shimmerPlaceholder(style, small)
                )
            }
        }
    }
}

/** Search field and filter chips, in the places the real header gives them. */
@Composable
private fun HeaderSkeleton(style: ShimmerStyle, modifier: Modifier = Modifier) {
    Column(modifier = modifier.dashboardHeaderWidth()) {
        Box(
            modifier = Modifier
                .padding(vertical = WeBeepSpacing.xxs)
                .fillMaxWidth()
                .height(WeBeepSpacing.searchHeight)
                .shimmerPlaceholder(style, CircleShape)
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(WeBeepSpacing.xs)) {
            ChipWidths.forEach { width ->
                // A chip is smaller than the area that can be touched.
                Box(modifier = Modifier.height(WeBeepSpacing.touchTarget), contentAlignment = Alignment.Center) {
                    Box(
                        modifier = Modifier
                            .width(width)
                            .height(ChipHeight)
                            .shimmerPlaceholder(style, MaterialTheme.shapes.extraSmall)
                    )
                }
            }
        }
    }
}

@Composable
fun CourseListSkeleton(modifier: Modifier = Modifier, itemCount: Int = 6) {
    val style = rememberShimmerStyle()
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = CourseCardDimens.GridMinCellWidth),
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = WeBeepSpacing.md,
            top = WeBeepSpacing.xs,
            end = WeBeepSpacing.md,
            bottom = WeBeepSpacing.md
        ),
        verticalArrangement = Arrangement.spacedBy(WeBeepSpacing.sm),
        horizontalArrangement = Arrangement.spacedBy(WeBeepSpacing.sm),
        userScrollEnabled = false
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            HeaderSkeleton(style = style)
        }
        items(itemCount) {
            CourseCardSkeleton(style = style, modifier = Modifier.testTag(TestTags.SKELETON_CARD))
        }
    }
}

@Preview(showBackground = true, name = "Shimmer Card – Light")
@Composable
private fun CourseCardSkeletonLightPreview() {
    WeBeepTheme(darkTheme = false) {
        Box(modifier = Modifier.padding(WeBeepSpacing.md)) {
            CourseCardSkeleton()
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0D1117, name = "Shimmer Card – Dark")
@Composable
private fun CourseCardSkeletonDarkPreview() {
    WeBeepTheme(darkTheme = true) {
        Box(modifier = Modifier.padding(WeBeepSpacing.md)) {
            CourseCardSkeleton()
        }
    }
}

@Preview(showBackground = true, name = "Shimmer List – Light")
@Composable
private fun CourseListSkeletonPreview() {
    WeBeepTheme(darkTheme = false) {
        CourseListSkeleton(itemCount = 4)
    }
}
