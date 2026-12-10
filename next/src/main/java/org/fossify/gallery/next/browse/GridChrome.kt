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

fun lazyIndexForGroup(groups: List<GroupSpan>, groupIndex: Int, showHeaders: Boolean): Int {
    if (groups.isEmpty()) return 0
    val target = groupIndex.coerceIn(0, groups.lastIndex)
    var index = 0
    for (cursor in 0 until target) {
        val group = groups[cursor]
        if (showHeaders && group.key.isNotEmpty()) index += 1
        index += group.count.coerceAtLeast(0)
    }
    return index
}

/**
 * Lazy index of the media at [flatIndex] in group order (headers skipped in the flat count).
 * Returns null when [flatIndex] is outside the media items.
 */
fun lazyIndexForFlatMedia(
    groups: List<GroupSpan>,
    showHeaders: Boolean,
    flatIndex: Int,
): Int? {
    if (flatIndex < 0) return null
    var seen = 0
    var lazy = 0
    for (group in groups) {
        if (showHeaders && group.key.isNotEmpty()) lazy += 1
        val count = group.count.coerceAtLeast(0)
        if (flatIndex < seen + count) return lazy + (flatIndex - seen)
        seen += count
        lazy += count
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

fun groupIndexForScrub(fraction: Float, groupCount: Int): Int {
    if (groupCount <= 0) return 0
    if (groupCount == 1) return 0
    val clamped = if (fraction.isNaN()) 0f else fraction.coerceIn(0f, 1f)
    return (clamped * (groupCount - 1)).roundToInt().coerceIn(0, groupCount - 1)
}

/**
 * Flat media index for a scrub position. [itemCount] is media items, not lazy
 * slots. Zero or one item always lands on 0.
 */
fun flatIndexForScrub(fraction: Float, itemCount: Int): Int {
    if (itemCount <= 0) return 0
    if (itemCount == 1) return 0
    val clamped = if (fraction.isNaN()) 0f else fraction.coerceIn(0f, 1f)
    return (clamped * (itemCount - 1)).roundToInt().coerceIn(0, itemCount - 1)
}

/**
 * Group scale only when date grouping produced more than one stop.
 * One group, or no grouping, jumps by item instead.
 */
fun scrubUsesGroupScale(dateGrouped: Boolean, groupCount: Int): Boolean =
    dateGrouped && groupCount > 1

/** How many items to warm around a scrub landing. About four rows. */
fun scrubPrefetchLimit(columns: Int, rows: Int = 4): Int =
    (columns.coerceAtLeast(1) * rows.coerceAtLeast(1)).coerceAtLeast(1)

/** Pinch-out (zoom > 1) means fewer, larger cells. Result stays inside [min]..[max]. */
fun columnsForPinch(startColumns: Int, zoom: Float, min: Int = 2, max: Int = 6): Int {
    val start = startColumns.coerceIn(min, max)
    if (!zoom.isFinite() || zoom <= 0f) return start
    return (start / zoom).roundToInt().coerceIn(min, max)
}
