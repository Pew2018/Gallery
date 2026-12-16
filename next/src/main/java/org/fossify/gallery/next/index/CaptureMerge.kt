package org.fossify.gallery.next.index

/**
 * A MediaStore row shown before the full scan that can confirm it has published.
 * [dismissibleByGeneration] is the first scan generation whose result may drop this
 * row when the path is still absent. A scan that started before the row was seen
 * must not drop it.
 */
data class CapturedMedia(
    val item: MediaItem,
    val dismissibleByGeneration: Long,
)

data class CaptureMerge(
    val display: IndexSnapshot,
    val remaining: List<CapturedMedia>,
)

/**
 * True when [id] is one of [excludedPrefixes] or a file inside one.
 * Prefixes that are not absolute paths are ignored.
 */
fun isExcludedMediaPath(id: String, excludedPrefixes: List<String>): Boolean {
    if (excludedPrefixes.isEmpty()) return false
    for (raw in excludedPrefixes) {
        val prefix = runCatching { normalizeAbsolutePath(raw) }.getOrNull() ?: continue
        if (id == prefix || id.startsWith("$prefix/")) return true
    }
    return false
}

/**
 * Overlays [captured] onto [base] for display.
 *
 * Paths already in [base] keep the base row. When [scanGeneration] is set, captured
 * rows whose [CapturedMedia.dismissibleByGeneration] has been reached and that are
 * still missing from [base] are dropped. A null [scanGeneration] only removes rows
 * that the base already has or that fall under [excludedPrefixes].
 *
 * The returned snapshot keeps [base]'s generation, access, and scanned time.
 * Folder rows are recomputed only when at least one captured row remains.
 */
fun mergeCaptured(
    base: IndexSnapshot,
    captured: List<CapturedMedia>,
    excludedPrefixes: List<String>,
    scanGeneration: Long?,
): CaptureMerge {
    if (captured.isEmpty()) return CaptureMerge(base, emptyList())
    val baseIds = HashSet<String>(base.items.size)
    for (item in base.items) baseIds.add(item.id)
    val remaining = ArrayList<CapturedMedia>(captured.size)
    for (row in captured) {
        val id = row.item.id
        if (isExcludedMediaPath(id, excludedPrefixes)) continue
        if (id in baseIds) continue
        if (scanGeneration != null && row.dismissibleByGeneration <= scanGeneration) continue
        remaining.add(row)
    }
    if (remaining.isEmpty()) return CaptureMerge(base, emptyList())
    val items = ArrayList<MediaItem>(base.items.size + remaining.size)
    items.addAll(base.items)
    for (row in remaining) items.add(row.item)
    return CaptureMerge(
        display = base.copy(folders = aggregateFolders(items), items = items),
        remaining = remaining,
    )
}
