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
)

@Serializable
internal data class FolderUserEnvelope(
    val schemaVersion: Int = FOLDER_USER_SCHEMA_VERSION,
    val folders: Map<String, FolderUserRecord> = emptyMap(),
    val hiddenPaths: List<String> = emptyList(),
    val excludedPrefixes: List<String> = emptyList(),
)

data class FolderUserState(
    val folders: Map<String, FolderUserRecord> = emptyMap(),
    val hiddenPaths: Set<String> = emptySet(),
    val excludedPrefixes: List<String> = emptyList(),
)

interface FolderUserStore {
    val state: StateFlow<FolderUserState>
    val records: StateFlow<Map<String, FolderUserRecord>>
    fun record(path: String): FolderUserRecord
    fun setPinned(path: String, pinned: Boolean)
    fun setCustomOrders(orderedPaths: List<String>)
    fun moveCustom(path: String, delta: Int)
    fun setHidden(paths: Collection<String>, hidden: Boolean)
    fun setExcluded(prefixes: Collection<String>, excluded: Boolean)
    fun isHidden(path: String): Boolean
    fun remapPaths(remap: Map<String, String>)
    /** Replaces pin, custom order, hidden paths, and excluded prefixes together. */
    fun replace(state: FolderUserState)

    /** True when the file on disk could not be read and must not be overwritten. */
    fun isUnreadable(): Boolean = false
}

