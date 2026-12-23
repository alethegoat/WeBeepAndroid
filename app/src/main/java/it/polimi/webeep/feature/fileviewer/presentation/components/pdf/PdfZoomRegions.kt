package it.polimi.webeep.feature.fileviewer.presentation.components.pdf

import androidx.compose.runtime.mutableStateMapOf
import kotlin.math.abs

/** Below this zoom the HD page is sharp enough. */
internal const val REGION_MIN_SCALE = 1.2f

/** How long nothing must move before the visible part of the pages is rendered again. */
internal const val REGION_SETTLE_MS = 200L

private const val SCALE_TOLERANCE = 0.01f

/** A rendered [region] of a page, made for the zoom [scale]. */
internal data class RenderedRegion<B>(val region: PageRegion, val scale: Float, val bitmap: B)

/**
 * The sharp overlays of a zoomed PDF, at most one per visible page, kept out of the page cache. [B] is the bitmap,
 * left open so that the decisions can be tested without rendering.
 */
internal class PdfZoomRegions<B : Any> {
    private val regions = mutableStateMapOf<Int, RenderedRegion<B>>()

    operator fun get(pageIndex: Int): RenderedRegion<B>? = regions[pageIndex]

    /** Drops the regions of pages no longer in [visiblePages] and those made for a zoom other than [scale]. */
    fun prune(visiblePages: Set<Int>, scale: Float) {
        val stale = regions.filter { (page, rendered) ->
            page !in visiblePages || abs(scale - rendered.scale) > rendered.scale * SCALE_TOLERANCE
        }.keys.toList()
        stale.forEach { regions.remove(it) }
    }

    /**
     * Renders each of [targets] that is not already there. A page whose [render] gives nothing keeps what it had,
     * which is still in the right place, or the HD page alone.
     */
    suspend fun render(targets: Map<Int, PageRegion>, scale: Float, render: suspend (Int, PageRegion) -> B?) {
        targets.forEach { (page, region) ->
            val current = regions[page]
            if (current?.region != region || current.scale != scale) {
                render(page, region)?.let { regions[page] = RenderedRegion(region, scale, it) }
            }
        }
    }
}

/** Whether a zoom of [scale] calls for sharp regions, given whether anything is still [moving]. */
internal fun shouldRenderRegions(scale: Float, moving: Boolean): Boolean = scale > REGION_MIN_SCALE && !moving
