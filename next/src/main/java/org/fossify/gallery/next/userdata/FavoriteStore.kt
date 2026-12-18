package org.fossify.gallery.next.userdata

import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.fossify.gallery.next.index.normalizeAbsolutePath

const val FAVORITES_SCHEMA_VERSION = 1

@Serializable
internal data class FavoritesEnvelope(
    val schemaVersion: Int = FAVORITES_SCHEMA_VERSION,
    @SerialName("favorite_file") val favoriteFile: List<String> = emptyList(),
    @SerialName("favorite_folder") val favoriteFolder: List<String> = emptyList(),
    /** Optional path → addedAt (ms). Missing keys fall back to 0 on export. */
    @SerialName("favorite_folder_added_at")
    val favoriteFolderAddedAt: Map<String, Long> = emptyMap(),
    /**
     * Missing file and folder paths hidden from the unavailable list.
     * The favorite itself stays, so export still contains the path.
     */
    @SerialName("ignored_unavailable")
    val ignoredUnavailable: List<String> = emptyList(),
)

data class FavoriteFolderAdded(
    val path: String,
    val addedAt: Long,
)

data class FavoriteState(
    val files: Set<String> = emptySet(),
    val folders: Set<String> = emptySet(),
    val folderAddedAt: Map<String, Long> = emptyMap(),
    /** Missing favorites the user hid. Membership in [files] or [folders] is unchanged. */
    val ignoredUnavailable: Set<String> = emptySet(),
) {
    fun folderEntries(): List<FavoriteFolderAdded> =
        folders.map { path -> FavoriteFolderAdded(path, folderAddedAt[path] ?: 0L) }
}

interface FavoriteStore {
    val state: StateFlow<FavoriteState>
    fun setFile(path: String, favorite: Boolean)
    /**
     * Drops [paths] from the file favourites in one write.
     *
     * Deleting N items used to call [setFile] N times, and every call rewrote the whole
     * JSON synchronously on the caller's thread (usually the main one). One batch keeps the
     * delete path at a single write and lets it run off the UI thread.
     */
    fun removeFiles(paths: Collection<String>)
    fun setFolder(path: String, favorite: Boolean)
    /**
     * Drops [paths] from the folder favourites in one write, including their added-at times.
     */
    fun removeFolders(paths: Collection<String>)
    /**
     * Hides these missing favorites. Does not remove them from [FavoriteState.files]
     * or [FavoriteState.folders], and does not ask the caller to confirm.
     * Paths that are not favorites are left untouched.
     */
    fun ignoreUnavailable(paths: Collection<String>)
    fun isFileFavorite(path: String): Boolean
    fun isFolderFavorite(path: String): Boolean
    fun replaceFiles(paths: Collection<String>)
    fun replaceFolders(folders: Collection<FavoriteFolderAdded>)
    fun remapPaths(remap: Map<String, String>)
}

