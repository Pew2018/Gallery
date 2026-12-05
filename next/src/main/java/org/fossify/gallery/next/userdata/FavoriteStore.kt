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
)

data class FavoriteState(
    val files: Set<String> = emptySet(),
    val folders: Set<String> = emptySet(),
)

interface FavoriteStore {
    val state: StateFlow<FavoriteState>
    fun setFile(path: String, favorite: Boolean)
    fun setFolder(path: String, favorite: Boolean)
    fun isFileFavorite(path: String): Boolean
    fun isFolderFavorite(path: String): Boolean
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

    override fun setFolder(path: String, favorite: Boolean) {
        val key = normalizeAbsolutePath(path)
        val current = mutable.value
        val next = current.folders.toMutableSet()
        if (favorite) next.add(key) else next.remove(key)
        persist(current.copy(folders = next))
    }

    override fun isFileFavorite(path: String): Boolean =
        normalizeAbsolutePath(path) in mutable.value.files

    override fun isFolderFavorite(path: String): Boolean =
        normalizeAbsolutePath(path) in mutable.value.folders

    fun reload() {
        mutable.value = load()
    }

    override fun remapPaths(remap: Map<String, String>) {
        if (remap.isEmpty()) return
        val normalized = remap.mapKeys { normalizeAbsolutePath(it.key) }
            .mapValues { normalizeAbsolutePath(it.value) }
        val current = mutable.value
        persist(
            FavoriteState(
                files = current.files.mapTo(LinkedHashSet()) { rewritePath(it, normalized) },
                folders = current.folders.mapTo(LinkedHashSet()) { rewritePath(it, normalized) },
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
        mutable.value = state
        directory.mkdirs()
        val payload = json.encodeToString(
            FavoritesEnvelope.serializer(),
            FavoritesEnvelope(
                schemaVersion = FAVORITES_SCHEMA_VERSION,
                favoriteFile = state.files.toList().sorted(),
                favoriteFolder = state.folders.toList().sorted(),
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
                FavoriteState(
                    files = envelope.favoriteFile.mapTo(LinkedHashSet()) { normalizeAbsolutePath(it) },
                    folders = envelope.favoriteFolder.mapTo(LinkedHashSet()) { normalizeAbsolutePath(it) },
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
    private val mutable = MutableStateFlow(
        FavoriteState(
            files = initial.files.mapTo(LinkedHashSet()) { normalizeAbsolutePath(it) },
            folders = initial.folders.mapTo(LinkedHashSet()) { normalizeAbsolutePath(it) },
        ),
    )
    override val state: StateFlow<FavoriteState> = mutable.asStateFlow()

    override fun setFile(path: String, favorite: Boolean) {
        val key = normalizeAbsolutePath(path)
        val next = mutable.value.files.toMutableSet()
        if (favorite) next.add(key) else next.remove(key)
        mutable.value = mutable.value.copy(files = next)
    }

    override fun setFolder(path: String, favorite: Boolean) {
        val key = normalizeAbsolutePath(path)
        val next = mutable.value.folders.toMutableSet()
        if (favorite) next.add(key) else next.remove(key)
        mutable.value = mutable.value.copy(folders = next)
    }

    override fun isFileFavorite(path: String) = normalizeAbsolutePath(path) in mutable.value.files

    override fun isFolderFavorite(path: String) = normalizeAbsolutePath(path) in mutable.value.folders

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
        mutable.value = FavoriteState(
            files = current.files.mapTo(LinkedHashSet(), ::rewrite),
            folders = current.folders.mapTo(LinkedHashSet(), ::rewrite),
        )
    }
}

internal val FavoriteJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
}
