package org.fossify.gallery.next.index

import java.io.File
import java.io.FileOutputStream
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.fossify.gallery.next.access.AccessLevel
import org.fossify.gallery.next.access.AccessSnapshot
import org.fossify.gallery.next.access.canReadOrdinaryMedia

const val INDEX_CACHE_VERSION = 1

interface SnapshotCache {
    fun read(): IndexSnapshot?
    fun write(snapshot: IndexSnapshot)
    fun clear()
}

object NoOpSnapshotCache : SnapshotCache {
    override fun read(): IndexSnapshot? = null
    override fun write(snapshot: IndexSnapshot) = Unit
    override fun clear() = Unit
}

class MemorySnapshotCache : SnapshotCache {
    @Volatile
    private var stored: IndexSnapshot? = null

    override fun read(): IndexSnapshot? = stored

    override fun write(snapshot: IndexSnapshot) {
        stored = snapshot
    }

    override fun clear() {
        stored = null
    }
}

/**
 * Persists the last complete [IndexSnapshot] as JSON under [directory]/last_snapshot.json`.
 * Corrupt or version-mismatched files are treated as a cache miss.
 */
class FileSnapshotCache(
    private val directory: File,
    private val json: Json = CacheJson,
) : SnapshotCache {
    private val file: File get() = File(directory, FILE_NAME)

    override fun read(): IndexSnapshot? {
        val target = file
        if (!target.isFile) return null
        return try {
            val text = target.readText()
            val envelope = json.decodeFromString(CacheEnvelope.serializer(), text)
            if (envelope.cacheVersion != INDEX_CACHE_VERSION) return null
            envelope.toSnapshot()?.takeIf { it.complete }
        } catch (_: Exception) {
            null
        }
    }

    override fun write(snapshot: IndexSnapshot) {
        if (!snapshot.complete) return
        // A cache write is best-effort and must never fail the change that triggered it:
        // this ran inside the delete transaction, so an IOException here used to be
        // reported as "delete failed" while the files were already gone.
        try {
            directory.mkdirs()
            val payload = json.encodeToString(CacheEnvelope.serializer(), CacheEnvelope.from(snapshot))
            // A per-writer temp name, and the payload is never read back: two writers could
            // share the old fixed name, and the loser's readText() threw FileNotFoundException
            // straight through the delete path.
            val tmp = File.createTempFile("$FILE_NAME.", ".tmp", directory)
            try {
                FileOutputStream(tmp).use { out ->
                    out.write(payload.toByteArray(Charsets.UTF_8))
                    out.flush()
                    // Rename is only atomic once the bytes are on the platter; without the
                    // sync a power loss could publish an empty file under the real name.
                    out.fd.sync()
                }
                if (!tmp.renameTo(file)) {
                    // Same directory, so a failed rename is "the target is in the way".
                    // Drop it and try once more instead of falling back to a write that is
                    // visible half-finished to the next reader.
                    file.delete()
                    tmp.renameTo(file)
                }
            } finally {
                if (tmp.exists()) tmp.delete()
            }
        } catch (_: Throwable) {
            // Cache miss on the next start is a rescan; a crash is not.
        }
    }

    override fun clear() {
        file.delete()
    }

    companion object {
        const val FILE_NAME = "last_snapshot.json"
        val CacheJson: Json = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }
    }
}

/**
 * Cache may be shown only when the current level can read ordinary media, and the cached
 * access is not richer than the current one (avoids flashing `.nomedia` under Media-only).
 */
fun isIndexCacheUsable(cachedAccess: AccessLevel, currentAccess: AccessLevel): Boolean {
    if (!currentAccess.canReadOrdinaryMedia) return false
    return accessRank(cachedAccess) <= accessRank(currentAccess)
}

fun isIndexCacheUsable(cached: IndexSnapshot, current: AccessSnapshot): Boolean {
    if (!cached.complete) return false
    return isIndexCacheUsable(cached.accessLevel, current.level)
}

private fun accessRank(level: AccessLevel): Int = when (level) {
    AccessLevel.None -> 0
    AccessLevel.Partial -> 1
    AccessLevel.Media -> 2
    AccessLevel.AllFiles -> 3
}

@Serializable
internal data class CacheEnvelope(
    val cacheVersion: Int,
    val generation: Long,
    val accessLevel: String,
    val complete: Boolean,
    val scannedAt: Long,
    val folders: List<CachedFolder>,
    val items: List<CachedMediaItem>,
) {
    fun toSnapshot(): IndexSnapshot? {
        val level = runCatching { AccessLevel.valueOf(accessLevel) }.getOrNull() ?: return null
        return IndexSnapshot(
            generation = generation,
            folders = folders.map { it.toFolder() },
            items = items.map { it.toMediaItem() },
            accessLevel = level,
            complete = complete,
            scannedAt = scannedAt,
        )
    }

    companion object {
        fun from(snapshot: IndexSnapshot): CacheEnvelope {
            return CacheEnvelope(
                cacheVersion = INDEX_CACHE_VERSION,
                generation = snapshot.generation,
                accessLevel = snapshot.accessLevel.name,
                complete = snapshot.complete,
                scannedAt = snapshot.scannedAt,
                folders = snapshot.folders.map { CachedFolder.from(it) },
                items = snapshot.items.map { CachedMediaItem.from(it) },
            )
        }
    }
}

@Serializable
internal data class CachedFolder(
    val path: String,
    val name: String,
    val count: Int,
    val coverPath: String? = null,
    val modifiedAt: Long,
) {
    fun toFolder(): Folder = Folder(path, name, count, coverPath, modifiedAt)

    companion object {
        fun from(folder: Folder) = CachedFolder(
            path = folder.path,
            name = folder.name,
            count = folder.count,
            coverPath = folder.coverPath,
            modifiedAt = folder.modifiedAt,
        )
    }
}

@Serializable
internal data class CachedMediaItem(
    val id: String,
    val displayName: String,
    val folderPath: String,
    val mime: String,
    val kind: String,
    val sizeBytes: Long,
    val modifiedAt: Long,
    val takenAt: Long? = null,
    val durationMs: Long? = null,
    val mediaStoreId: Long? = null,
    val underNomedia: Boolean,
) {
    fun toMediaItem(): MediaItem {
        val mediaKind = runCatching { MediaKind.valueOf(kind) }.getOrDefault(MediaKind.Image)
        return MediaItem(
            id = id,
            displayName = displayName,
            folderPath = folderPath,
            mime = mime,
            kind = mediaKind,
            sizeBytes = sizeBytes,
            modifiedAt = modifiedAt,
            takenAt = takenAt,
            durationMs = durationMs,
            mediaStoreId = mediaStoreId,
            underNomedia = underNomedia,
        )
    }

    companion object {
        fun from(item: MediaItem) = CachedMediaItem(
            id = item.id,
            displayName = item.displayName,
            folderPath = item.folderPath,
            mime = item.mime,
            kind = item.kind.name,
            sizeBytes = item.sizeBytes,
            modifiedAt = item.modifiedAt,
            takenAt = item.takenAt,
            durationMs = item.durationMs,
            mediaStoreId = item.mediaStoreId,
            underNomedia = item.underNomedia,
        )
    }
}