class FileFavoriteStore(
    private val directory: File,
    private val json: Json = FavoriteJson,
) : FavoriteStore {
    private val file get() = File(directory, FILE_NAME)
    private val mutable = MutableStateFlow(load())
    override val state: StateFlow<FavoriteState> = mutable.asStateFlow()

    override fun setFile(path: String, favorite: Boolean) {
        val key = normalizeAbsolutePath(path)
        val current = mutable.value
        val next = current.files.toMutableSet()
        if (favorite) next.add(key) else next.remove(key)
        persist(current.copy(files = next))
    }

    override fun removeFiles(paths: Collection<String>) {
        if (paths.isEmpty()) return
        val keys = paths.mapTo(LinkedHashSet(paths.size)) { normalizeAbsolutePath(it) }
        val current = mutable.value
        if (current.files.none { it in keys }) return
        val next = LinkedHashSet<String>()
        for (path in current.files) if (path !in keys) next.add(path)
        persist(current.copy(files = next))
    }

    override fun setFolder(path: String, favorite: Boolean) {
        val key = normalizeAbsolutePath(path)
        val current = mutable.value
        val next = current.folders.toMutableSet()
        val addedAt = current.folderAddedAt.toMutableMap()
        if (favorite) {
            next.add(key)
            addedAt.putIfAbsent(key, System.currentTimeMillis())
        } else {
            next.remove(key)
            addedAt.remove(key)
        }
        persist(current.copy(folders = next, folderAddedAt = addedAt))
    }

    override fun removeFolders(paths: Collection<String>) {
        if (paths.isEmpty()) return
        val keys = paths.mapTo(LinkedHashSet(paths.size)) { normalizeAbsolutePath(it) }
        val current = mutable.value
        if (current.folders.none { it in keys }) return
        val next = LinkedHashSet<String>()
        for (path in current.folders) if (path !in keys) next.add(path)
        val addedAt = LinkedHashMap<String, Long>(next.size)
        for (path in next) {
            current.folderAddedAt[path]?.let { addedAt[path] = it }
        }
        persist(current.copy(folders = next, folderAddedAt = addedAt))
    }

    override fun ignoreUnavailable(paths: Collection<String>) {
        val next = mutable.value.plusIgnored(paths)
        if (next == mutable.value) return
        persist(next)
    }

    override fun isFileFavorite(path: String): Boolean =
        normalizeAbsolutePath(path) in mutable.value.files

    override fun isFolderFavorite(path: String): Boolean =
        normalizeAbsolutePath(path) in mutable.value.folders

    override fun replaceFiles(paths: Collection<String>) {
        val next = paths.mapTo(LinkedHashSet()) { normalizeAbsolutePath(it) }
            .filterTo(LinkedHashSet()) { it.isNotEmpty() && it.startsWith("/") }
        persist(mutable.value.copy(files = next))
    }

    override fun replaceFolders(folders: Collection<FavoriteFolderAdded>) {
        val nextFolders = linkedSetOf<String>()
        val nextAdded = linkedMapOf<String, Long>()
        for (entry in folders) {
            val key = normalizeAbsolutePath(entry.path)
            if (key.isEmpty() || !key.startsWith("/")) continue
            nextFolders.add(key)
            nextAdded.putIfAbsent(key, entry.addedAt.coerceAtLeast(0L))
        }
        persist(mutable.value.copy(folders = nextFolders, folderAddedAt = nextAdded))
    }

    fun reload() {
        mutable.value = load()
    }

    override fun remapPaths(remap: Map<String, String>) {
        if (remap.isEmpty()) return
        val normalized = remap.mapKeys { normalizeAbsolutePath(it.key) }
            .mapValues { normalizeAbsolutePath(it.value) }
        val current = mutable.value
        val folders = linkedSetOf<String>()
        val addedAt = linkedMapOf<String, Long>()
        for (path in current.folders) {
            val rewritten = rewritePath(path, normalized)
            folders.add(rewritten)
            addedAt[rewritten] = current.folderAddedAt[path] ?: 0L
        }
        val ignored = LinkedHashSet<String>()
        for (path in current.ignoredUnavailable) ignored.add(rewritePath(path, normalized))
        persist(
            FavoriteState(
                files = current.files.mapTo(LinkedHashSet()) { rewritePath(it, normalized) },
                folders = folders,
                folderAddedAt = addedAt,
                ignoredUnavailable = ignored,
            ),
        )
    }

    private fun rewritePath(path: String, remap: Map<String, String>): String {
        remap[path]?.let { return it }
        for ((old, new) in remap) {
            if (path.startsWith("$old/")) {
                return normalizeAbsolutePath(new + path.removePrefix(old))
            }
        }
        return path
    }

    private fun persist(state: FavoriteState) {
        val next = state.prunedIgnored()
        mutable.value = next
        directory.mkdirs()
        val payload = json.encodeToString(
            FavoritesEnvelope.serializer(),
            FavoritesEnvelope(
                schemaVersion = FAVORITES_SCHEMA_VERSION,
                favoriteFile = next.files.toList().sorted(),
                favoriteFolder = next.folders.toList().sorted(),
                favoriteFolderAddedAt = next.folders.associateWith { path ->
                    next.folderAddedAt[path] ?: 0L
                },
                ignoredUnavailable = next.ignoredUnavailable.toList().sorted(),
            ),
        )
        val tmp = File(directory, "$FILE_NAME.tmp")
        tmp.writeText(payload)
        if (!tmp.renameTo(file)) {
            file.writeText(payload)
            tmp.delete()
        }
    }

    private fun load(): FavoriteState {
        if (!file.isFile) return FavoriteState()
        return try {
            val envelope = json.decodeFromString(FavoritesEnvelope.serializer(), file.readText())
            if (envelope.schemaVersion != FAVORITES_SCHEMA_VERSION) {
                FavoriteState()
            } else {
                val files = envelope.favoriteFile.mapTo(LinkedHashSet()) { normalizeAbsolutePath(it) }
                val folders = envelope.favoriteFolder.mapTo(LinkedHashSet()) { normalizeAbsolutePath(it) }
                val addedAt = linkedMapOf<String, Long>()
                for ((raw, at) in envelope.favoriteFolderAddedAt) {
                    val path = normalizeAbsolutePath(raw)
                    if (path in folders) addedAt[path] = at.coerceAtLeast(0L)
                }
                val kept = files + folders
                FavoriteState(
                    files = files,
                    folders = folders,
                    folderAddedAt = addedAt,
                    ignoredUnavailable = envelope.ignoredUnavailable
                        .mapTo(LinkedHashSet()) { normalizeAbsolutePath(it) }
                        .filterTo(LinkedHashSet()) { it in kept },
                )
            }
        } catch (_: Exception) {
            FavoriteState()
        }
    }

    companion object {
        const val FILE_NAME = "favorites.json"
    }
}

