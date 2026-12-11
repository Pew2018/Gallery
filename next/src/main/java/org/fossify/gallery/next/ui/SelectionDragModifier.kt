package org.fossify.gallery.next.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.fossify.gallery.next.browse.SELECTION_EDGE_SCROLL_DP
import org.fossify.gallery.next.browse.SELECTION_TOUCH_SLOP_DP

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
 * Longest a paint may run before the grid needs a frame; used by the page to throttle writes.
 * A 16ms budget keeps a 30k-item list from dropping frames while the finger moves.
 */
const val SELECTION_PAINT_FRAME_MS = 16L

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

@Composable
internal fun rememberSelectionDragController(scope: CoroutineScope): SelectionDragController {
    val density = LocalDensity.current
    return remember(scope, density) { SelectionDragController(scope, density) }
}

/** Holds the in-flight drag so the page can read the anchor and the current slot. */
class SelectionDragController(
    private val scope: CoroutineScope,
    private val density: Density,
) {
    private val anchorSlotState = mutableStateOf<Int?>(null)
    val anchorSlot: State<Int?> get() = anchorSlotState

    var lastSlot: Int? = null
        private set

    fun begin(slot: Int?) {
        anchorSlotState.value = slot
        lastSlot = slot
    }

    fun move(slot: Int?): Boolean {
        if (slot == null || slot == lastSlot) return false
        lastSlot = slot
        return true
    }

    fun end() {
        anchorSlotState.value = null
        lastSlot = null
    }

    /** Threshold helpers kept here so the numbers live in one place. */
    fun slopPx(): Float = with(density) { SELECTION_TOUCH_SLOP_DP.dp.toPx() }
}
