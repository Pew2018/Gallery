package org.fossify.gallery.next.browse

/**
 * What a selection currently contains. Media and album pages share one model: the host
 * only ever has one page selected at a time, so a single sealed state is enough and the
 * grid does not need to know which page it is on.
 */
enum class SelectionScope { Media, Folder }

/**
 * A multi-selection on one page. [ids] are normalised absolute paths, the same key the
 * index and every [org.fossify.gallery.next.files.MediaChange] use.
 *
 * [anchor] is where a run of consecutive selection starts. It is what makes a drag
 * paint additive: after a drag ends the anchor moves to the last item the finger touched,
 * so a second drag elsewhere starts a new run instead of jumping back to the first one.
 *
 * The collection is an immutable copy on purpose. The grid compares the selection by
 * identity when deciding whether a cell needs to recompose, and a mutating builder would
 * make every cell look unchanged.
 */
data class SelectionState(
    val scope: SelectionScope,
    val ids: Set<String> = emptySet(),
    val anchor: String? = null,
) {
    val selecting: Boolean get() = ids.isNotEmpty()

    val size: Int get() = ids.size

    fun contains(id: String): Boolean = id in ids

    fun without(id: String): SelectionState = copy(
        ids = ids - id,
        anchor = if (anchor == id) null else anchor,
    )

    fun withArrowhead(id: String): SelectionState = copy(ids = ids + id, anchor = id)
}

/** An empty selection on [scope]; the page is browsing, not selecting. */
fun noSelection(scope: SelectionScope): SelectionState = SelectionState(scope)

/**
 * Toggles one item and moves the anchor onto it. This is what a tap does while selecting,
 * and it is also the first half of a two-tap run: the anchor is what a later drag extends.
 */
fun SelectionState.toggle(id: String): SelectionState =
    if (id in ids) {
        copy(ids = ids - id, anchor = id)
    } else {
        copy(ids = ids + id, anchor = id)
    }

/** Index of [id] in [ordered], or -1 when the item is no longer on the page. */
fun indexInOrder(ordered: List<String>, id: String): Int = ordered.indexOf(id)

/**
 * The inclusive run between two positions in the current display order. Reversed runs are
 * normalised, and an unknown endpoint yields an empty list rather than a bogus range: the
 * list can be re-sorted or filtered between the two touches.
 */
fun runBetween(ordered: List<String>, fromId: String, toId: String): List<String> {
    val from = indexInOrder(ordered, fromId)
    val to = indexInOrder(ordered, toId)
    if (from < 0 || to < 0) return emptyList()
    val low = minOf(from, to)
    val high = maxOf(from, to)
    return ordered.subList(low, high + 1)
}

/**
 * Paint step. [gestureStartIds] is the selection when the gesture began; the run between
 * [anchorId] and [targetId] is then forced to [select] without disturbing anything the
 * gesture has not touched yet.
 *
 * Recomputing from the gesture start on every move (instead of only adding) is what makes
 * dragging back over a run *deselect* it: a plain union can only ever grow.
 */
fun paintRun(
    gestureStartIds: Set<String>,
    ordered: List<String>,
    anchorId: String,
    targetId: String,
    select: Boolean,
): Set<String> {
    val run = runBetween(ordered, anchorId, targetId)
    if (run.isEmpty()) return gestureStartIds
    val next = LinkedHashSet(gestureStartIds)
    if (select) next.addAll(run) else next.removeAll(run.toSet())
    return next
}

/** Drops ids that are no longer in [existing] (deleted, moved, filtered away). */
fun pruneSelection(ids: Set<String>, existing: Set<String>): Set<String> {
    if (ids.isEmpty()) return ids
    val kept = ids.filterTo(LinkedHashSet(ids.size)) { it in existing }
    return if (kept.size == ids.size) ids else kept
}

/** Selects everything on the page. Used by "select all" on the visible order only. */
fun selectAll(ordered: List<String>): Set<String> = LinkedHashSet(ordered)

/**
 * Selection summary rendered by the top bar. [images]/[videos]/[folders] are counted from
 * the items the caller resolved out of the snapshot, so an id that vanished from the index
 * simply stops contributing instead of throwing.
 */
data class SelectionSummary(
    val images: Int = 0,
    val videos: Int = 0,
    val folders: Int = 0,
    val totalBytes: Long = 0L,
    val unsupportedStills: Int = 0,
) {
    val total: Int get() = images + videos + folders
    val empty: Boolean get() = total == 0
}

/**
 * Header tap: select the whole group, or clear it when it was already fully selected.
 * Pure so the rule is the same for a date group and for any future grouping.
 */
fun groupSelectionTarget(ids: List<String>, selectedIds: Set<String>): Set<String> =
    if (ids.isEmpty()) {
        selectedIds
    } else if (ids.all { it in selectedIds }) {
        selectedIds - ids.toSet()
    } else {
        selectedIds + ids
    }
