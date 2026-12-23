package it.polimi.webeep.feature.fileviewer.presentation.components.pdf

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.ScrollableDefaults
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import it.polimi.webeep.core.ui.theme.WeBeepMotion
import it.polimi.webeep.core.ui.theme.WeBeepSpacing
import it.polimi.webeep.core.ui.util.LocalReduceMotion
import it.polimi.webeep.core.ui.util.ZoomState
import it.polimi.webeep.core.ui.util.rememberZoomState
import it.polimi.webeep.core.ui.util.zoomable
import it.polimi.webeep.feature.fileviewer.presentation.components.BarPageButton
import it.polimi.webeep.feature.fileviewer.presentation.components.PagePill
import it.polimi.webeep.feature.fileviewer.presentation.components.ViewerBarClearance
import it.polimi.webeep.feature.fileviewer.presentation.components.ViewerZoomBar
import kotlin.math.abs
import kotlin.math.min
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

private const val PAGE_READ_SETTLE_MS = 500L

/** How long the page number stays after the last movement when the bar is hidden. */
private const val PAGE_PILL_MS = 1_500L

/**
 * Continuous page list. Pinch zooms around the fingers; while zoomed, vertical
 * pan past the page edge keeps scrolling through pages. [contentPadding] keeps
 * the first page clear of the overlaid top bar without moving when it hides.
 * The bar for page and zoom follows [chromeVisible].
 */
@Composable
internal fun PdfPages(
    session: PdfRendererSession,
    pageCount: Int,
    defaultAspectRatio: Float,
    highResWidth: Int,
    onToggleFullScreen: () -> Unit,
    onZoomedChange: (Boolean) -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    initialPage: Int = 0,
    onPageRead: (Int) -> Unit = {},
    chromeVisible: Boolean = true
) {
    val coroutineScope = rememberCoroutineScope()
    val reduceMotion = LocalReduceMotion.current
    val zoomState = rememberZoomState()
    // rememberLazyListState is saveable: the page survives rotation, and the saved state wins over initialPage.
    val lazyListState = rememberLazyListState(initialFirstVisibleItemIndex = initialPage)
    val currentPage by rememberCurrentPage(lazyListState, zoomState)
    var showGoToPage by remember { mutableStateOf(false) }

    val currentOnZoomedChange by rememberUpdatedState(onZoomedChange)
    LaunchedEffect(zoomState.isZoomed) { currentOnZoomedChange(zoomState.isZoomed) }
    LaunchedEffect(currentPage) { session.prefetchAround(currentPage, pageCount) }
    ReportPageRead(lazyListState, onPageRead)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .pointerInput(zoomState) {
                detectTapGestures(
                    onTap = { onToggleFullScreen() },
                    onDoubleTap = { tap ->
                        coroutineScope.launch {
                            zoomState.toggleZoom(tap, WeBeepMotion.smooth(reduceMotion = reduceMotion))
                        }
                    }
                )
            }
    ) {
        PdfPageList(
            session = session,
            pageCount = pageCount,
            defaultAspectRatio = defaultAspectRatio,
            highResWidth = highResWidth,
            lazyListState = lazyListState,
            zoomState = zoomState,
            contentPadding = contentPadding
        )
        ViewerZoomBar(visible = chromeVisible, zoomState = zoomState, modifier = Modifier.align(Alignment.BottomCenter)) {
            BarPageButton(currentPage = currentPage, pageCount = pageCount, onClick = { showGoToPage = true })
        }
        val scrolledLately by rememberScrolledLately(lazyListState)
        PagePill(
            visible = !chromeVisible && scrolledLately,
            currentPage = currentPage,
            pageCount = pageCount,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }

    if (showGoToPage) {
        GoToPageDialog(
            pageCount = pageCount,
            onDismiss = { showGoToPage = false },
            onGo = { page ->
                showGoToPage = false
                coroutineScope.launch {
                    zoomState.reset()
                    if (reduceMotion) lazyListState.scrollToItem(page) else lazyListState.animateScrollToItem(page)
                }
            }
        )
    }
}

@Composable
private fun PdfPageList(
    session: PdfRendererSession,
    pageCount: Int,
    defaultAspectRatio: Float,
    highResWidth: Int,
    lazyListState: LazyListState,
    zoomState: ZoomState,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier
) {
    val coroutineScope = rememberCoroutineScope()
    val flingBehavior = ScrollableDefaults.flingBehavior()
    val zoomRegions = rememberZoomRegions(session, lazyListState, zoomState)

    LazyColumn(
        state = lazyListState,
        contentPadding = PaddingValues(
            start = WeBeepSpacing.xs,
            end = WeBeepSpacing.xs,
            top = contentPadding.calculateTopPadding() + WeBeepSpacing.xs,
            bottom = contentPadding.calculateBottomPadding() + ViewerBarClearance
        ),
        verticalArrangement = Arrangement.spacedBy(WeBeepSpacing.xs),
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .fillMaxSize()
            .zoomable(
                state = zoomState,
                onVerticalOverflow = { dy -> lazyListState.dispatchRawDelta(-dy) },
                onVerticalFling = { velocityY ->
                    coroutineScope.launch {
                        lazyListState.scroll {
                            with(flingBehavior) { performFling(-velocityY) }
                        }
                    }
                }
            )
    ) {
        items(
            count = pageCount,
            key = { index -> index },
            contentType = { "pdf_page" }
        ) { pageIndex ->
            PdfPageItem(
                session = session,
                pageIndex = pageIndex,
                defaultAspectRatio = defaultAspectRatio,
                highResWidth = highResWidth,
                zoomRegion = zoomRegions[pageIndex]
            )
        }
    }
}

