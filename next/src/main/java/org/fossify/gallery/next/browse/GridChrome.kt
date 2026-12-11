package org.fossify.gallery.next.browse

import kotlin.math.roundToInt

fun isDateGroupMode(mode: ContentGroupGranularity): Boolean =
    mode != ContentGroupGranularity.None

data class GroupSpan(
    val key: String,
    val count: Int,
)

data class LazyGroupSlot(
    val groupIndex: Int,
    val groupKey: String,
)

/** Lazy list order: optional full-width header, then one slot per media item. */
fun lazySlots(groups: List<GroupSpan>, showHeaders: Boolean): List<LazyGroupSlot> {
    val slots = ArrayList<LazyGroupSlot>()
    groups.forEachIndexed { index, group ->
        if (showHeaders && group.key.isNotEmpty()) {
            slots += LazyGroupSlot(index, group.key)
        }
        repeat(group.count.coerceAtLeast(0)) {
            slots += LazyGroupSlot(index, group.key)
        }
    }
    return slots
}

fun dateKeyForFirstVisible(slots: List<LazyGroupSlot>, firstVisibleIndex: Int): String? {
    if (slots.isEmpty()) return null
    val index = firstVisibleIndex.coerceIn(0, slots.lastIndex)
    for (cursor in index downTo 0) {
        val key = slots[cursor].groupKey
        if (key.isNotEmpty()) return key
    }
    return null
}

/**
 * Whether [itemStartPx]..+[itemSizePx] already sits inside the viewport.
 * Partial visibility counts as on-screen: the close flight can land on the
 * composed cell, so the grid must not scroll it toward the center again.
 */
fun revealItemOnScreen(
    itemStartPx: Int,
    itemSizePx: Int,
    viewportSizePx: Int,
): Boolean {
    if (itemSizePx <= 0 || viewportSizePx <= 0) return false
    return itemStartPx < viewportSizePx && itemStartPx + itemSizePx > 0
}

/**
 * Scroll delta, in px, that moves an item toward the viewport center.
 * Positive scrolls the item upward. The delta is clamped to the remaining
 * scroll range, so a target near the start or end is only brought on screen
 * and is not pulled into the center past the content edge.
 * [itemStartPx] is relative to the viewport start.
 *
 * Callers must skip this when [revealItemOnScreen] is already true so an
 * on-screen thumbnail is not recentered after the viewer closes.
 */
fun revealCenterDelta(
    itemStartPx: Int,
    itemSizePx: Int,
    viewportSizePx: Int,
    maxScrollBackwardPx: Int,
    maxScrollForwardPx: Int,
): Int {
    if (itemSizePx <= 0 || viewportSizePx <= 0) return 0
    val desired = (itemStartPx + itemSizePx / 2) - viewportSizePx / 2
    return desired.coerceIn(
        -maxScrollBackwardPx.coerceAtLeast(0),
        maxScrollForwardPx.coerceAtLeast(0),
    )
}

/**
 * First lazy slot for a scrub position, in the *scrollable* range: 0 lands at
 * the top, 1 lands with the last screenful at the bottom. Mapping the fraction
 * straight onto an item index (the old behaviour) put the last item at the top
 * of the viewport, so the end of the album was unreachable by dragging.
 */
fun scrubTargetIndex(
    fraction: Float,
    totalSlotCount: Int,
    visibleSlotCount: Int,
): Int {
    val travel = (totalSlotCount - visibleSlotCount).coerceAtLeast(0)
    if (travel == 0) return 0
    val clamped = if (fraction.isNaN()) 0f else fraction.coerceIn(0f, 1f)
    return (clamped * travel).roundToInt().coerceIn(0, travel)
}

/** Scroll indicator geometry: [top] and [length] are fractions of the track. */
data class ScrubWindow(val top: Float, val length: Float) {
    companion object {
        val Full = ScrubWindow(0f, 1f)
    }
}

/** Shortest thumb, so a huge album still shows a grabbable handle. */
const val MIN_SCRUB_THUMB_FRACTION = 0.06f

/**
 * Thumb geometry for the given lazy window. Uses slot counts only, so it never
 * needs per-item pixel heights: visible slots over total slots is the thumb
 * length, and the first visible slot over the remaining travel is its position.
 */
fun scrubWindow(
    firstVisibleIndex: Int,
    visibleSlotCount: Int,
    totalSlotCount: Int,
): ScrubWindow {
    if (totalSlotCount <= 0 || visibleSlotCount <= 0) return ScrubWindow.Full
    if (visibleSlotCount >= totalSlotCount) return ScrubWindow.Full
    val length = (visibleSlotCount.toFloat() / totalSlotCount)
        .coerceIn(MIN_SCRUB_THUMB_FRACTION, 1f)
    val travel = (totalSlotCount - visibleSlotCount).coerceAtLeast(1)
    val top = (firstVisibleIndex.toFloat() / travel).coerceIn(0f, 1f) * (1f - length)
    return ScrubWindow(top = top, length = length)
}

/**
 * Index in flat media order for a lazy slot, or null when the slot is a group
 * header or past the end. Headers occupy a slot but carry no media item.
 */
fun flatIndexForSlot(groups: List<GroupSpan>, showHeaders: Boolean, slot: Int): Int? {
    if (slot < 0) return null
    var lazy = 0
    var flat = 0
    for (group in groups) {
        if (showHeaders && group.key.isNotEmpty()) {
            if (slot == lazy) return null
            lazy += 1
        }
        val count = group.count.coerceAtLeast(0)
        if (slot < lazy + count) return flat + (slot - lazy)
        lazy += count
        flat += count
    }
    return null
}

/** How many items to warm around a scrub landing. About four rows. */
fun scrubPrefetchLimit(columns: Int, rows: Int = 4): Int =
    (columns.coerceAtLeast(1) * rows.coerceAtLeast(1)).coerceAtLeast(1)

/** Pinch-out (zoom > 1) means fewer, larger cells. Result stays inside [min]..[max]. */
fun columnsForPinch(startColumns: Int, zoom: Float, min: Int = 2, max: Int = 6): Int {
    val start = startColumns.coerceIn(min, max)
    if (!zoom.isFinite() || zoom <= 0f) return start
    return (start / zoom).roundToInt().coerceIn(min, max)
}

/**
 * Index of [groupIndex]/[itemIndex] in the lazy list, i.e. how many slots come before it.
 * The inverse of [flatIndexForSlot], used to map a painted set back to cells for the outline.
 */
fun lazySlotOf(
    groups: List<GroupSpan>,
    showHeaders: Boolean,
    groupIndex: Int,
    itemIndex: Int,
): Int {
    var slot = 0
    for (index in 0 until groupIndex.coerceAtMost(groups.size)) {
        val group = groups[index]
        if (showHeaders && group.key.isNotEmpty()) slot += 1
        slot += group.count.coerceAtLeast(0)
    }
    val current = groups.getOrNull(groupIndex)
    if (current != null && showHeaders && current.key.isNotEmpty()) slot += 1
    return slot + itemIndex.coerceAtLeast(0)
}
