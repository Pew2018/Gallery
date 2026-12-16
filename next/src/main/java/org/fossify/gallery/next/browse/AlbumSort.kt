package org.fossify.gallery.next.browse

import org.fossify.gallery.next.index.IndexSnapshot
import org.fossify.gallery.next.index.MediaKind
import org.fossify.gallery.next.userdata.FolderUserRecord
import java.util.Random
import kotlin.math.sign

enum class AlbumLayout { Grid, List }

enum class AlbumSortMode {
    Name,
    NameNumeric,
    Path,
    PathNumeric,
    Size,
    DateModified,
    DateTaken,
    Count,
    Random,
    Custom,
}

data class PresentedAlbum(
    val path: String,
    val name: String,
    val count: Int,
    val coverPath: String?,
    val modifiedAt: Long,
    val sizeBytes: Long,
    val takenAt: Long?,
    val pinned: Boolean,
    val customOrder: Int?,
    /** MediaStore id of [coverPath], so the cover can use the system thumbnail. */
    val coverMediaStoreId: Long? = null,
    val coverIsVideo: Boolean = false,
)

fun presentAlbums(
    snapshot: IndexSnapshot,
    records: Map<String, FolderUserRecord>,
    sort: AlbumSortMode,
    descending: Boolean,
    randomSeed: Long,
    hiddenPaths: Set<String> = emptySet(),
    recycleRoot: String? = null,
    recycleLabel: String = "",
): List<PresentedAlbum> {
    val recycle = recycleRoot?.let { org.fossify.gallery.next.index.normalizeAbsolutePath(it) }
    val visibleItems = snapshot.items.filter { item ->
        val underRecycle = recycle != null &&
            org.fossify.gallery.next.files.isUnderRecycle(item.id, recycle)
        if (underRecycle) return@filter false
        !isPathHidden(item.id, hiddenPaths) && !isPathHidden(item.folderPath, hiddenPaths)
    }
    val sizeByFolder = HashMap<String, Long>()
    val takenByFolder = HashMap<String, Long?>()
    for (item in visibleItems) {
        sizeByFolder[item.folderPath] = (sizeByFolder[item.folderPath] ?: 0L) + item.sizeBytes
        val existing = takenByFolder[item.folderPath]
        val taken = item.takenAt
        if (taken != null && (existing == null || taken > existing)) {
            takenByFolder[item.folderPath] = taken
        } else if (existing == null) {
            takenByFolder[item.folderPath] = null
        }
    }

    val visibleFolders = org.fossify.gallery.next.index.aggregateFolders(visibleItems)
    val coverByPath = HashMap<String, org.fossify.gallery.next.index.MediaItem>(visibleItems.size)
    for (item in visibleItems) coverByPath[item.id] = item
    val presented = visibleFolders.mapNotNull { folder ->
        if (recycle != null && org.fossify.gallery.next.files.isUnderRecycle(folder.path, recycle)) {
            return@mapNotNull null
        }
        if (isPathHidden(folder.path, hiddenPaths)) return@mapNotNull null
        val record = records[folder.path] ?: FolderUserRecord()
        val cover = folder.coverPath?.let { coverByPath[it] }
        PresentedAlbum(
            path = folder.path,
            name = folder.name,
            count = folder.count,
            coverPath = folder.coverPath,
            modifiedAt = folder.modifiedAt,
            sizeBytes = sizeByFolder[folder.path] ?: 0L,
            takenAt = takenByFolder[folder.path],
            pinned = record.pinned,
            customOrder = record.customOrder,
            coverMediaStoreId = cover?.mediaStoreId,
            coverIsVideo = cover?.kind == MediaKind.Video,
        )
    }

    val sorted = sortAlbums(presented, sort, descending, randomSeed)
    if (recycle == null) return sorted
    val binItems = snapshot.items.filter {
        org.fossify.gallery.next.files.isUnderRecycle(it.id, recycle)
    }
    val binCoverItem = binItems.maxByOrNull { it.modifiedAt }
    val binAlbum = PresentedAlbum(
        path = recycle,
        name = recycleLabel,
        count = binItems.size,
        coverPath = binCoverItem?.id,
        modifiedAt = binCoverItem?.modifiedAt ?: 0L,
        sizeBytes = binItems.sumOf { it.sizeBytes },
        takenAt = binItems.mapNotNull { it.takenAt }.maxOrNull(),
        pinned = false,
        customOrder = null,
        coverMediaStoreId = binCoverItem?.mediaStoreId,
        coverIsVideo = binCoverItem?.kind == MediaKind.Video,
    )
    return sorted + binAlbum
}

