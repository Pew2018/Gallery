package org.fossify.gallery.next.browse

import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.util.Random
import org.fossify.gallery.next.index.MediaItem
import org.fossify.gallery.next.index.MediaKind
import org.fossify.gallery.next.index.normalizeAbsolutePath

/** Preference / navigation key for the "all media" destination. */
const val ALL_CONTENT_KEY = "__all__"

/**
 * Viewer-session key for an external VIEW / camera-review intent.
 * Not a folder path and not a content-grid destination.
 */
const val EXTERNAL_VIEW_KEY = "__external__"

enum class ContentSortMode {
    Name,
    NameNumeric,
    Path,
    PathNumeric,
    Size,
    DateModified,
    DateTaken,
    Random,
}

/** How a time-sorted list is split for display. The timestamp comes from the sort. */
enum class ContentGroupGranularity {
    None,
    Day,
    Month,
    Year,
}

fun contentSortAllowsGrouping(sort: ContentSortMode): Boolean = when (sort) {
    ContentSortMode.DateModified,
    ContentSortMode.DateTaken,
    -> true
    else -> false
}

/** Saved granularity is a display choice. Non-time sorts stay one flat list. */
fun effectiveGroupGranularity(
    sort: ContentSortMode,
    saved: ContentGroupGranularity,
): ContentGroupGranularity =
    if (contentSortAllowsGrouping(sort)) saved else ContentGroupGranularity.None

/**
 * Current names plus the previous combined modes.
 * A missing value stays [ContentGroupGranularity.None]. Explicit day, month, and year
 * names are kept, including the old ModifiedDay and TakenDay tokens.
 */
fun parseContentGroupGranularity(raw: String?): ContentGroupGranularity = when (raw) {
    null -> ContentGroupGranularity.None
    "Day", "ModifiedDay", "TakenDay" -> ContentGroupGranularity.Day
    "Month", "ModifiedMonth", "TakenMonth" -> ContentGroupGranularity.Month
    "Year" -> ContentGroupGranularity.Year
    "None", "Type", "Extension", "Folder", "DirectSubfolder" -> ContentGroupGranularity.None
    else -> ContentGroupGranularity.None
}

data class ContentGroup(
    val key: String,
    val items: List<MediaItem>,
)

data class ContentBrowseResult(
    /** Flattened item order after filter + sort + group (no headers). */
    val flatItems: List<MediaItem>,
    val groups: List<ContentGroup>,
)

fun itemsForDestination(
    allItems: List<MediaItem>,
    folderKey: String,
    recycleRoot: String? = null,
    hiddenPaths: Set<String> = emptySet(),
): List<MediaItem> {
    val recycle = recycleRoot?.let { normalizeAbsolutePath(it) }
    fun notHidden(item: MediaItem): Boolean {
        return !isPathHidden(item.id, hiddenPaths) && !isPathHidden(item.folderPath, hiddenPaths)
    }
    if (folderKey == ALL_CONTENT_KEY) {
        return allItems.filter { item ->
            val underRecycle = recycle != null &&
                org.fossify.gallery.next.files.isUnderRecycle(item.id, recycle)
            !underRecycle && notHidden(item)
        }
    }
    val path = normalizeAbsolutePath(folderKey)
    if (recycle != null && path == recycle) {
        return allItems.filter {
            org.fossify.gallery.next.files.isUnderRecycle(it.id, recycle)
        }
    }
    return allItems.filter { it.folderPath == path && notHidden(it) }
}

fun filterByKinds(
    items: List<MediaItem>,
    kinds: Set<MediaKind>,
): List<MediaItem> {
    if (kinds.isEmpty()) return items
    return items.filter { it.kind in kinds }
}

fun sortMediaItems(
    items: List<MediaItem>,
    sort: ContentSortMode,
    descending: Boolean,
    randomSeed: Long,
): List<MediaItem> {
    if (items.isEmpty()) return emptyList()
    return when (sort) {
        ContentSortMode.Random -> {
            val copy = items.toMutableList()
            copy.shuffle(Random(randomSeed))
            copy
        }
        ContentSortMode.DateTaken -> items.sortedWith(mediaDateTakenComparator(descending).thenBy { it.id })
        else -> {
            val base = mediaComparator(sort)
            val ordered = if (descending) base.reversed() else base
            items.sortedWith(ordered.thenBy { it.id })
        }
    }
}

fun mediaComparator(sort: ContentSortMode): Comparator<MediaItem> = when (sort) {
    ContentSortMode.Name -> compareBy { it.displayName }
    ContentSortMode.NameNumeric -> Comparator { a, b -> compareNatural(a.displayName, b.displayName) }
    ContentSortMode.Path -> compareBy { it.id }
    ContentSortMode.PathNumeric -> Comparator { a, b -> compareNatural(a.id, b.id) }
    ContentSortMode.Size -> compareBy { it.sizeBytes }
    ContentSortMode.DateModified -> compareBy { it.modifiedAt }
    ContentSortMode.DateTaken -> mediaDateTakenComparator(descending = false)
    ContentSortMode.Random -> compareBy { it.id }
}

fun mediaDateTakenComparator(descending: Boolean): Comparator<MediaItem> = Comparator { a, b ->
    val at = a.takenAt
    val bt = b.takenAt
    when {
        at == null && bt == null -> 0
        at == null -> 1
        bt == null -> -1
        descending -> bt.compareTo(at)
        else -> at.compareTo(bt)
    }
}

