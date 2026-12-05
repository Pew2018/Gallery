package org.fossify.gallery.next.userdata

import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.fossify.gallery.next.index.normalizeAbsolutePath

const val FOLDER_USER_SCHEMA_VERSION = 1

@Serializable
data class FolderUserRecord(
    val pinned: Boolean = false,
    val customOrder: Int? = null,
    val coverOverride: String? = null,
)

@Serializable
internal data class FolderUserEnvelope(
    val schemaVersion: Int = FOLDER_USER_SCHEMA_VERSION,
    val folders: Map<String, FolderUserRecord> = emptyMap(),
)

interface FolderUserStore {
    val records: StateFlow<Map<String, FolderUserRecord>>
    fun record(path: String): FolderUserRecord
    fun setPinned(path: String, pinned: Boolean)
    fun setCoverOverride(path: String, coverPath: String?)
    fun setCustomOrders(orderedPaths: List<String>)
    fun moveCustom(path: String, delta: Int)
}

class FileFolderUserStore(
    private val directory: File,
    private val json: Json = FolderUserJson,
) : FolderUserStore {
    private val file: File get() = File(directory, FILE_NAME)
    private val state = MutableStateFlow(load())

    override val records: StateFlow<Map<String, FolderUserRecord>> = state.asStateFlow()

    override fun record(path: String): FolderUserRecord {
        val key = normalizeAbsolutePath(path)
        return state.value[key] ?: FolderUserRecord()
    }

    override fun setPinned(path: String, pinned: Boolean) {
        update(normalizeAbsolutePath(path)) { it.copy(pinned = pinned) }
    }

    override fun setCoverOverride(path: String, coverPath: String?) {
        val normalizedCover = coverPath?.let { normalizeAbsolutePath(it) }
        update(normalizeAbsolutePath(path)) { it.copy(coverOverride = normalizedCover) }
    }

    override fun setCustomOrders(orderedPaths: List<String>) {
        val current = state.value.toMutableMap()
        orderedPaths.forEachIndexed { index, raw ->
            val key = normalizeAbsolutePath(raw)
            val existing = current[key] ?: FolderUserRecord()
            current[key] = existing.copy(customOrder = index)
        }
        // Paths not in the ordered list keep their records but lose customOrder.
        for ((key, value) in current.toMap()) {
            if (orderedPaths.none { normalizeAbsolutePath(it) == key } && value.customOrder != null) {
                current[key] = value.copy(customOrder = null)
            }
        }
        persist(current)
    }

    override fun moveCustom(path: String, delta: Int) {
        val key = normalizeAbsolutePath(path)
        val ordered = state.value.entries
            .filter { it.value.customOrder != null }
            .sortedBy { it.value.customOrder }
            .map { it.key }
            .toMutableList()
        if (key !in ordered) {
            ordered.add(key)
        }
        val from = ordered.indexOf(key)
        val to = (from + delta).coerceIn(0, ordered.lastIndex)
        if (from == to) return
        ordered.removeAt(from)
        ordered.add(to, key)
        setCustomOrders(ordered)
    }

    private fun update(path: String, transform: (FolderUserRecord) -> FolderUserRecord) {
        val current = state.value.toMutableMap()
        val existing = current[path] ?: FolderUserRecord()
        val next = transform(existing)
        if (next == FolderUserRecord()) {
            current.remove(path)
        } else {
            current[path] = next
        }
        persist(current)
    }

    private fun persist(map: Map<String, FolderUserRecord>) {
        state.value = map
        directory.mkdirs()
        val payload = json.encodeToString(
            FolderUserEnvelope.serializer(),
            FolderUserEnvelope(schemaVersion = FOLDER_USER_SCHEMA_VERSION, folders = map),
        )
        val target = file
        val tmp = File(directory, "$FILE_NAME.tmp")
        tmp.writeText(payload)
        if (!tmp.renameTo(target)) {
            target.writeText(payload)
            tmp.delete()
        }
    }

    private fun load(): Map<String, FolderUserRecord> {
        val target = file
        if (!target.isFile) return emptyMap()
        return try {
            val envelope = json.decodeFromString(FolderUserEnvelope.serializer(), target.readText())
            if (envelope.schemaVersion != FOLDER_USER_SCHEMA_VERSION) emptyMap()
            else envelope.folders.mapKeys { normalizeAbsolutePath(it.key) }
        } catch (_: Exception) {
            emptyMap()
        }
    }

    companion object {
        const val FILE_NAME = "folders.json"
    }
}

/** In-memory store for JVM tests. */
class MemoryFolderUserStore(
    initial: Map<String, FolderUserRecord> = emptyMap(),
) : FolderUserStore {
    private val state = MutableStateFlow(
        initial.mapKeys { normalizeAbsolutePath(it.key) },
    )

    override val records: StateFlow<Map<String, FolderUserRecord>> = state.asStateFlow()

    override fun record(path: String): FolderUserRecord {
        return state.value[normalizeAbsolutePath(path)] ?: FolderUserRecord()
    }

    override fun setPinned(path: String, pinned: Boolean) {
        update(normalizeAbsolutePath(path)) { it.copy(pinned = pinned) }
    }

    override fun setCoverOverride(path: String, coverPath: String?) {
        val normalizedCover = coverPath?.let { normalizeAbsolutePath(it) }
        update(normalizeAbsolutePath(path)) { it.copy(coverOverride = normalizedCover) }
    }

    override fun setCustomOrders(orderedPaths: List<String>) {
        val current = state.value.toMutableMap()
        orderedPaths.forEachIndexed { index, raw ->
            val key = normalizeAbsolutePath(raw)
            current[key] = (current[key] ?: FolderUserRecord()).copy(customOrder = index)
        }
        for ((key, value) in current.toMap()) {
            if (orderedPaths.none { normalizeAbsolutePath(it) == key } && value.customOrder != null) {
                current[key] = value.copy(customOrder = null)
            }
        }
        state.value = current
    }

    override fun moveCustom(path: String, delta: Int) {
        val key = normalizeAbsolutePath(path)
        val ordered = state.value.entries
            .filter { it.value.customOrder != null }
            .sortedBy { it.value.customOrder }
            .map { it.key }
            .toMutableList()
        if (key !in ordered) ordered.add(key)
        val from = ordered.indexOf(key)
        val to = (from + delta).coerceIn(0, ordered.lastIndex)
        if (from == to) return
        ordered.removeAt(from)
        ordered.add(to, key)
        setCustomOrders(ordered)
    }

    private fun update(path: String, transform: (FolderUserRecord) -> FolderUserRecord) {
        val current = state.value.toMutableMap()
        val existing = current[path] ?: FolderUserRecord()
        val next = transform(existing)
        if (next == FolderUserRecord()) current.remove(path) else current[path] = next
        state.value = current
    }
}

internal val FolderUserJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
}