class FileFolderUserStore(
    private val directory: File,
    private val json: Json = FolderUserJson,
) : FolderUserStore {
    private val file: File get() = File(directory, FILE_NAME)
    private var unreadable = false
    private val mutableState = MutableStateFlow(load())
    private val recordsState = MutableStateFlow(mutableState.value.folders)

    override val state: StateFlow<FolderUserState> = mutableState.asStateFlow()
    override val records: StateFlow<Map<String, FolderUserRecord>> = recordsState.asStateFlow()

    override fun record(path: String): FolderUserRecord {
        val key = normalizeAbsolutePath(path)
        return mutableState.value.folders[key] ?: FolderUserRecord()
    }

    override fun setPinned(path: String, pinned: Boolean) {
        updateFolder(normalizeAbsolutePath(path)) { it.copy(pinned = pinned) }
    }

    override fun setCustomOrders(orderedPaths: List<String>) {
        val current = mutableState.value
        val folders = current.folders.toMutableMap()
        orderedPaths.forEachIndexed { index, raw ->
            val key = normalizeAbsolutePath(raw)
            val existing = folders[key] ?: FolderUserRecord()
            folders[key] = existing.copy(customOrder = index)
        }
        for ((key, value) in folders.toMap()) {
            if (orderedPaths.none { normalizeAbsolutePath(it) == key } && value.customOrder != null) {
                folders[key] = value.copy(customOrder = null)
            }
        }
        persist(current.copy(folders = pruneFolders(folders)))
    }

    override fun moveCustom(path: String, delta: Int) {
        val key = normalizeAbsolutePath(path)
        val ordered = mutableState.value.folders.entries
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

    override fun setHidden(paths: Collection<String>, hidden: Boolean) {
        val current = mutableState.value
        val next = current.hiddenPaths.toMutableSet()
        for (raw in paths) {
            val key = normalizeAbsolutePath(raw)
            if (hidden) next.add(key) else next.remove(key)
        }
        persist(current.copy(hiddenPaths = next))
    }

    override fun setExcluded(prefixes: Collection<String>, excluded: Boolean) {
        val current = mutableState.value
        val next = current.excludedPrefixes.toMutableList()
        for (raw in prefixes) {
            val key = normalizeAbsolutePath(raw)
            if (excluded) {
                if (key !in next) next.add(key)
            } else {
                next.removeAll { it == key }
            }
        }
        persist(current.copy(excludedPrefixes = next))
    }

    override fun isHidden(path: String): Boolean {
        val key = normalizeAbsolutePath(path)
        val hidden = mutableState.value.hiddenPaths
        if (key in hidden) return true
        return hidden.any { key == it || key.startsWith("$it/") }
    }

    override fun replace(state: FolderUserState) {
        persist(state.normalizedPaths())
    }

    override fun isUnreadable(): Boolean = unreadable

    fun reload() {
        val loaded = load()
        mutableState.value = loaded
        recordsState.value = loaded.folders
    }

    override fun remapPaths(remap: Map<String, String>) {
        if (remap.isEmpty()) return
        val normalized = remap.mapKeys { normalizeAbsolutePath(it.key) }
            .mapValues { normalizeAbsolutePath(it.value) }
        val current = mutableState.value
        val folders = LinkedHashMap<String, FolderUserRecord>()
        for ((path, record) in current.folders) {
            val newPath = rewritePath(path, normalized)
            val merged = folders[newPath]
            folders[newPath] = if (merged == null) {
                record
            } else {
                merged.copy(
                    pinned = merged.pinned || record.pinned,
                    customOrder = merged.customOrder ?: record.customOrder,
                )
            }
        }
        val hidden = current.hiddenPaths.mapTo(LinkedHashSet()) { rewritePath(it, normalized) }
        val excluded = current.excludedPrefixes.map { rewritePath(it, normalized) }.distinct()
        persist(
            FolderUserState(
                folders = pruneFolders(folders),
                hiddenPaths = hidden,
                excludedPrefixes = excluded,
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

    private fun updateFolder(path: String, transform: (FolderUserRecord) -> FolderUserRecord) {
        val current = mutableState.value
        val folders = current.folders.toMutableMap()
        val existing = folders[path] ?: FolderUserRecord()
        val next = transform(existing)
        if (next == FolderUserRecord()) {
            folders.remove(path)
        } else {
            folders[path] = next
        }
        persist(current.copy(folders = folders))
    }

    private fun pruneFolders(map: Map<String, FolderUserRecord>): Map<String, FolderUserRecord> {
        return map.filterValues { it != FolderUserRecord() }
    }

    private fun persist(state: FolderUserState) {
        if (unreadable) return
        mutableState.value = state
        recordsState.value = state.folders
        directory.mkdirs()
        val payload = json.encodeToString(
            FolderUserEnvelope.serializer(),
            FolderUserEnvelope(
                schemaVersion = FOLDER_USER_SCHEMA_VERSION,
                folders = state.folders,
                hiddenPaths = state.hiddenPaths.toList().sorted(),
                excludedPrefixes = state.excludedPrefixes,
            ),
        )
        val target = file
        val tmp = File(directory, "$FILE_NAME.tmp")
        tmp.writeText(payload)
        if (!tmp.renameTo(target)) {
            target.writeText(payload)
            tmp.delete()
        }
    }

    private fun load(): FolderUserState {
        val target = file
        if (!target.isFile) {
            unreadable = false
            return FolderUserState()
        }
        return try {
            val envelope = json.decodeFromString(FolderUserEnvelope.serializer(), target.readText())
            if (envelope.schemaVersion != FOLDER_USER_SCHEMA_VERSION) {
                unreadable = true
                FolderUserState()
            } else {
                unreadable = false
                FolderUserState(
                    folders = envelope.folders.mapKeys { normalizeAbsolutePath(it.key) },
                    hiddenPaths = envelope.hiddenPaths.mapTo(LinkedHashSet()) { normalizeAbsolutePath(it) },
                    excludedPrefixes = envelope.excludedPrefixes.map { normalizeAbsolutePath(it) },
                )
            }
        } catch (_: Exception) {
            unreadable = true
            FolderUserState()
        }
    }

    companion object {
        const val FILE_NAME = "folders.json"
    }
}

/** In-memory store for JVM tests. */
class MemoryFolderUserStore(
    initial: Map<String, FolderUserRecord> = emptyMap(),
    hiddenPaths: Set<String> = emptySet(),
    excludedPrefixes: List<String> = emptyList(),
) : FolderUserStore {
    private val mutableState = MutableStateFlow(
        FolderUserState(
            folders = initial.mapKeys { normalizeAbsolutePath(it.key) },
            hiddenPaths = hiddenPaths.mapTo(LinkedHashSet()) { normalizeAbsolutePath(it) },
            excludedPrefixes = excludedPrefixes.map { normalizeAbsolutePath(it) },
        ),
    )
    private val recordsState = MutableStateFlow(mutableState.value.folders)

    override val state: StateFlow<FolderUserState> = mutableState.asStateFlow()
    override val records: StateFlow<Map<String, FolderUserRecord>> = recordsState.asStateFlow()

    override fun record(path: String): FolderUserRecord {
        return mutableState.value.folders[normalizeAbsolutePath(path)] ?: FolderUserRecord()
    }

    override fun setPinned(path: String, pinned: Boolean) {
        updateFolder(normalizeAbsolutePath(path)) { it.copy(pinned = pinned) }
    }

    override fun setCustomOrders(orderedPaths: List<String>) {
        val current = mutableState.value
        val folders = current.folders.toMutableMap()
        orderedPaths.forEachIndexed { index, raw ->
            val key = normalizeAbsolutePath(raw)
            folders[key] = (folders[key] ?: FolderUserRecord()).copy(customOrder = index)
        }
        for ((key, value) in folders.toMap()) {
            if (orderedPaths.none { normalizeAbsolutePath(it) == key } && value.customOrder != null) {
                folders[key] = value.copy(customOrder = null)
            }
        }
        publish(current.copy(folders = folders.filterValues { it != FolderUserRecord() }))
    }

    override fun moveCustom(path: String, delta: Int) {
        val key = normalizeAbsolutePath(path)
        val ordered = mutableState.value.folders.entries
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

    override fun setHidden(paths: Collection<String>, hidden: Boolean) {
        val current = mutableState.value
        val next = current.hiddenPaths.toMutableSet()
        for (raw in paths) {
            val key = normalizeAbsolutePath(raw)
            if (hidden) next.add(key) else next.remove(key)
        }
        publish(current.copy(hiddenPaths = next))
    }

    override fun setExcluded(prefixes: Collection<String>, excluded: Boolean) {
        val current = mutableState.value
        val next = current.excludedPrefixes.toMutableList()
        for (raw in prefixes) {
            val key = normalizeAbsolutePath(raw)
            if (excluded) {
                if (key !in next) next.add(key)
            } else {
                next.removeAll { it == key }
            }
        }
        publish(current.copy(excludedPrefixes = next))
    }

    override fun isHidden(path: String): Boolean {
        val key = normalizeAbsolutePath(path)
        val hidden = mutableState.value.hiddenPaths
        if (key in hidden) return true
        return hidden.any { key == it || key.startsWith("$it/") }
    }

    override fun replace(state: FolderUserState) {
        publish(state.normalizedPaths())
    }

    override fun remapPaths(remap: Map<String, String>) {
        if (remap.isEmpty()) return
        val normalized = remap.mapKeys { normalizeAbsolutePath(it.key) }
            .mapValues { normalizeAbsolutePath(it.value) }
        val current = mutableState.value
        val folders = LinkedHashMap<String, FolderUserRecord>()
        for ((path, record) in current.folders) {
            val newPath = rewritePath(path, normalized)
            folders[newPath] = record
        }
        publish(
            FolderUserState(
                folders = folders.filterValues { it != FolderUserRecord() },
                hiddenPaths = current.hiddenPaths.mapTo(LinkedHashSet()) { rewritePath(it, normalized) },
                excludedPrefixes = current.excludedPrefixes.map { rewritePath(it, normalized) }.distinct(),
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

    private fun updateFolder(path: String, transform: (FolderUserRecord) -> FolderUserRecord) {
        val current = mutableState.value
        val folders = current.folders.toMutableMap()
        val existing = folders[path] ?: FolderUserRecord()
        val next = transform(existing)
        if (next == FolderUserRecord()) folders.remove(path) else folders[path] = next
        publish(current.copy(folders = folders))
    }

    private fun publish(state: FolderUserState) {
        mutableState.value = state
        recordsState.value = state.folders
    }
}

internal fun FolderUserState.normalizedPaths(): FolderUserState {
    val folders = linkedMapOf<String, FolderUserRecord>()
    for ((raw, record) in this.folders) {
        val key = normalizeAbsolutePath(raw)
        if (!key.startsWith("/")) continue
        val previous = folders[key]
        folders[key] = if (previous == null) {
            record
        } else {
            previous.copy(
                pinned = previous.pinned || record.pinned,
                customOrder = previous.customOrder ?: record.customOrder,
            )
        }
    }
    return FolderUserState(
        folders = folders.filterValues { it != FolderUserRecord() },
        hiddenPaths = hiddenPaths.map { normalizeAbsolutePath(it) }
            .filter { it.startsWith("/") }
            .toCollection(LinkedHashSet()),
        excludedPrefixes = excludedPrefixes.map { normalizeAbsolutePath(it) }
            .filter { it.startsWith("/") }
            .distinct(),
    )
}

internal val FolderUserJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
}
