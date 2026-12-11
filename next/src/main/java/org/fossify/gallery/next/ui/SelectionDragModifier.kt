package org.fossify.gallery.next.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.fossify.gallery.next.browse.SELECTION_EDGE_SCROLL_DP
import org.fossify.gallery.next.browse.edgeScrollStep

/**
 * What one drag gesture knows about the selection it started from (D057).
 *
 * The page owns the item order, so it does the hit test and the range maths; this file only
 * decides *when* a press became a drag and how the viewport follows the finger.
 *
 * It is a plain holder, not `mutableStateOf`: a press touches it before anything is painted,
 * and the only thing the composition must react to is the outline, which the page keeps in
 * its own state. Written by the gesture callbacks, read by them on the next move.
 */
class SelectionDragSession {
    /** Selection as it was when the finger went down — before the cell's own long press. */
    var startIds: Set<String> = emptySet()

    /** Item the run is measured from. */
    var anchorId: String? = null

    /** True when the run paints selection on, false when it paints it off. */
    var adds: Boolean = true

    /** What this gesture last applied, so each step only reports the difference. */
    var applied: Set<String>? = null

    /**
     * Captures the pre-gesture selection for [id].
     *
     * Decided on the *down*, not on the long press: the cell under the finger may enter
     * selection on its own long press, and that must not turn an additive run into a
     * subtractive one.
     */
    fun prepare(id: String?, selection: Set<String>) {
        startIds = selection
        anchorId = id
        adds = id != null && id !in selection
        applied = null
    }

    fun reset() {
        startIds = emptySet()
        anchorId = null
        applied = null
    }
}

/**
 * Long-press-then-drag over a grid.
 *
 * Deliberately not built on `combinedClickable`: that callback fires once and never says
 * whether the finger stayed down, which is exactly what a paint gesture needs to know. Here a
 * still press arms selection (the system long-press timeout is the threshold), and movement
 * after that is consumed so the grid stops scrolling — without the consume the list would keep
 * moving under the finger and the painted run would jump.
 *
 * Two details make the difference between "works" and "does nothing on a real build":
 *
 * - the callbacks are read through [rememberUpdatedState] and the modifier itself is
 *   remembered, so a recomposition in the middle of the gesture (every painted step is one)
 *   cannot restart the pointer handler and cancel the drag;
 * - every pointer event is taken in [PointerEventPass.Initial], one pass *before* the grid.
 *   Consuming there is what actually stops the list from scrolling under the paint; the same
 *   consume in the default pass arrives after the scroller has already moved.
 *
 * The grid keeps every move below the long-press threshold, which is why plain scrolling is
 * untouched: nothing is consumed and nothing is painted until the press has lasted long enough.
 */
@Composable
fun Modifier.selectionDrag(
    enabled: Boolean,
    onDown: (Offset) -> Unit,
    onBegin: (Offset) -> Unit,
    onMove: (Offset) -> Unit,
    onEnd: () -> Unit,
    /** The scrollable the gesture drags over; exactly one of the two is set. */
    gridState: LazyGridState? = null,
    listState: LazyListState? = null,
): Modifier {
    val down = rememberUpdatedState(onDown)
    val begin = rememberUpdatedState(onBegin)
    val move = rememberUpdatedState(onMove)
    val end = rememberUpdatedState(onEnd)
    val scope = rememberCoroutineScope()
    return remember(enabled, gridState, listState, scope) {
        if (!enabled || (gridState == null && listState == null)) {
            Modifier
        } else {
            Modifier.pointerInput(gridState, listState) {
                val edgePx = SELECTION_EDGE_SCROLL_DP.dp.toPx()
                val maxStepPx = 18.dp.toPx()
                val holdMs = viewConfiguration.longPressTimeoutMillis
                val slopPx = viewConfiguration.touchSlop
                awaitEachGesture {
                    val press = awaitFirstDown(
                        requireUnconsumed = false,
                        pass = PointerEventPass.Initial,
                    )
                    down.value(press.position)
                    // Anything shorter than this is a tap and belongs to the cell underneath,
                    // and anything that travels further is a scroll. Both are decided here
                    // without looking at consumption: the cell under the finger consumes its
                    // own down, and the SDK's long-press helper treats that as a cancel.
                    val cancelled = withTimeoutOrNull(holdMs) {
                        var travelled = 0f
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val change = event.changes.firstOrNull { it.id == press.id }
                                ?: return@withTimeoutOrNull true
                            if (!change.pressed) return@withTimeoutOrNull true
                            if (change.positionChanged()) {
                                travelled += change.positionChange().getDistance()
                                if (travelled > slopPx) return@withTimeoutOrNull true
                            }
                        }
                        @Suppress("UNREACHABLE_CODE")
                        false
                    }
                    // Null means the timeout expired with the finger still down.
                    if (cancelled != null) return@awaitEachGesture
                    begin.value(press.position)
                    var position = press.position
                    var step = 0f
                    // One loop drives the auto-scroll and the painting that follows it:
                    // while the finger holds near an edge the list moves, and the run must
                    // grow with it even though the pointer itself stands still.
                    val scroll = scope.launch {
                        while (isActive) {
                            if (step != 0f) {
                                if (gridState != null) {
                                    gridState.scrollBy(step)
                                } else {
                                    listState?.scrollBy(step)
                                }
                                move.value(position)
                            }
                            delay(16L)
                        }
                    }
                    try {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val change = event.changes.firstOrNull { it.id == press.id }
                                ?: break
                            if (change.positionChanged()) {
                                change.consume()
                                position = change.position
                                move.value(position)
                            }
                            if (!change.pressed) break
                            step = edgeStep(position.y, size.height.toFloat(), edgePx, maxStepPx)
                        }
                    } finally {
                        // Tell the page first: it drops the anchor, so a frame that the
                        // scroll loop had already queued can no longer paint anything.
                        step = 0f
                        end.value()
                        scroll.cancel()
                    }
                }
            }
        }
    }
}

