package org.fossify.gallery.next.browse

import kotlin.math.abs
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
 * How far a thumbnail is from the window centre before the grid has to move it.
 *
 * One pixel: below that the scroll would be invisible anyway, and asking for it would
 * cost a hand-off on every close (D067).
 */
const val CENTER_DEADBAND_PX = 1f

/**
 * Scroll distance, in px, that puts [itemCenterY] on [targetCenterY].
 *
 * Positive scrolls the item upward, which is what [androidx.compose.foundation.gestures.scrollBy]
 * expects. Zero inside [deadbandPx]: the caller then leaves the grid completely alone, so
 * a photo that is already in place never jogs the list.
 */
fun centeringShiftPx(
    itemCenterY: Float,
    targetCenterY: Float,
    deadbandPx: Float = CENTER_DEADBAND_PX,
): Float {
    val shift = itemCenterY - targetCenterY
    return if (abs(shift) <= deadbandPx) 0f else shift
}

/**
 * How much of a lazy item's main axis lies inside the viewport.
 *
 * [itemStart] and [itemSize] are in the same space as [viewportStart] and [viewportEnd]
 * (`layoutInfo` offset and the viewport offsets). 1 means the item is fully on screen,
 * 0 means it misses the viewport. Callers compare the result with the flight's
 * in-place threshold and leave the list alone when the cell is already visible enough
 * to land on.
 */
fun verticalVisibleFraction(
    itemStart: Float,
    itemSize: Float,
    viewportStart: Float,
    viewportEnd: Float,
): Float {
    if (itemSize <= 0f || viewportEnd <= viewportStart) return 0f
    val start = if (itemStart > viewportStart) itemStart else viewportStart
    val itemEnd = itemStart + itemSize
    val end = if (itemEnd < viewportEnd) itemEnd else viewportEnd
    return ((end - start).coerceAtLeast(0f) / itemSize).coerceIn(0f, 1f)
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
 * Travel available to the thumb, in px: the track minus the thumb itself.
 *
 * Never zero, so a drag mapping cannot divide by it on a track that is all thumb.
 */
fun scrubThumbTravel(trackPx: Float, thumbPx: Float): Float =
    (trackPx - thumbPx).coerceAtLeast(1f)

/**
 * Thumb position, as a fraction of its travel, for a drag that started [grabOffsetPx] into
 * the thumb.
 *
 * Relative on purpose: mapping the raw pointer position put the content wherever the finger
 * happened to be, so grabbing the middle of the thumb jumped the whole album (D074).
 */
fun scrubFractionForDrag(pointerY: Float, grabOffsetPx: Float, travelPx: Float): Float {
    if (travelPx <= 0f || travelPx.isNaN()) return 0f
    val raw = (pointerY - grabOffsetPx) / travelPx
    return if (raw.isNaN()) 0f else raw.coerceIn(0f, 1f)
}

/**
 * True when [pointerY] is on the thumb, or within [bandPx] of it.
 *
 * The only place a drag may start: the track does not jump anywhere (there is no
 * tap-to-position), so a press elsewhere belongs to the grid underneath.
 */
fun isInScrubGrabBand(pointerY: Float, thumbTopPx: Float, thumbPx: Float, bandPx: Float): Boolean =
    pointerY >= thumbTopPx - bandPx && pointerY <= thumbTopPx + thumbPx + bandPx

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

/**
 * Vertical slice of the scrub hit canvas that must stay out of the system back gesture.
 *
 * [topPx] and [heightPx] are in the canvas's local pixels. A zero height means "exclude nothing".
 */
data class ScrubExclusion(val topPx: Float, val heightPx: Float)

/**
 * Exclusion around the scrub thumb, capped so the system will actually honour it.
 *
 * Each vertical edge only keeps about 200dp of exclusion; anything taller is dropped
 * for the whole edge, which is why this is not the full track. The rect is the thumb
 * plus [grabBandPx] on either side — the same band a press may grab — and when that
 * is taller than [maxHeightPx] it keeps the middle of the thumb. The press has to
 * already sit inside this rect: the system decides at the down, not during the drag.
 */
fun scrubExclusion(
    trackPx: Float,
    thumbTopFraction: Float,
    thumbLengthFraction: Float,
    minThumbPx: Float,
    grabBandPx: Float,
    maxHeightPx: Float,
): ScrubExclusion {
    if (trackPx <= 0f || maxHeightPx <= 0f || trackPx.isNaN() || maxHeightPx.isNaN()) {
        return ScrubExclusion(0f, 0f)
    }
    val length = if (thumbLengthFraction.isNaN()) 0f else thumbLengthFraction.coerceIn(0f, 1f)
    val topFraction = if (thumbTopFraction.isNaN()) 0f else thumbTopFraction.coerceIn(0f, 1f)
    val minThumb = minThumbPx.coerceAtLeast(0f).coerceAtMost(trackPx)
    val thumbHeight = (trackPx * length).coerceIn(minThumb, trackPx)
    val thumbTop = (trackPx * topFraction).coerceIn(0f, (trackPx - thumbHeight).coerceAtLeast(0f))
    val band = grabBandPx.coerceAtLeast(0f)
    val rawTop = (thumbTop - band).coerceAtLeast(0f)
    val rawBottom = (thumbTop + thumbHeight + band).coerceAtMost(trackPx)
    val rawHeight = (rawBottom - rawTop).coerceAtLeast(0f)
    val cap = maxHeightPx.coerceAtMost(trackPx)
    if (rawHeight <= cap) return ScrubExclusion(rawTop, rawHeight)
    val center = thumbTop + thumbHeight / 2f
    val top = (center - cap / 2f).coerceIn(0f, (trackPx - cap).coerceAtLeast(0f))
    return ScrubExclusion(top, cap)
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
 * Lazy slot for an item in flat media order, or null when the index is past the end.
 *
 * The other half of [flatIndexForSlot]: a group header occupies a slot but carries no
 * media, so scrolling to a flat index without this conversion lands one row off for
 * every header above the target. This is what the close reveal scrolls to (D066).
 */
fun slotOfFlatIndex(groups: List<GroupSpan>, showHeaders: Boolean, flatIndex: Int): Int? {
    if (flatIndex < 0) return null
    var slot = 0
    var flat = 0
    for (group in groups) {
        val header = if (showHeaders && group.key.isNotEmpty()) 1 else 0
        val count = group.count.coerceAtLeast(0)
        if (flatIndex < flat + count) return slot + header + (flatIndex - flat)
        slot += header + count
        flat += count
    }
    return null
}
