package it.polimi.webeep.feature.dashboard.presentation.components

import androidx.compose.ui.unit.dp

/**
 * Sizes of the course card and of its grid that the loading skeleton (CourseCardSkeleton) mirrors,
 * so the placeholder cannot drift from the real list.
 */
internal object CourseCardDimens {
    /** Width of the side cover, the same for a photo and for the generated art, so the list keeps one rhythm. */
    val CoverWidth = 88.dp

    /** With one line of text the cover is still at least as tall as it is wide. */
    val MinHeight = CoverWidth

    /** Minimum card width: one column on phones, more on tablets / landscape. */
    val GridMinCellWidth = 320.dp
}
