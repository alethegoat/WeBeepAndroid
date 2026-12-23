// The drawings are coordinates on a fixed canvas: a name for each number would hide the shape.
@file:Suppress("MagicNumber")

package it.polimi.webeep.core.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import it.polimi.webeep.core.ui.theme.WeBeepTheme

/** Drawings for the states with nothing to show, one idea each. */
enum class StateIllustration { NoCourses, NoResults, Offline, Error, SessionExpired, EmptyFolder }

/** Size on screen, kept small enough for the action to stay above the fold on short screens. */
private val DisplayWidth = 144.dp
private val DisplayHeight = 108.dp

/** Size of the drawing space, in the units used by the functions below. */
private const val ART_WIDTH = 160f
private const val ART_HEIGHT = 120f

/** Theme colours of the drawings: [main] for the thick shapes, [soft] behind, [shine] on top. */
private class Inks(val disc: Color, val main: Brush, val soft: Color, val paper: Color, val shine: Color)

/** Draws [illustration] in the theme colours. Decorative: the texts beside it say what happened. */
@Composable
fun StateIllustrationArt(illustration: StateIllustration, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val inks = Inks(
        disc = scheme.secondaryContainer,
        main = Brush.linearGradient(listOf(scheme.primary, scheme.secondary), Offset(30f, 15f), Offset(130f, 105f)),
        soft = scheme.primary.copy(alpha = SOFT_ALPHA),
        paper = scheme.surface,
        shine = WeBeepTheme.colors.glassHighlight.copy(alpha = SHINE_ALPHA)
    )
    Canvas(modifier = modifier.size(DisplayWidth, DisplayHeight)) {
        scale(scaleX = size.width / ART_WIDTH, scaleY = size.height / ART_HEIGHT, pivot = Offset.Zero) {
            drawCircle(color = inks.disc, radius = DISC_RADIUS, center = Offset(ART_WIDTH / 2, ART_HEIGHT / 2))
            when (illustration) {
                StateIllustration.NoCourses -> drawCourseTiles(inks)
                StateIllustration.NoResults -> drawMagnifier(inks)
                StateIllustration.Offline -> drawCloud(inks)
                StateIllustration.Error -> drawBrokenLink(inks)
                StateIllustration.SessionExpired -> drawClosedDoor(inks)
                StateIllustration.EmptyFolder -> drawOpenFolder(inks)
            }
        }
    }
}

private fun stroke(width: Float) = Stroke(width = width, cap = StrokeCap.Round, join = StrokeJoin.Round)

private fun DrawScope.tile(brush: Brush, left: Float, top: Float, width: Float, height: Float, corner: Float) =
    drawRoundRect(brush = brush, topLeft = Offset(left, top), size = Size(width, height), cornerRadius = CornerRadius(corner))

private fun DrawScope.tile(color: Color, left: Float, top: Float, width: Float, height: Float, corner: Float) =
    drawRoundRect(color = color, topLeft = Offset(left, top), size = Size(width, height), cornerRadius = CornerRadius(corner))

private fun DrawScope.shine(inks: Inks, from: Offset, to: Offset) =
    drawLine(color = inks.shine, start = from, end = to, strokeWidth = SHINE_WIDTH, cap = StrokeCap.Round)

/** Stacked course tiles, the front one still blank. */
private fun DrawScope.drawCourseTiles(inks: Inks) {
    rotate(degrees = -12f, pivot = Offset(60f, 60f)) { tile(inks.soft, 30f, 28f, 62f, 54f, 12f) }
    rotate(degrees = 9f, pivot = Offset(100f, 58f)) { tile(inks.soft, 70f, 24f, 62f, 54f, 12f) }
    tile(inks.main, 44f, 40f, 72f, 60f, 14f)
    tile(inks.paper, 54f, 74f, 40f, 6f, 3f)
    tile(inks.paper, 54f, 86f, 26f, 6f, 3f)
    shine(inks, Offset(56f, 46f), Offset(104f, 46f))
}

/** A magnifier over a list with one line missing. */
private fun DrawScope.drawMagnifier(inks: Inks) {
    tile(inks.soft, 30f, 32f, 70f, 9f, 4.5f)
    tile(inks.soft, 30f, 80f, 52f, 9f, 4.5f)
    listOf(32f, 45f, 58f).forEach { left -> tile(inks.soft, left, 56f, 6f, 9f, 3f) }
    val lens = Offset(91f, 56f)
    drawCircle(color = inks.paper, radius = 23f, center = lens)
    drawCircle(brush = inks.main, radius = 23f, center = lens, style = stroke(9f))
    drawLine(brush = inks.main, start = Offset(108f, 74f), end = Offset(127f, 93f), strokeWidth = 12f, cap = StrokeCap.Round)
    drawArc(
        color = inks.shine,
        startAngle = 185f,
        sweepAngle = 70f,
        useCenter = false,
        topLeft = Offset(68f, 33f),
        size = Size(46f, 46f),
        style = stroke(SHINE_WIDTH)
    )
}