/** Signed scroll step for a pointer at [y] inside a viewport [height] px tall. */
private fun edgeStep(y: Float, height: Float, edgePx: Float, maxStepPx: Float): Float {
    val top = y.coerceAtLeast(0f)
    val bottom = (height - y).coerceAtLeast(0f)
    if (top <= edgePx) return -edgeScrollStep(top, edgePx, maxStepPx)
    if (bottom <= edgePx) return edgeScrollStep(bottom, edgePx, maxStepPx)
    return 0f
}

/**
 * Hit-tests a pointer against the grid's visible cells.
 *
 * Returns the flat item index (slot) under the finger, or null when the pointer sits outside the
 * content area (over a header, in the padding, past the last row). Uses only the layout info the
 * grid already publishes, so it stays correct while the list scrolls under the finger.
 */
fun slotUnderPointer(
    gridState: LazyGridState,
    position: Offset,
    slotOf: (Int) -> Int?,
): Int? {
    val visible = gridState.layoutInfo.visibleItemsInfo
    val hit = visible.firstOrNull { item ->
        position.x >= item.offset.x &&
            position.x < item.offset.x + item.size.width &&
            position.y >= item.offset.y &&
            position.y < item.offset.y + item.size.height
    } ?: return null
    return slotOf(hit.index)
}


/**
 * Highlight of the run being painted, drawn per cell (D063).
 *
 * This started as one rectangle around every covered cell, which read as a stray frame the
 * moment the run happened to be a plain block — and it also enclosed cells the drag never
 * touched (an L-shaped path boxes in its missing corner). Per-cell marks fix both: only the
 * cells actually painted light up, and each mark sits inside a thumbnail instead of crossing
 * the grid.
 *
 * It fades out when the finger lifts rather than vanishing: an instant removal reads as a
 * flicker.
 */
@Composable
fun SelectionPaintOverlay(
    rects: List<Rect>,
    color: androidx.compose.ui.graphics.Color,
    visible: Boolean,
) {
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = if (visible) 80 else 140),
        label = "selection-paint-alpha",
    )
    if (alpha <= 0.01f) return
    val density = LocalDensity.current
    for (rect in rects) {
        if (rect.width <= 0f || rect.height <= 0f) continue
        val left = with(density) { rect.left.toDp() }
        val top = with(density) { rect.top.toDp() }
        val width = with(density) { rect.width.toDp() }
        val height = with(density) { rect.height.toDp() }
        val inset = with(density) { 1.5.dp }
        Box(
            modifier = Modifier
                .offset(x = left, y = top)
                .size(width = width, height = height)
                .graphicsLayer { this.alpha = alpha }
                .drawBehind {
                    // A wash plus a hairline inside the thumbnail: the cell keeps its own
                    // selected border, so the two marks must not stack into a double frame.
                    drawRoundRect(
                        color = color.copy(alpha = 0.10f),
                        topLeft = Offset.Zero,
                        size = size,
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(12.dp.toPx()),
                    )
                    drawRoundRect(
                        color = color.copy(alpha = 0.55f),
                        topLeft = Offset(inset.toPx(), inset.toPx()),
                        size = Size(
                            (size.width - inset.toPx() * 2).coerceAtLeast(0f),
                            (size.height - inset.toPx() * 2).coerceAtLeast(0f),
                        ),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(10.dp.toPx()),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5.dp.toPx()),
                    )
                },
        )
    }
}

/** Every painted cell's rectangle, in grid coordinates; only laid-out cells are returned. */
fun paintedRects(gridState: LazyGridState, indices: Set<Int>): List<Rect> {
    if (indices.isEmpty()) return emptyList()
    return gridState.layoutInfo.visibleItemsInfo
        .filter { it.index in indices }
        .map { item ->
            Rect(
                left = item.offset.x.toFloat(),
                top = item.offset.y.toFloat(),
                right = (item.offset.x + item.size.width).toFloat(),
                bottom = (item.offset.y + item.size.height).toFloat(),
            )
        }
}
