package it.polimi.webeep.feature.download.presentation

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import it.polimi.webeep.R
import it.polimi.webeep.core.common.FileUtils
import it.polimi.webeep.core.ui.components.courseCoverColors
import it.polimi.webeep.core.ui.theme.WeBeepMotion
import it.polimi.webeep.core.ui.util.LocalReduceMotion

/** How many courses get their own part of the bar; the rest share one. */
internal const val STORAGE_BAR_COURSES = 5

internal const val STORAGE_DOT_TAG = "storage_dot"

private val BarHeight = 12.dp
private val PartGap = 2.dp
private val MinPartWidth = 4.dp
private val DotSize = 12.dp

/** A part of the storage bar; [courseId] and [artKey] are null for the part of all the other files. */
internal data class StorageBarPart(val courseId: Int?, val artKey: String?, val sizeBytes: Long)

/**
 * The parts of the bar: the first known courses of [courses], which come biggest first, then one part for
 * everything else, if there is anything.
 */
internal fun storageBarParts(courses: List<CourseStorage>): List<StorageBarPart> {
    val own = courses.filter { it.artKey != null }.take(STORAGE_BAR_COURSES)
    val parts = own.map { StorageBarPart(it.courseId, it.artKey, it.sizeBytes) }
    val others = courses.sumOf { it.sizeBytes } - own.sumOf { it.sizeBytes }
    return if (others > 0) parts + StorageBarPart(courseId = null, artKey = null, sizeBytes = others) else parts
}

/**
 * The width of each part of a bar [width] wide, in the order of [sizes], with [gap] between the parts. Widths follow
 * the sizes, except that no part with something in it is narrower than [minimum] while there is room for that; the
 * others give up the difference. Parts of size zero have no width and no gap.
 */
internal fun storageBarWidths(sizes: List<Long>, width: Float, gap: Float, minimum: Float): List<Float> {
    var proportional = sizes.indices.filter { sizes[it] > 0 }
    val count = proportional.size
    if (count == 0) return List(sizes.size) { 0f }
    val room = (width - gap * (count - 1)).coerceAtLeast(0f)
    val floor = minOf(minimum, room / count)
    var shared: Float
    var total: Double
    while (true) {
        shared = room - floor * (count - proportional.size)
        total = proportional.sumOf { sizes[it].toDouble() }
        val tooSmall = proportional.filter { sizes[it] / total * shared < floor }
        if (tooSmall.isEmpty()) break
        proportional = proportional - tooSmall.toSet()
    }
    return sizes.indices.map { index ->
        when {
            sizes[index] <= 0 -> 0f
            index in proportional -> (sizes[index] / total * shared).toFloat()
            else -> floor
        }
    }
}

/** The space the downloads take, split by course in the colours of the covers. It grows in once. */
@Composable
internal fun StorageBar(parts: List<StorageBarPart>, totalBytes: Long, courseCount: Int, modifier: Modifier = Modifier) {
    val size = FileUtils.formatFileSize(totalBytes)
    val description = if (courseCount > 0) {
        pluralStringResource(R.plurals.storage_bar_courses_description, courseCount, size, courseCount)
    } else {
        stringResource(R.string.storage_bar_description, size)
    }
    val colors = parts.map { partColor(it.artKey) }
    val reduceMotion = LocalReduceMotion.current
    var grown by rememberSaveable { mutableStateOf(false) }
    val progress = remember { Animatable(if (grown || reduceMotion) 1f else 0f) }
    LaunchedEffect(Unit) {
        grown = true
        progress.animateTo(1f, WeBeepMotion.enter(WeBeepMotion.TRANSITION_MS, reduceMotion))
    }
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(BarHeight)
            .clip(CircleShape)
            .semantics { contentDescription = description }
    ) {
        val gap = PartGap.toPx()
        val widths = storageBarWidths(parts.map { it.sizeBytes }, this.size.width, gap, MinPartWidth.toPx())
        clipRect(right = this.size.width * progress.value) {
            var left = 0f
            widths.forEachIndexed { index, width ->
                if (width > 0f) {
                    drawRect(color = colors[index], topLeft = Offset(left, 0f), size = Size(width, this@Canvas.size.height))
                    left += width + gap
                }
            }
        }
    }
}

/** The colour of a course in the bar, next to its row. Decorative: the row names the course. */
@Composable
internal fun StorageDot(artKey: String?, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .testTag(STORAGE_DOT_TAG)
            .size(DotSize)
            .background(partColor(artKey), CircleShape)
    )
}

@Composable
private fun partColor(artKey: String?): Color = artKey?.let { courseCoverColors(it).accent } ?: MaterialTheme.colorScheme.outline