/** A cloud whose outline is interrupted: what should come down does not. */
private fun DrawScope.drawCloud(inks: Inks) {
    val cloud = Path().apply {
        // From the right side of the gap, round the cloud, to the left side of the gap.
        moveTo(94f, 82f)
        lineTo(112f, 82f)
        cubicTo(125f, 82f, 133f, 73f, 133f, 63f)
        cubicTo(133f, 52f, 124f, 45f, 114f, 46f)
        cubicTo(112f, 31f, 99f, 23f, 85f, 24f)
        cubicTo(71f, 25f, 61f, 33f, 57f, 45f)
        cubicTo(41f, 43f, 29f, 52f, 29f, 64f)
        cubicTo(29f, 74f, 38f, 82f, 50f, 82f)
        lineTo(64f, 82f)
    }
    drawPath(path = cloud, color = inks.paper)
    drawPath(path = cloud, brush = inks.main, style = stroke(9f))
    listOf(Offset(70f, 100f), Offset(84f, 100f)).forEach { drop ->
        drawLine(color = inks.soft, start = drop, end = drop + Offset(5f, -7f), strokeWidth = 7f, cap = StrokeCap.Round)
    }
    drawArc(
        color = inks.shine,
        startAngle = 195f,
        sweepAngle = 75f,
        useCenter = false,
        topLeft = Offset(66f, 28f),
        size = Size(40f, 40f),
        style = stroke(SHINE_WIDTH)
    )
}

/** Two links of a chain pulled apart. */
private fun DrawScope.drawBrokenLink(inks: Inks) {
    rotate(degrees = -35f, pivot = Offset(80f, 60f)) {
        val left = Path().apply {
            moveTo(64f, 46f)
            lineTo(36f, 46f)
            cubicTo(17f, 46f, 17f, 74f, 36f, 74f)
            lineTo(64f, 74f)
        }
        val right = Path().apply {
            moveTo(96f, 46f)
            lineTo(124f, 46f)
            cubicTo(143f, 46f, 143f, 74f, 124f, 74f)
            lineTo(96f, 74f)
        }
        drawPath(path = left, brush = inks.main, style = stroke(11f))
        drawPath(path = right, brush = inks.main, style = stroke(11f))
        shine(inks, Offset(37f, 43f), Offset(60f, 43f))
        shine(inks, Offset(100f, 43f), Offset(123f, 43f))
        // The sparks of the break.
        listOf(Offset(80f, 40f) to Offset(80f, 29f), Offset(80f, 80f) to Offset(80f, 91f)).forEach { (from, to) ->
            drawLine(brush = inks.main, start = from, end = to, strokeWidth = 5f, cap = StrokeCap.Round)
        }
    }
}

/** A closed door with a small clock: the time to stay in is over. */
private fun DrawScope.drawClosedDoor(inks: Inks) {
    tile(inks.soft, 46f, 18f, 58f, 86f, 12f)
    tile(inks.main, 54f, 26f, 42f, 78f, 8f)
    shine(inks, Offset(62f, 33f), Offset(88f, 33f))
    drawCircle(color = inks.paper, radius = 4.5f, center = Offset(85f, 67f))
    drawLine(color = inks.soft, start = Offset(34f, 104f), end = Offset(116f, 104f), strokeWidth = 5f, cap = StrokeCap.Round)
    val clock = Offset(108f, 80f)
    drawCircle(color = inks.paper, radius = 20f, center = clock)
    drawCircle(brush = inks.main, radius = 20f, center = clock, style = stroke(6f))
    drawLine(brush = inks.main, start = clock, end = clock + Offset(0f, -10f), strokeWidth = 5f, cap = StrokeCap.Round)
    drawLine(brush = inks.main, start = clock, end = clock + Offset(8f, 4f), strokeWidth = 5f, cap = StrokeCap.Round)
}

/** An open folder with nothing inside. */
private fun DrawScope.drawOpenFolder(inks: Inks) {
    val back = Path().apply {
        moveTo(34f, 90f)
        lineTo(34f, 34f)
        quadraticTo(34f, 26f, 42f, 26f)
        lineTo(64f, 26f)
        lineTo(74f, 37f)
        lineTo(112f, 37f)
        quadraticTo(120f, 37f, 120f, 45f)
        lineTo(120f, 90f)
        close()
    }
    drawPath(path = back, color = inks.soft)
    drawPath(path = back, brush = inks.main, style = stroke(6f))
    val front = Path().apply {
        moveTo(34f, 92f)
        lineTo(49f, 62f)
        quadraticTo(51f, 57f, 57f, 57f)
        lineTo(132f, 57f)
        quadraticTo(139f, 57f, 136f, 64f)
        lineTo(123f, 90f)
        quadraticTo(121f, 95f, 115f, 95f)
        lineTo(38f, 95f)
        close()
    }
    drawPath(path = front, brush = inks.main)
    drawPath(path = front, brush = inks.main, style = stroke(5f))
    shine(inks, Offset(59f, 63f), Offset(126f, 63f))
}

private const val DISC_RADIUS = 56f
private const val SOFT_ALPHA = 0.3f
private const val SHINE_ALPHA = 0.55f
private const val SHINE_WIDTH = 2.5f

@Preview(showBackground = true)
@Composable
private fun StateIllustrationPreview() {
    WeBeepTheme(darkTheme = false) {
        StateIllustrationArt(StateIllustration.NoCourses)
    }
}
