package org.fossify.gallery.next.userdata

import java.io.File
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.fossify.gallery.next.index.normalizeAbsolutePath

const val PHOTO_CONFIG_SCHEMA_VERSION = 1

@Serializable
enum class PhotoSourceKind { Folder, FavoritedFiles }

@Serializable
data class PhotoSource(
    val kind: PhotoSourceKind,
    val path: String? = null,
    val protected: Boolean = false,
)

@Serializable
data class PhotoConfig(
    val id: String,
    val name: String,
    val sources: List<PhotoSource> = emptyList(),
)

@Serializable
internal data class PhotoConfigsEnvelope(
    val schemaVersion: Int = PHOTO_CONFIG_SCHEMA_VERSION,
    val configs: List<PhotoConfig> = emptyList(),
    val lastOpenedId: String? = null,
)

data class PhotoConfigDraft(
    val id: String?,
    val name: String,
    val sources: List<PhotoSource>,
)

enum class PhotoConfigSaveError { NameEmpty, NoSources }

/** Blocks a save until the draft has a name and at least one source. */
fun photoConfigSaveErrors(name: String, sourceCount: Int): Set<PhotoConfigSaveError> {
    val errors = linkedSetOf<PhotoConfigSaveError>()
    if (name.trim().isEmpty()) errors += PhotoConfigSaveError.NameEmpty
    if (sourceCount <= 0) errors += PhotoConfigSaveError.NoSources
    return errors
}

/** Parent directory, so two folders that share a leaf name stay distinguishable. */
fun folderParentPath(path: String): String {
    val normalized = normalizeAbsolutePath(path)
    val slash = normalized.lastIndexOf('/')
    return if (slash <= 0) normalized else normalized.substring(0, slash)
}

/**
 * Labels for a saved config, in source order.
 * Unknown folder paths fall back to the path's last segment.
 */
fun photoConfigSourceLabels(
    sources: List<PhotoSource>,
    folderNameByPath: Map<String, String>,
    favoritesLabel: String,
): List<String> {
    val names = folderNameByPath.mapKeys { normalizeAbsolutePath(it.key) }
    val labels = ArrayList<String>(sources.size)
    for (source in sources) {
        when (source.kind) {
            PhotoSourceKind.FavoritedFiles -> labels += favoritesLabel
            PhotoSourceKind.Folder -> {
                val path = source.path?.let(::normalizeAbsolutePath) ?: continue
                labels += names[path] ?: path.substringAfterLast('/').ifEmpty { path }
            }
        }
    }
    return labels
}

interface PhotoConfigStore {
    val configs: StateFlow<List<PhotoConfig>>
    val lastOpenedId: StateFlow<String?>
    fun get(id: String): PhotoConfig?
    fun save(draft: PhotoConfigDraft): PhotoConfig?
    fun delete(id: String)
    fun setLastOpenedId(id: String?)
    fun remapPaths(remap: Map<String, String>)
    /** Replaces every saved config and the last-opened id. */
    fun replace(configs: List<PhotoConfig>, lastOpenedId: String?)
}

