package org.fossify.gallery.next.browse

import kotlin.math.roundToInt

fun isDateGroupMode(mode: ContentGroupMode): Boolean = when (mode) {
    ContentGroupMode.ModifiedDay,
    ContentGroupMode.ModifiedMonth,
    ContentGroupMode.TakenDay,
    ContentGroupMode.TakenMonth,
    -> true
    else -> false
}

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

fun groupIndexForScrub(fraction: Float, groupCount: Int): Int {
    if (groupCount <= 0) return 0
    if (groupCount == 1) return 0
    val clamped = if (fraction.isNaN()) 0f else fraction.coerceIn(0f, 1f)
    return (clamped * (groupCount - 1)).roundToInt().coerceIn(0, groupCount - 1)
}

/** Pinch-out (zoom > 1) means fewer, larger cells. Result stays inside [min]..[max]. */
fun columnsForPinch(startColumns: Int, zoom: Float, min: Int = 2, max: Int = 6): Int {
    val start = startColumns.coerceIn(min, max)
    if (!zoom.isFinite() || zoom <= 0f) return start
    return (start / zoom).roundToInt().coerceIn(min, max)
}
