package org.fossify.gallery.next.security

import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
internal data class LocksEnvelope(
    val schemaVersion: Int = LOCKS_SCHEMA_VERSION,
    val locks: Map<LockKind, LockConfig> = emptyMap(),
)

interface LockStore {
    val locks: StateFlow<Map<LockKind, LockConfig>>
    fun config(kind: LockKind): LockConfig
    fun set(kind: LockKind, config: LockConfig): Boolean
}

class FileLockStore(
    private val directory: File,
    private val json: Json = LockJson,
) : LockStore {
    private val file get() = File(directory, FILE_NAME)
    private val mutable = MutableStateFlow(load())
    override val locks: StateFlow<Map<LockKind, LockConfig>> = mutable.asStateFlow()

    override fun config(kind: LockKind): LockConfig = mutable.value.lockOf(kind)

    fun reload() {
        mutable.value = load()
    }

    override fun set(kind: LockKind, config: LockConfig): Boolean {
        val canonical = config.canonical() ?: return false
        val next = mutable.value.toMutableMap()
        next[kind] = canonical
        persist(locksOff().toMutableMap().apply { putAll(next) })
        return true
    }

    private fun persist(state: Map<LockKind, LockConfig>) {
        val normalized = locksOff().toMutableMap()
        normalized.putAll(state.mapValues { it.value.canonical() ?: LockConfig() })
        mutable.value = normalized
        directory.mkdirs()
        val payload = json.encodeToString(
            LocksEnvelope.serializer(),
            LocksEnvelope(
                schemaVersion = LOCKS_SCHEMA_VERSION,
                locks = LockKind.entries.associateWith { normalized.getValue(it) },
            ),
        )
        val tmp = File(directory, "$FILE_NAME.tmp")
        tmp.writeText(payload)
        if (!tmp.renameTo(file)) {
            file.writeText(payload)
            tmp.delete()
        }
    }

    private fun load(): Map<LockKind, LockConfig> {
        if (!file.isFile) return locksOff()
        return try {
            val envelope = json.decodeFromString(LocksEnvelope.serializer(), file.readText())
            if (envelope.schemaVersion != LOCKS_SCHEMA_VERSION) {
                locksOff()
            } else {
                val normalized = locksOff().toMutableMap()
                for ((kind, config) in envelope.locks) {
                    normalized[kind] = config.canonical() ?: LockConfig()
                }
                normalized
            }
        } catch (_: Exception) {
            locksOff()
        }
    }

    companion object {
        const val FILE_NAME = "locks.json"
    }
}

internal val LockJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
}