class FilePhotoConfigStore(
    private val directory: File,
    private val json: Json = PhotoConfigJson,
) : PhotoConfigStore {
    private val file get() = File(directory, FILE_NAME)
    private val loaded = load()
    private val mutable = MutableStateFlow(loaded.configs)
    private val mutableLastOpenedId = MutableStateFlow(loaded.lastOpenedId)
    override val configs: StateFlow<List<PhotoConfig>> = mutable.asStateFlow()
    override val lastOpenedId: StateFlow<String?> = mutableLastOpenedId.asStateFlow()

    override fun get(id: String): PhotoConfig? = mutable.value.find { it.id == id }

    override fun save(draft: PhotoConfigDraft): PhotoConfig? {
        val name = draft.name.trim()
        if (name.isEmpty()) return null
        val sources = normalizePhotoSources(draft.sources)
        val id = draft.id?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
        val saved = PhotoConfig(id = id, name = name, sources = sources)
        val next = mutable.value.toMutableList()
        val index = next.indexOfFirst { it.id == id }
        if (index >= 0) next[index] = saved else next.add(saved)
        persist(next, mutableLastOpenedId.value)
        return saved
    }

    override fun delete(id: String) {
        val next = mutable.value.filterNot { it.id == id }
        val last = mutableLastOpenedId.value?.takeUnless { it == id }
        persist(next, last)
    }

    override fun setLastOpenedId(id: String?) {
        val sanitized = id?.takeIf { wanted -> mutable.value.any { it.id == wanted } }
        if (mutableLastOpenedId.value == sanitized) return
        persist(mutable.value, sanitized)
    }

    override fun replace(configs: List<PhotoConfig>, lastOpenedId: String?) {
        persist(configs.map { it.normalizedConfig() }, lastOpenedId)
    }

    fun reload() {
        val next = load()
        mutable.value = next.configs
        mutableLastOpenedId.value = next.lastOpenedId
    }

    override fun remapPaths(remap: Map<String, String>) {
        if (remap.isEmpty()) return
        val normalized = remap.mapKeys { normalizeAbsolutePath(it.key) }
            .mapValues { normalizeAbsolutePath(it.value) }
        val next = mutable.value.map { config ->
            val sources = ArrayList<PhotoSource>()
            val seenFolders = HashSet<String>()
            for (source in config.sources) {
                when (source.kind) {
                    PhotoSourceKind.FavoritedFiles -> sources.add(source)
                    PhotoSourceKind.Folder -> {
                        val path = source.path ?: continue
                        val rewritten = rewritePath(normalizeAbsolutePath(path), normalized)
                        if (rewritten in seenFolders) {
                            val existing = sources.indexOfFirst {
                                it.kind == PhotoSourceKind.Folder && it.path == rewritten
                            }
                            if (existing >= 0) {
                                val old = sources[existing]
                                sources[existing] = old.copy(protected = old.protected || source.protected)
                            }
                            continue
                        }
                        seenFolders.add(rewritten)
                        sources.add(source.copy(path = rewritten))
                    }
                }
            }
            config.copy(sources = sources)
        }
        persist(next, mutableLastOpenedId.value)
    }

    private fun PhotoConfig.normalizedConfig(): PhotoConfig =
        copy(name = name.trim(), sources = normalizePhotoSources(sources))

    private fun rewritePath(path: String, remap: Map<String, String>): String {
        remap[path]?.let { return it }
        for ((old, new) in remap) {
            if (path.startsWith("$old/")) {
                return normalizeAbsolutePath(new + path.removePrefix(old))
            }
        }
        return path
    }

    private fun persist(list: List<PhotoConfig>, lastOpenedId: String?) {
        val sanitizedLast = lastOpenedId?.takeIf { wanted -> list.any { it.id == wanted } }
        mutable.value = list
        mutableLastOpenedId.value = sanitizedLast
        directory.mkdirs()
        val payload = json.encodeToString(
            PhotoConfigsEnvelope.serializer(),
            PhotoConfigsEnvelope(
                schemaVersion = PHOTO_CONFIG_SCHEMA_VERSION,
                configs = list,
                lastOpenedId = sanitizedLast,
            ),
        )
        val tmp = File(directory, "$FILE_NAME.tmp")
        tmp.writeText(payload)
        if (!tmp.renameTo(file)) {
            file.writeText(payload)
            tmp.delete()
        }
    }

    private data class LoadedPhotoConfigs(
        val configs: List<PhotoConfig>,
        val lastOpenedId: String?,
    )

    private fun load(): LoadedPhotoConfigs {
        if (!file.isFile) return LoadedPhotoConfigs(emptyList(), null)
        return try {
            val envelope = json.decodeFromString(PhotoConfigsEnvelope.serializer(), file.readText())
            if (envelope.schemaVersion != PHOTO_CONFIG_SCHEMA_VERSION) {
                LoadedPhotoConfigs(emptyList(), null)
            } else {
                val configs = envelope.configs.map { config ->
                    config.copy(sources = normalizePhotoSources(config.sources))
                }
                val last = envelope.lastOpenedId?.takeIf { wanted -> configs.any { it.id == wanted } }
                LoadedPhotoConfigs(configs, last)
            }
        } catch (_: Exception) {
            LoadedPhotoConfigs(emptyList(), null)
        }
    }

    companion object {
        const val FILE_NAME = "photo_configs.json"
    }
}

