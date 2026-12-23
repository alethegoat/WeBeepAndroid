package it.polimi.webeep.core.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import it.polimi.webeep.core.common.CourseTitleParser
import it.polimi.webeep.core.ui.theme.COURSE_PATTERN_MAX_ALPHA
import it.polimi.webeep.core.ui.theme.CourseArtFamily
import it.polimi.webeep.core.ui.theme.CourseCoverColors
import it.polimi.webeep.core.ui.theme.WeBeepTheme
import kotlin.math.max
import kotlin.math.min

enum class CourseArtPattern { Arcs, Bands, Dots, Squares }

data class CourseArtSpec(val family: CourseArtFamily, val pattern: CourseArtPattern)

/** Spreads the close hash codes of close course codes over all the bits. */
private const val HASH_MIX = -0x61c88647
private const val FAMILY_SHIFT = 29
private const val PATTERN_SHIFT = 27

/**
 * The cover of the course identified by [key]. It depends on [String.hashCode] only, whose
 * value is fixed by the language, so a course looks the same after every start and on every device.
 */
fun courseArtOf(key: String): CourseArtSpec {
    val mixed = key.hashCode() * HASH_MIX
    val families = CourseArtFamily.entries
    val patterns = CourseArtPattern.entries
    return CourseArtSpec(
        family = families[(mixed ushr FAMILY_SHIFT) % families.size],
        pattern = patterns[(mixed ushr PATTERN_SHIFT) % patterns.size]
    )
}

/**
 * The key of the cover of the course named [fullname]: its code, or the whole name if it has none.
 * Every screen that draws the cover must use this, so a course looks the same everywhere.
 */
fun courseArtKey(fullname: String): String = CourseTitleParser.parse(fullname).code.orEmpty().trim().ifBlank { fullname }

/** Colours of the cover of [key] in the current theme; `content` is the colour for text on it. */
@Composable
fun courseCoverColors(key: String): CourseCoverColors = WeBeepTheme.colors.courseCovers[courseArtOf(key).family.ordinal]

/** Gradient and pattern cover of a course, decorative; it fills the size given by [modifier]. */
@Composable
fun CourseArt(key: String, modifier: Modifier = Modifier) {
    val spec = remember(key) { courseArtOf(key) }
    val colors = courseCoverColors(key)
    Box(
        modifier = modifier
            .clipToBounds()
            .drawWithCache {
                // No explicit points: Brush.linearGradient then runs from the top left to the bottom right.
                val gradient = Brush.linearGradient(listOf(colors.start, colors.end))
                onDrawBehind {
                    drawRect(gradient)
                    drawPattern(spec.pattern, colors)
                }
            }
    )
}

private fun DrawScope.drawPattern(pattern: CourseArtPattern, colors: CourseCoverColors) = when (pattern) {
    CourseArtPattern.Arcs -> drawArcs(colors)
    CourseArtPattern.Bands -> drawBands(colors)
    CourseArtPattern.Dots -> drawDots(colors)
    CourseArtPattern.Squares -> drawSquares(colors)
}

/** Concentric quarter circles around the bottom right corner. */
private fun DrawScope.drawArcs(colors: CourseCoverColors) {
    val unit = max(size.width, size.height)
    val stroke = Stroke(width = unit * ARC_WIDTH)
    ARC_RADII.forEach { radius ->
        drawCircle(
            color = colors.pattern,
            radius = unit * radius,
            center = Offset(size.width, size.height),
            alpha = COURSE_PATTERN_MAX_ALPHA,
            style = stroke
        )
    }
}

/** Parallel bands rising from left to right, crossing the lower right part. */
private fun DrawScope.drawBands(colors: CourseCoverColors) {
    val span = size.width + size.height
    val width = min(size.width, size.height) * BAND_WIDTH
    BAND_POSITIONS.forEach { position ->
        val along = span * position
        drawLine(
            color = colors.pattern,
            start = Offset(along + width, -width),
            end = Offset(along - size.height - width, size.height + width),
            strokeWidth = width,
            alpha = COURSE_PATTERN_MAX_ALPHA
        )
    }
}

/** A grid of dots that grow towards the bottom right. */
private fun DrawScope.drawDots(colors: CourseCoverColors) {
    val step = min(size.width, size.height) / DOTS_PER_SHORT_SIDE
    val diagonal = size.width + size.height
    var y = step / 2
    while (y < size.height) {
        var x = step / 2
        while (x < size.width) {
            val growth = (x + y) / diagonal
            drawCircle(
                color = colors.pattern,
                radius = step * (DOT_MIN_RADIUS + DOT_RADIUS_GROWTH * growth),
                center = Offset(x, y),
                alpha = COURSE_PATTERN_MAX_ALPHA
            )
            x += step
        }
        y += step
    }
}

/** Three rounded squares along the diagonal; only neighbours overlap, so the opacity stays under the limit. */
private fun DrawScope.drawSquares(colors: CourseCoverColors) {
    val side = min(size.width, size.height) * SQUARE_SIDE
    SQUARE_CENTERS.forEach { (fromRight, fromTop) ->
        val topLeft = Offset(size.width - side * fromRight, side * fromTop) - Offset(side / 2, side / 2)
        drawRoundRect(
            color = colors.pattern,
            topLeft = topLeft,
            size = Size(side, side),
            cornerRadius = CornerRadius(side * SQUARE_CORNER),
            alpha = SQUARE_ALPHA
        )
    }
}

private const val ARC_WIDTH = 0.11f
private val ARC_RADII = listOf(0.3f, 0.56f, 0.82f)
private const val BAND_WIDTH = 0.16f
private val BAND_POSITIONS = listOf(0.48f, 0.7f, 0.92f)
private const val DOTS_PER_SHORT_SIDE = 5f
private const val DOT_MIN_RADIUS = 0.06f
private const val DOT_RADIUS_GROWTH = 0.34f
private const val SQUARE_SIDE = 0.62f
private const val SQUARE_CORNER = 0.24f

/** Two of them together stay below [COURSE_PATTERN_MAX_ALPHA]. */
private const val SQUARE_ALPHA = 0.36f

/** Centres as multiples of the side: distance from the right edge and from the top. */
private val SQUARE_CENTERS = listOf(1.35f to 0.1f, 0.65f to 0.55f, 0.05f to 1.15f)
