package org.fossify.gallery.next.browse

import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.util.Random
import org.fossify.gallery.next.index.MediaItem
import org.fossify.gallery.next.index.MediaKind
import org.fossify.gallery.next.index.normalizeAbsolutePath
import org.fossify.gallery.next.media.extensionOf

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

enum class ContentGroupMode {
    None,
    ModifiedDay,
    ModifiedMonth,
    TakenDay,
    TakenMonth,
    Type,
    Extension,
    Folder,
    DirectSubfolder,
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

fun groupMediaItems(
    items: List<MediaItem>,
    mode: ContentGroupMode,
    folderKey: String,
    zoneId: ZoneId,
    showCount: Boolean,
    reverseGroups: Boolean,
): List<ContentGroup> {
    if (items.isEmpty()) return emptyList()
    if (mode == ContentGroupMode.None) {
        return listOf(ContentGroup(key = "", items = items))
    }
    val grouped = LinkedHashMap<String, MutableList<MediaItem>>()
    for (item in items) {
        val key = groupKey(item, mode, folderKey, zoneId)
        grouped.getOrPut(key) { mutableListOf() }.add(item)
    }
    var groups = grouped.map { (key, list) -> ContentGroup(key = key, items = list) }
    groups = when (mode) {
        ContentGroupMode.ModifiedDay,
        ContentGroupMode.ModifiedMonth,
        ContentGroupMode.TakenDay,
        ContentGroupMode.TakenMonth,
        -> groups.sortedBy { it.key }
        ContentGroupMode.Type -> groups.sortedBy { MediaKind.valueOf(it.key).ordinal }
        ContentGroupMode.Extension -> groups.sortedBy { it.key }
        ContentGroupMode.Folder,
        ContentGroupMode.DirectSubfolder,
        -> groups.sortedBy { it.key }
        ContentGroupMode.None -> groups
    }
    // Unknown / empty taken keys sort last for day/month taken modes.
    if (mode == ContentGroupMode.TakenDay || mode == ContentGroupMode.TakenMonth) {
        val known = groups.filter { it.key != UNKNOWN_TAKEN_KEY }
        val unknown = groups.filter { it.key == UNKNOWN_TAKEN_KEY }
        groups = known + unknown
    }
    if (reverseGroups) {
        groups = when (mode) {
            ContentGroupMode.TakenDay, ContentGroupMode.TakenMonth -> {
                val known = groups.filter { it.key != UNKNOWN_TAKEN_KEY }.reversed()
                val unknown = groups.filter { it.key == UNKNOWN_TAKEN_KEY }
                known + unknown
            }
            else -> groups.reversed()
        }
    }
    // showCount is a display concern; callers format titles. Kept in signature for API clarity.
    @Suppress("UNUSED_VARIABLE")
    val ignored = showCount
    return groups
}

const val UNKNOWN_TAKEN_KEY = "unknown"

fun groupKey(
    item: MediaItem,
    mode: ContentGroupMode,
    folderKey: String,
    zoneId: ZoneId,
): String = when (mode) {
    ContentGroupMode.None -> ""
    ContentGroupMode.ModifiedDay -> dayKey(item.modifiedAt, zoneId)
    ContentGroupMode.ModifiedMonth -> monthKey(item.modifiedAt, zoneId)
    ContentGroupMode.TakenDay -> item.takenAt?.let { dayKey(it, zoneId) } ?: UNKNOWN_TAKEN_KEY
    ContentGroupMode.TakenMonth -> item.takenAt?.let { monthKey(it, zoneId) } ?: UNKNOWN_TAKEN_KEY
    ContentGroupMode.Type -> item.kind.name
    ContentGroupMode.Extension -> extensionOf(item.id).ifEmpty { "" }
    ContentGroupMode.Folder -> item.folderPath
    ContentGroupMode.DirectSubfolder -> directSubfolderKey(item.folderPath, folderKey)
}

fun dayKey(epochMs: Long, zoneId: ZoneId): String =
    LocalDate.ofInstant(Instant.ofEpochMilli(epochMs), zoneId).toString()

fun monthKey(epochMs: Long, zoneId: ZoneId): String =
    YearMonth.from(LocalDate.ofInstant(Instant.ofEpochMilli(epochMs), zoneId)).toString()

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
    groupMode: ContentGroupMode,
    reverseGroups: Boolean,
    showCount: Boolean,
    zoneId: ZoneId,
    recycleRoot: String? = null,
    hiddenPaths: Set<String> = emptySet(),
    scopedOverride: List<MediaItem>? = null,
): ContentBrowseResult {
    val scoped = scopedOverride
        ?: itemsForDestination(allItems, folderKey, recycleRoot, hiddenPaths)
    val filtered = filterByKinds(scoped, kinds)
    val sorted = sortMediaItems(filtered, sort, descending, randomSeed)
    val groups = groupMediaItems(sorted, groupMode, folderKey, zoneId, showCount, reverseGroups)
    val flat = groups.flatMap { it.items }
    return ContentBrowseResult(flatItems = flat, groups = groups)
}
