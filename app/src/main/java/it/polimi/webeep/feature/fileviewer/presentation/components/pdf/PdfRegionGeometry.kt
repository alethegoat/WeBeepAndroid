package it.polimi.webeep.feature.fileviewer.presentation.components.pdf

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** A part of a page, in fractions of its width and height (0..1). */
internal data class PageRect(val left: Float, val top: Float, val right: Float, val bottom: Float)

/** The visible [rect] of a page and the size of the bitmap that shows it pixel for pixel. */
internal data class PageRegion(val rect: PageRect, val width: Int, val height: Int)

/** Where a page lies in the list, in pixels before the zoom is applied. */
internal data class PageBounds(val left: Float, val top: Float, val width: Float, val height: Float)

/** No side of a region bitmap is ever longer than this. */
internal const val MAX_REGION_SIDE = 4096

/**
 * The part of [page] on screen when the list, [viewportWidth] x [viewportHeight], is scaled by [scale] around its
 * centre and then moved by [offsetX], [offsetY]. Null when nothing of the page shows. The bitmap is never larger
 * than the viewport, nor than [MAX_REGION_SIDE] per side.
 */
internal fun visiblePageRegion(
    viewportWidth: Int,
    viewportHeight: Int,
    scale: Float,
    offsetX: Float,
    offsetY: Float,
    page: PageBounds
): PageRegion? {
    if (scale <= 0f || page.width <= 0f || page.height <= 0f) return null
    // The viewport's edges, taken back into the unscaled coordinates of the list.
    val visibleLeft = unscaled(0f, viewportWidth, scale, offsetX)
    val visibleRight = unscaled(viewportWidth.toFloat(), viewportWidth, scale, offsetX)
    val visibleTop = unscaled(0f, viewportHeight, scale, offsetY)
    val visibleBottom = unscaled(viewportHeight.toFloat(), viewportHeight, scale, offsetY)

    val left = max(visibleLeft, page.left)
    val right = min(visibleRight, page.left + page.width)
    val top = max(visibleTop, page.top)
    val bottom = min(visibleBottom, page.top + page.height)
    if (right <= left || bottom <= top) return null

    val screenWidth = (right - left) * scale
    val screenHeight = (bottom - top) * scale
    val fit = minOf(
        1f,
        min(viewportWidth, MAX_REGION_SIDE) / screenWidth,
        min(viewportHeight, MAX_REGION_SIDE) / screenHeight
    )
    val width = (screenWidth * fit).roundToInt()
    val height = (screenHeight * fit).roundToInt()
    if (width <= 0 || height <= 0) return null

    return PageRegion(
        rect = PageRect(
            left = (left - page.left) / page.width,
            top = (top - page.top) / page.height,
            right = (right - page.left) / page.width,
            bottom = (bottom - page.top) / page.height
        ),
        width = width,
        height = height
    )
}

private fun unscaled(screen: Float, viewport: Int, scale: Float, offset: Float): Float {
    val center = viewport / 2f
    return center + (screen - center - offset) / scale
}
