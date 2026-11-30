package org.fossify.gallery.helpers

import android.content.Context
import org.fossify.commons.helpers.FAVORITES
import org.fossify.gallery.extensions.favoritesDB
import org.fossify.gallery.extensions.mediaDB
import org.fossify.gallery.models.Directory

/** Keeps changed album paths alive across cancellation, timeout and navigation. */
internal class DirectoryMetadataRebindGate {
    data class Request(val id: Long, val paths: Set<String>)
    private val pending = linkedSetOf<String>()
    private var active: Request? = null
    private var generation = 0L

    @Synchronized fun enqueue(paths: Collection<String>) {
        pending.addAll(paths.filter { it.isNotBlank() })
    }
    @Synchronized fun hasPending() = pending.isNotEmpty()
    @Synchronized fun isActive() = active != null

    @Synchronized fun begin(): Request? {
        if (active != null || pending.isEmpty()) return null
        val next = Request(++generation, pending.toSet())
        pending.clear()
        active = next
        return next
    }
    @Synchronized fun isCurrent(id: Long) = active?.id == id
    @Synchronized fun isLatest(id: Long) = generation == id

    @Synchronized fun finish(id: Long, applied: Boolean): Boolean {
        val request = active?.takeIf { it.id == id } ?: return false
        active = null
        if (!applied) pending.addAll(request.paths)
        return true
    }
    @Synchronized fun cancel() {
        active?.let { pending.addAll(it.paths) }
        active = null
        generation++
    }
}

/** A failed refresh keeps external changes pending, but never retries itself. */
internal class MediaChangeRetryGate {
    // Earlier failures remain unresolved until a later scan *succeeds*.
    private var deferredBeforeScan = false
    private var changedDuringScan = false

    fun mediaChangedDuringScan() { changedDuringScan = true }

    fun scanStarted() {
        deferredBeforeScan = deferredBeforeScan || changedDuringScan
        changedDuringScan = false
    }

    fun scanFinished(success: Boolean): Boolean {
        if (!success) {
            deferredBeforeScan = deferredBeforeScan || changedDuringScan
            changedDuringScan = false
            return false
        }
        // Only new changes observed during this successful scan require catch-up.
        val needsCatchUp = changedDuringScan
        deferredBeforeScan = false
        changedDuringScan = false
        return needsCatchUp
    }

    fun hasPending() = deferredBeforeScan || changedDuringScan
}

/**
 * A virtual album has no directory to measure, so its size is a table count: the favorites
 * relationship for [FAVORITES], the deleted rows for the recycle bin.
 *
 * A stored zero is what an unreadable relationship snapshot used to persist, and the scan
 * that would have corrected it only ever ran at the very end of the album list, so a
 * cancelled scan left that zero on screen. Repair a zero from the table count; a non-zero
 * value always comes from a completed scan or a shown album and must win.
 */
internal object VirtualAlbumCounts {
    const val UNKNOWN = -1

    fun favorites(context: Context): Int =
        runCatching { context.favoritesDB.getFavoritesCount().toInt() }.getOrDefault(UNKNOWN)

    fun recycleBin(context: Context): Int =
        runCatching { context.mediaDB.getDeletedMediaCount().toInt() }.getOrDefault(UNKNOWN)

    fun repair(
        dirs: MutableList<Directory>,
        favoritesCount: Int,
        recycleBinCount: Int,
        locked: Boolean
    ) {
        // A protected album must not publish a count, not even a rough one.
        if (locked) return
        dirs.forEach { directory ->
            when {
                directory.areFavorites() -> directory.applyCounterCount(favoritesCount)
                directory.isRecycleBin() -> directory.applyCounterCount(recycleBinCount)
            }
        }
    }

    private fun Directory.applyCounterCount(counter: Int) {
        if (counter <= 0 || mediaCnt > 0) return
        mediaCnt = counter
        subfoldersMediaCount = counter
    }
}

/** Do not reintroduce hidden/removed virtual album rows from an old adapter. */
internal object RootVirtualAlbumPolicy {
    fun reconcile(
        cached: List<Directory>,
        favoriteCount: Long?,
        deletedCount: Long?,
        showRecycleBin: Boolean,
        favoritesLocked: Boolean,
        showHidden: Boolean,
        favoriteName: String,
        recycleBinName: String,
        internalLocation: Int,
        favoritesMediaCount: Int = VirtualAlbumCounts.UNKNOWN,
        recycleBinMediaCount: Int = VirtualAlbumCounts.UNKNOWN
    ): ArrayList<Directory> {
        val oldFavorites = cached.firstOrNull { it.path == FAVORITES }
        val oldRecycle = cached.firstOrNull { it.path == RECYCLE_BIN }
        val result = cached.filterNot { it.path == FAVORITES || it.path == RECYCLE_BIN }
            .mapTo(ArrayList()) { it.snapshot() }

        if (favoriteCount?.let { it > 0L } ?: (oldFavorites != null)) {
            val safe = oldFavorites?.takeUnless {
                !showHidden && it.tmb.substringAfterLast('/').startsWith('.')
            }
            val favorite = safe?.snapshot() ?: Directory().apply {
                path = FAVORITES
                name = favoriteName
                location = internalLocation
            }
            if (favoritesLocked) {
                favorite.tmb = ""
                favorite.mediaCnt = 0
                favorite.subfoldersMediaCount = 0
            } else if (favoritesMediaCount > 0 && favorite.mediaCnt <= 0) {
                // Publish the album's own membership now; the next completed scan replaces
                // it with the exact number of favorites whose files still exist.
                favorite.mediaCnt = favoritesMediaCount
                favorite.subfoldersMediaCount = favoritesMediaCount
            }
            result.add(favorite)
        }
        if (showRecycleBin && (deletedCount?.let { it > 0L } ?: (oldRecycle != null))) {
            val recycle = oldRecycle?.snapshot() ?: Directory().apply {
                path = RECYCLE_BIN
                name = recycleBinName
                location = internalLocation
            }
            if (recycleBinMediaCount > 0 && recycle.mediaCnt <= 0) {
                recycle.mediaCnt = recycleBinMediaCount
                recycle.subfoldersMediaCount = recycleBinMediaCount
            }
            result.add(recycle)
        }
        return result
    }
}