class MemoryFavoriteStore(
    initial: FavoriteState = FavoriteState(),
) : FavoriteStore {
    private val mutable = MutableStateFlow(initial.normalizedFavorites().prunedIgnored())
    override val state: StateFlow<FavoriteState> = mutable.asStateFlow()

    private fun publish(state: FavoriteState) {
        mutable.value = state.prunedIgnored()
    }

    override fun setFile(path: String, favorite: Boolean) {
        val key = normalizeAbsolutePath(path)
        val next = mutable.value.files.toMutableSet()
        if (favorite) next.add(key) else next.remove(key)
        publish(mutable.value.copy(files = next))
    }

    override fun removeFiles(paths: Collection<String>) {
        if (paths.isEmpty()) return
        val keys = paths.mapTo(LinkedHashSet(paths.size)) { normalizeAbsolutePath(it) }
        val current = mutable.value
        if (current.files.none { it in keys }) return
        val next = LinkedHashSet<String>()
        for (path in current.files) if (path !in keys) next.add(path)
        publish(current.copy(files = next))
    }

    override fun setFolder(path: String, favorite: Boolean) {
        val key = normalizeAbsolutePath(path)
        val next = mutable.value.folders.toMutableSet()
        val addedAt = mutable.value.folderAddedAt.toMutableMap()
        if (favorite) {
            next.add(key)
            addedAt.putIfAbsent(key, System.currentTimeMillis())
        } else {
            next.remove(key)
            addedAt.remove(key)
        }
        publish(mutable.value.copy(folders = next, folderAddedAt = addedAt))
    }

    override fun removeFolders(paths: Collection<String>) {
        if (paths.isEmpty()) return
        val keys = paths.mapTo(LinkedHashSet(paths.size)) { normalizeAbsolutePath(it) }
        val current = mutable.value
        if (current.folders.none { it in keys }) return
        val next = LinkedHashSet<String>()
        for (path in current.folders) if (path !in keys) next.add(path)
        val addedAt = LinkedHashMap<String, Long>(next.size)
        for (path in next) {
            current.folderAddedAt[path]?.let { addedAt[path] = it }
        }
        publish(current.copy(folders = next, folderAddedAt = addedAt))
    }

    override fun ignoreUnavailable(paths: Collection<String>) {
        val next = mutable.value.plusIgnored(paths)
        if (next == mutable.value) return
        publish(next)
    }

    override fun isFileFavorite(path: String) = normalizeAbsolutePath(path) in mutable.value.files

    override fun isFolderFavorite(path: String) = normalizeAbsolutePath(path) in mutable.value.folders

    override fun replaceFiles(paths: Collection<String>) {
        val next = paths.mapTo(LinkedHashSet()) { normalizeAbsolutePath(it) }
            .filterTo(LinkedHashSet()) { it.isNotEmpty() && it.startsWith("/") }
        publish(mutable.value.copy(files = next))
    }

    override fun replaceFolders(folders: Collection<FavoriteFolderAdded>) {
        val nextFolders = linkedSetOf<String>()
        val nextAdded = linkedMapOf<String, Long>()
        for (entry in folders) {
            val key = normalizeAbsolutePath(entry.path)
            if (key.isEmpty() || !key.startsWith("/")) continue
            nextFolders.add(key)
            nextAdded.putIfAbsent(key, entry.addedAt.coerceAtLeast(0L))
        }
        publish(mutable.value.copy(folders = nextFolders, folderAddedAt = nextAdded))
    }

    override fun remapPaths(remap: Map<String, String>) {
        if (remap.isEmpty()) return
        val normalized = remap.mapKeys { normalizeAbsolutePath(it.key) }
            .mapValues { normalizeAbsolutePath(it.value) }
        fun rewrite(path: String): String {
            normalized[path]?.let { return it }
            for ((old, new) in normalized) {
                if (path.startsWith("$old/")) {
                    return normalizeAbsolutePath(new + path.removePrefix(old))
                }
            }
            return path
        }
        val current = mutable.value
        val folders = linkedSetOf<String>()
        val addedAt = linkedMapOf<String, Long>()
        for (path in current.folders) {
            val rewritten = rewrite(path)
            folders.add(rewritten)
            addedAt[rewritten] = current.folderAddedAt[path] ?: 0L
        }
        val ignored = LinkedHashSet<String>()
        for (path in current.ignoredUnavailable) ignored.add(rewrite(path))
        publish(
            FavoriteState(
                files = current.files.mapTo(LinkedHashSet(), ::rewrite),
                folders = folders,
                folderAddedAt = addedAt,
                ignoredUnavailable = ignored,
            ),
        )
    }
}

