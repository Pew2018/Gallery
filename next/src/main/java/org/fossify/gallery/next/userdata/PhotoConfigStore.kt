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
)

data class PhotoConfigDraft(
    val id: String?,
    val name: String,
    val sources: List<PhotoSource>,
)

interface PhotoConfigStore {
    val configs: StateFlow<List<PhotoConfig>>
    fun get(id: String): PhotoConfig?
    fun save(draft: PhotoConfigDraft): PhotoConfig?
    fun delete(id: String)
    fun remapPaths(remap: Map<String, String>)
}

class FilePhotoConfigStore(
    private val directory: File,
    private val json: Json = PhotoConfigJson,
) : PhotoConfigStore {
    private val file get() = File(directory, FILE_NAME)
    private val mutable = MutableStateFlow(load())
    override val configs: StateFlow<List<PhotoConfig>> = mutable.asStateFlow()

    override fun get(id: String): PhotoConfig? = mutable.value.find { it.id == id }

    override fun save(draft: PhotoConfigDraft): PhotoConfig? {
        val name = draft.name.trim()
        if (name.isEmpty()) return null
        val sources = normalizeSources(draft.sources)
        val id = draft.id?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
        val saved = PhotoConfig(id = id, name = name, sources = sources)
        val next = mutable.value.toMutableList()
        val index = next.indexOfFirst { it.id == id }
        if (index >= 0) next[index] = saved else next.add(saved)
        persist(next)
        return saved
    }

    override fun delete(id: String) {
        persist(mutable.value.filterNot { it.id == id })
    }

    fun reload() {
        mutable.value = load()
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
        persist(next)
    }

    private fun normalizeSources(sources: List<PhotoSource>): List<PhotoSource> {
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

    private fun rewritePath(path: String, remap: Map<String, String>): String {
        remap[path]?.let { return it }
        for ((old, new) in remap) {
            if (path.startsWith("$old/")) {
                return normalizeAbsolutePath(new + path.removePrefix(old))
            }
        }
        return path
    }

    private fun persist(list: List<PhotoConfig>) {
        mutable.value = list
        directory.mkdirs()
        val payload = json.encodeToString(
            PhotoConfigsEnvelope.serializer(),
            PhotoConfigsEnvelope(schemaVersion = PHOTO_CONFIG_SCHEMA_VERSION, configs = list),
        )
        val tmp = File(directory, "$FILE_NAME.tmp")
        tmp.writeText(payload)
        if (!tmp.renameTo(file)) {
            file.writeText(payload)
            tmp.delete()
        }
    }

    private fun load(): List<PhotoConfig> {
        if (!file.isFile) return emptyList()
        return try {
            val envelope = json.decodeFromString(PhotoConfigsEnvelope.serializer(), file.readText())
            if (envelope.schemaVersion != PHOTO_CONFIG_SCHEMA_VERSION) emptyList()
            else envelope.configs.map { config ->
                config.copy(sources = normalizeSources(config.sources))
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    companion object {
        const val FILE_NAME = "photo_configs.json"
    }
}

class MemoryPhotoConfigStore(
    initial: List<PhotoConfig> = emptyList(),
) : PhotoConfigStore {
    private val mutable = MutableStateFlow(initial)
    override val configs: StateFlow<List<PhotoConfig>> = mutable.asStateFlow()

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
        return saved
    }

    override fun delete(id: String) {
        mutable.value = mutable.value.filterNot { it.id == id }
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

internal val PhotoConfigJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
}