fun isPathHidden(path: String, hiddenPaths: Set<String>): Boolean {
    if (hiddenPaths.isEmpty()) return false
    val normalized = org.fossify.gallery.next.index.normalizeAbsolutePath(path)
    if (normalized in hiddenPaths) return true
    return hiddenPaths.any { normalized == it || normalized.startsWith("$it/") }
}

fun sortAlbums(
    albums: List<PresentedAlbum>,
    sort: AlbumSortMode,
    descending: Boolean,
    randomSeed: Long,
): List<PresentedAlbum> {
    val pinned = albums.filter { it.pinned }
    val unpinned = albums.filterNot { it.pinned }
    return sortGroup(pinned, sort, descending, randomSeed) +
        sortGroup(unpinned, sort, descending, randomSeed xor 0x5A5A5A5A5A5A5A5AL)
}

private fun sortGroup(
    albums: List<PresentedAlbum>,
    sort: AlbumSortMode,
    descending: Boolean,
    randomSeed: Long,
): List<PresentedAlbum> {
    if (albums.isEmpty()) return emptyList()
    return when (sort) {
        AlbumSortMode.Random -> {
            val copy = albums.toMutableList()
            copy.shuffle(Random(randomSeed))
            copy
        }
        AlbumSortMode.DateTaken -> albums.sortedWith(dateTakenComparator(descending).thenBy { it.path })
        AlbumSortMode.Custom -> albums.sortedWith(customOrderComparator(descending).thenBy { it.path })
        else -> {
            val comparator = albumComparator(sort).let { base ->
                if (descending) base.reversed() else base
            }.thenBy { it.path }
            albums.sortedWith(comparator)
        }
    }
}

fun albumComparator(sort: AlbumSortMode): Comparator<PresentedAlbum> = when (sort) {
    AlbumSortMode.Name -> compareBy { it.name }
    AlbumSortMode.NameNumeric -> Comparator { a, b -> compareNatural(a.name, b.name) }
    AlbumSortMode.Path -> compareBy { it.path }
    AlbumSortMode.PathNumeric -> Comparator { a, b -> compareNatural(a.path, b.path) }
    AlbumSortMode.Size -> compareBy { it.sizeBytes }
    AlbumSortMode.DateModified -> compareBy { it.modifiedAt }
    AlbumSortMode.DateTaken -> dateTakenComparator(descending = false)
    AlbumSortMode.Count -> compareBy { it.count }
    AlbumSortMode.Custom -> customOrderComparator(descending = false)
    AlbumSortMode.Random -> compareBy { it.path }
}

/** Null takenAt always sorts last, regardless of [descending]. */
fun dateTakenComparator(descending: Boolean): Comparator<PresentedAlbum> = Comparator { a, b ->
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

/** Null customOrder always sorts last; among non-null, descending reverses order. */
fun customOrderComparator(descending: Boolean): Comparator<PresentedAlbum> = Comparator { a, b ->
    val ao = a.customOrder
    val bo = b.customOrder
    when {
        ao == null && bo == null -> 0
        ao == null -> 1
        bo == null -> -1
        descending -> bo.compareTo(ao)
        else -> ao.compareTo(bo)
    }
}

/**
 * Natural (numeric) compare: digit runs compared as integers, other chars by code point.
 * `img2` sorts before `img10`.
 */
fun compareNatural(left: String, right: String): Int {
    var i = 0
    var j = 0
    while (i < left.length && j < right.length) {
        val lc = left[i]
        val rc = right[j]
        if (lc.isDigit() && rc.isDigit()) {
            var iEnd = i
            while (iEnd < left.length && left[iEnd].isDigit()) iEnd++
            var jEnd = j
            while (jEnd < right.length && right[jEnd].isDigit()) jEnd++
            val leftNum = left.substring(i, iEnd).trimStart('0').ifEmpty { "0" }
            val rightNum = right.substring(j, jEnd).trimStart('0').ifEmpty { "0" }
            val lenCmp = leftNum.length.compareTo(rightNum.length)
            if (lenCmp != 0) return lenCmp
            val numCmp = leftNum.compareTo(rightNum)
            if (numCmp != 0) return numCmp
            // Equal numeric value: shorter digit run (fewer leading zeros) first if lengths differ.
            val runCmp = (iEnd - i).compareTo(jEnd - j)
            if (runCmp != 0) return runCmp
            i = iEnd
            j = jEnd
        } else {
            val cmp = lc.compareTo(rc)
            if (cmp != 0) return cmp.sign
            i++
            j++
        }
    }
    return left.length.compareTo(right.length)
}

/** Case-insensitive name filter. A blank query keeps [albums], including sort order. */
fun filterAlbumsByName(albums: List<PresentedAlbum>, query: String): List<PresentedAlbum> {
    val needle = query.trim()
    if (needle.isEmpty()) return albums
    return albums.filter { it.name.contains(needle, ignoreCase = true) }
}
