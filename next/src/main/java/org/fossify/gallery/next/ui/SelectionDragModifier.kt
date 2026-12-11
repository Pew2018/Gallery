package org.fossify.gallery.next.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Density
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.fossify.gallery.next.browse.SELECTION_EDGE_SCROLL_DP

/**
 * One step of a drag-to-select gesture, handed to the page (D057).
 *
 * The page owns the item order, so it does the hit test and the range maths; this file only
 * decides *when* a press became a drag and how the viewport follows the finger.
 */
data class SelectionDrag(val start: Offset, val current: Offset)

/**
 * Long-press-then-drag over a grid.
 *
 * Deliberately not built on `combinedClickable`: that callback fires once and never says
 * whether the finger stayed down, which is exactly what a paint gesture needs to know. Here a
 * still press arms selection (the system long-press timeout is the threshold), and movement
 * after that is consumed so the grid stops scrolling — without the consume the list would keep
 * moving under the finger and the painted run would jump.
 *
 * The grid keeps every move below the long-press threshold, which is why plain scrolling is
 * untouched: nothing is consumed and nothing is painted until the press has lasted long enough.
 */
fun Modifier.selectionDrag(
    enabled: Boolean,
    gridState: LazyGridState,
    scope: CoroutineScope,
    onBegin: (Offset) -> Unit,
    onMove: (Offset) -> Unit,
    onEnd: () -> Unit,
): Modifier = if (!enabled) {
    this
} else {
    this.pointerInput(enabled) {
        val edgePx = SELECTION_EDGE_SCROLL_DP.dp.toPx()
        val maxStep = 14.dp.toPx()
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            // Anything shorter than this is a tap and belongs to the cell underneath.
            val longPress = awaitLongPressOrCancellation(down.id) ?: return@awaitEachGesture
            onBegin(longPress.position)
            var scrollJob: Job? = null
            try {
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == longPress.id }
                    if (change == null || !change.pressed) {
                        onEnd()
                        return@awaitEachGesture
                    }
                    val delta = change.positionChange()
                    if (abs(delta.x) > 0.5f || abs(delta.y) > 0.5f) {
                        change.consume()
                        onMove(change.position)
                        if (scrollJob?.isActive != true) {
                            val y = change.position.y
                            val top = y
                            val bottom = size.height - y
                            if (top <= edgePx || bottom <= edgePx) {
                                val direction = if (top <= edgePx) -1f else 1f
                                val distance = if (direction < 0) top else bottom
                                val ratio = ((edgePx - distance.coerceAtLeast(0f)) / edgePx)
                                    .coerceIn(0.05f, 1f)
                                scrollJob = scope.launch {
                                    while (isActive) {
                                        gridState.scrollBy(direction * maxStep * ratio)
                                        delay(16)
                                    }
                                }
                            }
                        }
                    }
                }
            } finally {
                scrollJob?.cancel()
            }
        }
    }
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
 * Bounding rectangle of the cells in [indices], in grid coordinates, for the paint outline.
 * Null when none of them is currently laid out.
 */
fun paintedRect(
    gridState: LazyGridState,
    indices: Set<Int>,
): Rect? {
    if (indices.isEmpty()) return null
    val visible = gridState.layoutInfo.visibleItemsInfo.filter { it.index in indices }
    if (visible.isEmpty()) return null
    var left = Int.MAX_VALUE
    var top = Int.MAX_VALUE
    var right = Int.MIN_VALUE
    var bottom = Int.MIN_VALUE
    for (item in visible) {
        left = minOf(left, item.offset.x)
        top = minOf(top, item.offset.y)
        right = maxOf(right, item.offset.x + item.size.width)
        bottom = maxOf(bottom, item.offset.y + item.size.height)
    }
    return Rect(
        left = left.toFloat(),
        top = top.toFloat(),
        right = right.toFloat(),
        bottom = bottom.toFloat(),
    )
}

/**
 * Outline of the run being painted: a 2dp rounded rectangle over the covered cells.
 *
 * Without it the user cannot see which run a drag is about to apply — the whole point of
 * painting is that it is a range gesture, not a series of taps. Drawn from the grid's own
 * layout offsets, so it stays correct while the list scrolls under the finger.
 */
@Composable
fun SelectionPaintOverlay(rect: Rect?, color: androidx.compose.ui.graphics.Color) {
    if (rect == null || rect.width <= 0f || rect.height <= 0f) return
    val density = LocalDensity.current
    val left = with(density) { rect.left.toDp() }
    val top = with(density) { rect.top.toDp() }
    val width = with(density) { rect.width.toDp() }
    val height = with(density) { rect.height.toDp() }
    val strokePx = with(density) { 2.dp.toPx() }
    val cornerPx = with(density) { 12.dp.toPx() }
    androidx.compose.foundation.layout.Box(
        modifier = Modifier
            .offset(x = left, y = top)
            .size(width = width, height = height)
            .drawBehind {
                drawRoundRect(
                    color = color,
                    topLeft = Offset(strokePx, strokePx),
                    size = Size(
                        (size.width - strokePx * 2).coerceAtLeast(0f),
                        (size.height - strokePx * 2).coerceAtLeast(0f),
                    ),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(cornerPx),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = strokePx),
                )
            },
    )
}