/** Normalizes paths the same way the in-memory store used to on construction. */
internal fun FavoriteState.normalizedFavorites(): FavoriteState {
    val files = files.mapTo(LinkedHashSet()) { normalizeAbsolutePath(it) }
    val folders = folders.mapTo(LinkedHashSet()) { normalizeAbsolutePath(it) }
    val addedAt = folderAddedAt.mapKeys { normalizeAbsolutePath(it.key) }
    val kept = files + folders
    val ignored = ignoredUnavailable.mapTo(LinkedHashSet()) { normalizeAbsolutePath(it) }
        .filterTo(LinkedHashSet()) { it in kept }
    return FavoriteState(files, folders, addedAt, ignored)
}

/** Drops ignore marks whose path is no longer a favorite. */
internal fun FavoriteState.prunedIgnored(): FavoriteState {
    val kept = files + folders
    if (ignoredUnavailable.all { it in kept }) return this
    return copy(ignoredUnavailable = ignoredUnavailable.filterTo(LinkedHashSet()) { it in kept })
}

/**
 * Adds [paths] to the ignore set when they are already favorites.
 * Returns this instance when nothing changes.
 */
internal fun FavoriteState.plusIgnored(paths: Collection<String>): FavoriteState {
    if (paths.isEmpty()) return this
    val kept = files + folders
    val ignored = LinkedHashSet(ignoredUnavailable)
    var changed = false
    for (raw in paths) {
        val key = normalizeAbsolutePath(raw)
        if (key in kept && ignored.add(key)) changed = true
    }
    return if (changed) copy(ignoredUnavailable = ignored) else this
}

internal val FavoriteJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
}
