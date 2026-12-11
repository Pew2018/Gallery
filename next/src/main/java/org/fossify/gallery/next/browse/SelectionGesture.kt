package org.fossify.gallery.next.browse

/**
 * Gesture state for drag-to-select (D057).
 *
 * Long-press and drag compete with the grid's own scrolling, so the two are separated by time
 * first and distance second: nothing happens until the press has lasted [LONG_PRESS_MS] with
 * the finger nearly still, and only then does movement start painting. Before that moment every
 * move belongs to the scroller, which is why scrolling still feels untouched.
 */
enum class SelectionGesture {
    Idle,

    /** Long press landed; the mode is decided by the first item, which may still be a tap. */
    Armed,

    /** Painting an additive run. */
    Adding,

    /** Painting a subtractive run: started on an already-selected item. */
    Removing,
}

/** Geometry thresholds, in dp so they mean the same on every density. */
const val SELECTION_LONG_PRESS_MS = 500L
const val SELECTION_TOUCH_SLOP_DP = 8f
const val SELECTION_MODE_SLOP_DP = 24f
const val SELECTION_EDGE_SCROLL_DP = 56f

/**
 * What the current gesture mode does to an item.
 *
 * The rule is decided once, by the item the finger landed on: painting from an unselected item
 * adds, painting from a selected one removes. That keeps "drag to deselect part of a run" from
 * needing a second mode switch, and matches how tapping already works.
 */
fun modeFor(pressedSelected: Boolean): SelectionGesture =
    if (pressedSelected) SelectionGesture.Removing else SelectionGesture.Adding

/**
 * Whether a press has become a drag. Reaching the longer threshold is what flips an "armed"
 * press into a paint: below it the finger is probably just holding still on a thumbnail.
 */
fun dragPassedThreshold(
    totalDx: Float,
    totalDy: Float,
    modeSlopPx: Float,
): Boolean = (totalDx * totalDx + totalDy * totalDy) >= modeSlopPx * modeSlopPx

/**
 * Scroll speed for a finger [distanceFromEdgePx] inside the top or bottom strip.
 * Zero outside the strip, growing linearly to [maxPx] at the very edge so a long list can be
 * crossed without lifting the finger.
 */
fun edgeScrollStep(distanceFromEdgePx: Float, stripPx: Float, maxPx: Float): Float {
    if (stripPx <= 0f) return 0f
    if (distanceFromEdgePx >= stripPx) return 0f
    val ratio = (stripPx - distanceFromEdgePx.coerceAtLeast(0f)) / stripPx
    return (maxPx * ratio).coerceIn(0f, maxPx)
}

/**
 * Row/column of a pointer inside a grid of [columns] laid out from list slot [firstVisibleSlot].
 * Returns the slot index, which the page maps back to an item through its own flat order.
 */
fun slotAt(
    pointerY: Float,
    gridTop: Float,
    cellHeightPx: Float,
    rowsSpacingPx: Float,
    firstVisibleRow: Int,
    columns: Int,
    columnAtPointer: Int,
): Int {
    if (cellHeightPx <= 0f) return firstVisibleRow * columns + columnAtPointer
    val rowOffset = ((pointerY - gridTop) / (cellHeightPx + rowsSpacingPx)).toInt().coerceAtLeast(0)
    return (firstVisibleRow + rowOffset) * columns + columnAtPointer.coerceIn(0, columns - 1)
}