/** True from any movement of the list until it has been still for [PAGE_PILL_MS], panning while zoomed included. */
@Composable
private fun rememberScrolledLately(lazyListState: LazyListState): State<Boolean> = produceState(false, lazyListState) {
    snapshotFlow { lazyListState.firstVisibleItemIndex to lazyListState.firstVisibleItemScrollOffset }
        .drop(1)
        .collectLatest {
            value = true
            delay(PAGE_PILL_MS)
            value = false
        }
}

/** Reports the page being read once it has been still for a moment, and again when the viewer is left. */
@Composable
private fun ReportPageRead(lazyListState: LazyListState, onPageRead: (Int) -> Unit) {
    val currentOnPageRead by rememberUpdatedState(onPageRead)
    LaunchedEffect(lazyListState) {
        snapshotFlow { lazyListState.readingPage() }.collectLatest { page ->
            delay(PAGE_READ_SETTLE_MS)
            currentOnPageRead(page)
        }
    }
    DisposableEffect(lazyListState) {
        onDispose { currentOnPageRead(lazyListState.readingPage()) }
    }
}

/**
 * The page to reopen at: the one at the top, or the next when less than half of it is left. Unlike the page at the
 * centre, which the indicator shows, opening at this one gives the same answer again, so it does not creep forward.
 */
private fun LazyListState.readingPage(): Int {
    val first = firstVisibleItemIndex
    val size = layoutInfo.visibleItemsInfo.firstOrNull { it.index == first }?.size ?: return first
    val mostlyGone = firstVisibleItemScrollOffset > size / 2
    return if (mostlyGone && first < layoutInfo.totalItemsCount - 1) first + 1 else first
}

/** What the sharp regions depend on: any change restarts the wait for stillness. */
private data class ZoomSnapshot(
    val scale: Float,
    val offset: Offset,
    val viewport: IntSize,
    val topPadding: Int,
    val pages: List<Triple<Int, Int, Int>>,
    val moving: Boolean
)

/** Renders the visible part of each visible page again once a zoomed list has settled. Does nothing near 1x. */
@Composable
private fun rememberZoomRegions(session: PdfRendererSession, lazyListState: LazyListState, zoomState: ZoomState): PdfZoomRegions<Bitmap> {
    val regions = remember(session) { PdfZoomRegions<Bitmap>() }
    val density = LocalDensity.current
    val sidePadding = with(density) { WeBeepSpacing.xs.roundToPx() }
    val maxPageWidth = with(density) { MaxPageWidth.roundToPx() }
    LaunchedEffect(regions, lazyListState, zoomState, sidePadding, maxPageWidth) {
        snapshotFlow {
            val layout = lazyListState.layoutInfo
            ZoomSnapshot(
                scale = zoomState.scale,
                offset = zoomState.offset,
                viewport = layout.viewportSize,
                topPadding = -layout.viewportStartOffset,
                pages = layout.visibleItemsInfo.map { Triple(it.index, it.offset, it.size) },
                moving = zoomState.isGestureActive || lazyListState.isScrollInProgress
            )
        }.collectLatest { snapshot ->
            regions.prune(snapshot.pages.mapTo(mutableSetOf()) { it.first }, snapshot.scale)
            if (!shouldRenderRegions(snapshot.scale, snapshot.moving)) return@collectLatest
            delay(REGION_SETTLE_MS)
            regions.render(snapshot.targets(sidePadding, maxPageWidth), snapshot.scale) { page, region ->
                session.region(page, region.rect, region.width, region.height)
            }
        }
    }
    return regions
}

private fun ZoomSnapshot.targets(sidePadding: Int, maxPageWidth: Int): Map<Int, PageRegion> {
    // Mirrors the list's layout: pages fill the width between the paddings, up to a maximum, and are centred.
    val contentWidth = viewport.width - 2 * sidePadding
    val pageWidth = min(contentWidth, maxPageWidth)
    val left = sidePadding + (contentWidth - pageWidth) / 2
    return pages.mapNotNull { (index, itemOffset, height) ->
        val bounds = PageBounds(left.toFloat(), (itemOffset + topPadding).toFloat(), pageWidth.toFloat(), height.toFloat())
        visiblePageRegion(viewport.width, viewport.height, scale, offset.x, offset.y, bounds)?.let { index to it }
    }.toMap()
}

/** The page whose centre is closest to the middle of the screen, which is not the middle of the list while zoomed. */
@Composable
private fun rememberCurrentPage(lazyListState: LazyListState, zoomState: ZoomState): State<Int> = remember(lazyListState, zoomState) {
    derivedStateOf {
        val layoutInfo = lazyListState.layoutInfo
        val listCenter = (layoutInfo.viewportEndOffset + layoutInfo.viewportStartOffset) / 2
        val viewportCenter = listCenter - zoomState.offset.y / zoomState.scale
        layoutInfo.visibleItemsInfo
            .minByOrNull { abs(it.offset + (it.size / 2) - viewportCenter) }
            ?.index ?: 0
    }
}