class MemoryPhotoConfigStore(
    initial: List<PhotoConfig> = emptyList(),
    initialLastOpenedId: String? = null,
) : PhotoConfigStore {
    private val mutable = MutableStateFlow(initial)
    private val mutableLastOpenedId = MutableStateFlow(
        initialLastOpenedId?.takeIf { wanted -> initial.any { it.id == wanted } },
    )
    override val configs: StateFlow<List<PhotoConfig>> = mutable.asStateFlow()
    override val lastOpenedId: StateFlow<String?> = mutableLastOpenedId.asStateFlow()

    override fun get(id: String): PhotoConfig? = mutable.value.find { it.id == id }

    override fun save(draft: PhotoConfigDraft): PhotoConfig? {
        val name = draft.name.trim()
        if (name.isEmpty()) return null
        val id = draft.id?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
        val saved = PhotoConfig(id = id, name = name, sources = draft.sources)
        val next = mutable.value.toMutableList()
        val index = next.indexOfFirst { it.id == id }
        if (index >= 0) next[index] = saved else next.add(saved)
        mutable.value = next
        mutableLastOpenedId.value =
            mutableLastOpenedId.value?.takeIf { wanted -> next.any { it.id == wanted } }
        return saved
    }

    override fun delete(id: String) {
        mutable.value = mutable.value.filterNot { it.id == id }
        mutableLastOpenedId.value = mutableLastOpenedId.value?.takeUnless { it == id }
    }

    override fun setLastOpenedId(id: String?) {
        mutableLastOpenedId.value = id?.takeIf { wanted -> mutable.value.any { it.id == wanted } }
    }

    override fun replace(configs: List<PhotoConfig>, lastOpenedId: String?) {
        val next = configs.map { config ->
            config.copy(name = config.name.trim(), sources = normalizePhotoSources(config.sources))
        }
        mutable.value = next
        mutableLastOpenedId.value = lastOpenedId?.takeIf { wanted -> next.any { it.id == wanted } }
    }

    override fun remapPaths(remap: Map<String, String>) {
        if (remap.isEmpty()) return
        val normalized = remap.mapKeys { normalizeAbsolutePath(it.key) }
            .mapValues { normalizeAbsolutePath(it.value) }
        mutable.value = mutable.value.map { config ->
            config.copy(
                sources = config.sources.map { source ->
                    if (source.kind != PhotoSourceKind.Folder || source.path == null) source
                    else {
                        val path = normalizeAbsolutePath(source.path)
                        val rewritten = normalized[path] ?: normalized.entries.firstOrNull {
                            path.startsWith("${it.key}/")
                        }?.let { normalizeAbsolutePath(it.value + path.removePrefix(it.key)) } ?: path
                        source.copy(path = rewritten)
                    }
                },
            )
        }
    }
}

internal fun normalizePhotoSources(sources: List<PhotoSource>): List<PhotoSource> {
    val out = ArrayList<PhotoSource>()
    var hasFavorited = false
    val folders = LinkedHashSet<String>()
    val protectedByPath = HashMap<String, Boolean>()
    for (source in sources) {
        when (source.kind) {
            PhotoSourceKind.FavoritedFiles -> {
                if (!hasFavorited) {
                    out.add(0, PhotoSource(kind = PhotoSourceKind.FavoritedFiles, protected = source.protected))
                    hasFavorited = true
                }
            }
            PhotoSourceKind.Folder -> {
                val path = source.path?.let { normalizeAbsolutePath(it) } ?: continue
                if (path in folders) {
                    protectedByPath[path] = (protectedByPath[path] == true) || source.protected
                } else {
                    folders.add(path)
                    protectedByPath[path] = source.protected
                }
            }
        }
    }
    for (path in folders) {
        out.add(
            PhotoSource(
                kind = PhotoSourceKind.Folder,
                path = path,
                protected = protectedByPath[path] == true,
            ),
        )
    }
    return out
}

internal val PhotoConfigJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
}