/**
 * Splits [items] in their existing order. Callers sort first.
 * Group order is that order: a descending time sort puts newer buckets first.
 * Items inside a bucket keep the sort order. This function does not sort.
 */
fun groupMediaItems(
    items: List<MediaItem>,
    granularity: ContentGroupGranularity,
    sort: ContentSortMode,
    zoneId: ZoneId,
): List<ContentGroup> {
    if (items.isEmpty()) return emptyList()
    val effective = effectiveGroupGranularity(sort, granularity)
    if (effective == ContentGroupGranularity.None) {
        return listOf(ContentGroup(key = "", items = items))
    }
    val groups = ArrayList<ContentGroup>()
    var key: String? = null
    val bucket = ArrayList<MediaItem>()
    fun flush() {
        val current = key ?: return
        groups += ContentGroup(key = current, items = bucket.toList())
        bucket.clear()
    }
    for (item in items) {
        val next = timeGroupKey(item, effective, sort, zoneId)
        if (key != next) {
            flush()
            key = next
        }
        bucket += item
    }
    flush()
    return groups
}

const val UNKNOWN_TAKEN_KEY = "unknown"

fun timeGroupKey(
    item: MediaItem,
    granularity: ContentGroupGranularity,
    sort: ContentSortMode,
    zoneId: ZoneId,
): String {
    if (sort == ContentSortMode.DateTaken) {
        val taken = item.takenAt ?: return UNKNOWN_TAKEN_KEY
        return bucketKey(taken, granularity, zoneId)
    }
    return bucketKey(item.modifiedAt, granularity, zoneId)
}

private fun bucketKey(
    epochMs: Long,
    granularity: ContentGroupGranularity,
    zoneId: ZoneId,
): String = when (granularity) {
    ContentGroupGranularity.Day -> dayKey(epochMs, zoneId)
    ContentGroupGranularity.Month -> monthKey(epochMs, zoneId)
    ContentGroupGranularity.Year -> yearKey(epochMs, zoneId)
    ContentGroupGranularity.None -> ""
}

fun dayKey(epochMs: Long, zoneId: ZoneId): String =
    LocalDate.ofInstant(Instant.ofEpochMilli(epochMs), zoneId).toString()

fun monthKey(epochMs: Long, zoneId: ZoneId): String =
    YearMonth.from(LocalDate.ofInstant(Instant.ofEpochMilli(epochMs), zoneId)).toString()

fun yearKey(epochMs: Long, zoneId: ZoneId): String =
    LocalDate.ofInstant(Instant.ofEpochMilli(epochMs), zoneId).year.toString()

/**
 * Direct-child bucket under [folderKey].
 * - Opening a real folder: same path → that path; deeper paths → first segment under the folder.
 * - [ALL_CONTENT_KEY]: volume-root first level (`/storage/.../0/DCIM/...` → `.../0/DCIM`),
 *   otherwise first two segments (`/sdcard/Pictures/Trip` → `/sdcard/Pictures`).
 * - Other synthetic keys (favorites, photo configs, search, external view): the item's own folder path.
 */
fun directSubfolderKey(folderPath: String, folderKey: String): String {
    val path = normalizeAbsolutePath(folderPath)
    if (isSyntheticContentKey(folderKey)) {
        return if (folderKey == ALL_CONTENT_KEY) {
            allContentDirectSubfolder(path)
        } else {
            path
        }
    }
    val base = normalizeAbsolutePath(folderKey)
    if (path == base) return base
    if (!path.startsWith("$base/")) return path
    val rest = path.removePrefix("$base/")
    val child = rest.substringBefore('/')
    return "$base/$child"
}

fun allContentDirectSubfolder(path: String): String {
    val normalized = normalizeAbsolutePath(path)
    if (normalized.startsWith("/storage/")) {
        // /storage/<vol>/<rest...> → keep through first segment after volume root.
        // /storage/emulated/0/DCIM/Camera → /storage/emulated/0/DCIM
        val parts = normalized.split('/').filter { it.isNotEmpty() }
        // storage, emulated, 0, DCIM, ...
        return if (parts.size >= 4) {
            "/" + parts.take(4).joinToString("/")
        } else {
            normalized
        }
    }
    val parts = normalized.split('/').filter { it.isNotEmpty() }
    return if (parts.size >= 2) {
        "/" + parts.take(2).joinToString("/")
    } else {
        normalized
    }
}

fun browseContent(
    allItems: List<MediaItem>,
    folderKey: String,
    kinds: Set<MediaKind>,
    sort: ContentSortMode,
    descending: Boolean,
    randomSeed: Long,
    groupGranularity: ContentGroupGranularity,
    showCount: Boolean,
    zoneId: ZoneId,
    recycleRoot: String? = null,
    hiddenPaths: Set<String> = emptySet(),
    scopedOverride: List<MediaItem>? = null,
    nameQuery: String = "",
): ContentBrowseResult {
    // showCount is painted on the header. The partition itself does not use it.
    @Suppress("UNUSED_VARIABLE")
    val headerShowsCount = showCount
    val scoped = scopedOverride
        ?: itemsForDestination(allItems, folderKey, recycleRoot, hiddenPaths)
    val named = if (nameQuery.isBlank()) scoped else searchMedia(scoped, nameQuery)
    val filtered = filterByKinds(named, kinds)
    val sorted = sortMediaItems(filtered, sort, descending, randomSeed)
    val groups = groupMediaItems(sorted, groupGranularity, sort, zoneId)
    return ContentBrowseResult(flatItems = sorted, groups = groups)
}
