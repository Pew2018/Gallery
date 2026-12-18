package org.fossify.gallery.next.security

import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive

/** Schema 2 on disk: one credential, plus the locks that ask for it. */
@Serializable
internal data class LocksEnvelope(
    val schemaVersion: Int = LOCKS_SCHEMA_VERSION,
    val credential: LockConfig = LockConfig(),
    val enabled: List<LockKind> = emptyList(),
    val mergedFromSeparateSecrets: Boolean = false,
)

/** Schema 1 on disk: a separate config for each lock. */
@Serializable
internal data class LocksEnvelopeV1(
    val schemaVersion: Int = LOCKS_SCHEMA_V1,
    val locks: Map<LockKind, LockConfig> = emptyMap(),
)

internal data class StoredLocks(
    val credential: LockConfig = LockConfig(),
    val enabled: Set<LockKind> = emptySet(),
    val mergedFromSeparateSecrets: Boolean = false,
) {
    /** Enabled kinds share [credential]. Disabled kinds and a missing credential are Off. */
    fun project(): Map<LockKind, LockConfig> {
        if (!credential.isEngaged) return locksOff()
        return LockKind.entries.associateWith { kind ->
            if (kind in enabled) credential else LockConfig()
        }
    }
}

internal sealed class ParsedLocks {
    data class Schema1(val locks: Map<LockKind, LockConfig>) : ParsedLocks()
    data class Schema2(val stored: StoredLocks) : ParsedLocks()
}

/**
 * Accepts schema 1 and schema 2. A version-1 file without a `locks` object is the
 * older foreign shape and is rejected so it is left on disk untouched.
 * Returns null for corrupt JSON or any other schema.
 */
internal fun parseLocksText(text: String, json: Json = LockJson): ParsedLocks? {
    return try {
        val element = json.parseToJsonElement(text)
        val obj = element as? JsonObject ?: return null
        val version = obj["schemaVersion"]?.jsonPrimitive?.intOrNull ?: return null
        when (version) {
            LOCKS_SCHEMA_V1 -> {
                val locksElement = obj["locks"] ?: return null
                if (locksElement !is JsonObject) return null
                val envelope = json.decodeFromJsonElement(LocksEnvelopeV1.serializer(), element)
                ParsedLocks.Schema1(envelope.locks)
            }
            LOCKS_SCHEMA_VERSION -> {
                val envelope = json.decodeFromJsonElement(LocksEnvelope.serializer(), element)
                ParsedLocks.Schema2(
                    StoredLocks(
                        credential = envelope.credential,
                        enabled = envelope.enabled.toSet(),
                        mergedFromSeparateSecrets = envelope.mergedFromSeparateSecrets,
                    ),
                )
            }
            else -> null
        }
    } catch (_: Exception) {
        null
    }
}

internal fun normalizeStored(raw: StoredLocks): StoredLocks {
    val credential = raw.credential.canonical()?.takeIf { it.isEngaged } ?: LockConfig()
    if (!credential.isEngaged) {
        return StoredLocks(mergedFromSeparateSecrets = raw.mergedFromSeparateSecrets)
    }
    return StoredLocks(
        credential = credential,
        enabled = LockKind.entries.filter { it in raw.enabled }.toSet(),
        mergedFromSeparateSecrets = raw.mergedFromSeparateSecrets,
    )
}

/**
 * Engaged schema-1 locks stay enabled and share one secret.
 * Prefer the App lock when it is engaged; otherwise the first engaged kind in enum order.
 * Different secrets set [StoredLocks.mergedFromSeparateSecrets].
 */
internal fun migrateSchema1(locks: Map<LockKind, LockConfig>): StoredLocks {
    val normalized = LockKind.entries.associateWith { kind ->
        locks[kind]?.canonical() ?: LockConfig()
    }
    val engaged = LockKind.entries.filter { normalized.getValue(it).isEngaged }
    if (engaged.isEmpty()) return StoredLocks()
    val chosen = if (LockKind.App in engaged) LockKind.App else engaged.first()
    val credential = normalized.getValue(chosen)
    val merged = engaged.any { normalized.getValue(it) != credential }
    return StoredLocks(
        credential = credential,
        enabled = engaged.toSet(),
        mergedFromSeparateSecrets = merged,
    )
}

interface LockStore {
    /** Enabled locks carry the shared credential. Disabled locks are Off. */
    val locks: StateFlow<Map<LockKind, LockConfig>>
    val credential: StateFlow<LockConfig>
    val showMergedNote: StateFlow<Boolean>
    fun config(kind: LockKind): LockConfig

    /** Saves the shared secret. Fails when [config] is Off or not canonical. */
    fun setCredential(config: LockConfig): Boolean

    /** Fails when there is no credential. Does not change the secret. */
    fun setEnabled(kind: LockKind, on: Boolean): Boolean

    /** Drops the secret and turns every switch off. */
    fun clearCredential()
    fun acknowledgeMergedNote()

    /** True when the file on disk could not be read and must not be overwritten. */
    fun isUnreadable(): Boolean = false
}

class FileLockStore(
    private val directory: File,
    private val json: Json = LockJson,
) : LockStore {
    private val file get() = File(directory, FILE_NAME)
    private var stored = StoredLocks()
    private var unreadable = false
    private val locksMutable = MutableStateFlow(locksOff())
    private val credentialMutable = MutableStateFlow(LockConfig())
    private val mergedMutable = MutableStateFlow(false)

    override val locks: StateFlow<Map<LockKind, LockConfig>> = locksMutable.asStateFlow()
    override val credential: StateFlow<LockConfig> = credentialMutable.asStateFlow()
    override val showMergedNote: StateFlow<Boolean> = mergedMutable.asStateFlow()

    init {
        applyLoaded(readFromDisk())
    }

    override fun config(kind: LockKind): LockConfig = stored.project().lockOf(kind)

    fun reload() {
        applyLoaded(readFromDisk())
    }

    override fun isUnreadable(): Boolean = unreadable

    override fun setCredential(config: LockConfig): Boolean {
        if (unreadable) return false
        val canonical = config.canonical() ?: return false
        if (!canonical.isEngaged) return false
        if (stored.credential == canonical) return true
        publish(stored.copy(credential = canonical))
        return true
    }

    override fun setEnabled(kind: LockKind, on: Boolean): Boolean {
        if (unreadable) return false
        if (!stored.credential.isEngaged) return false
        val enabled = if (on) stored.enabled + kind else stored.enabled - kind
        if (enabled == stored.enabled) return true
        publish(stored.copy(enabled = enabled))
        return true
    }

    override fun clearCredential() {
        if (unreadable) return
        if (!stored.credential.isEngaged && stored.enabled.isEmpty()) return
        publish(stored.copy(credential = LockConfig(), enabled = emptySet()))
    }

    override fun acknowledgeMergedNote() {
        if (unreadable) return
        if (!stored.mergedFromSeparateSecrets) return
        publish(stored.copy(mergedFromSeparateSecrets = false))
    }

    private fun publish(state: StoredLocks) {
        if (unreadable) return
        val normalized = normalizeStored(state)
        stored = normalized
        locksMutable.value = normalized.project()
        credentialMutable.value = normalized.credential
        mergedMutable.value = normalized.mergedFromSeparateSecrets
        writeFile(normalized)
    }

    private fun applyLoaded(state: StoredLocks) {
        stored = state
        locksMutable.value = state.project()
        credentialMutable.value = state.credential
        mergedMutable.value = state.mergedFromSeparateSecrets
    }

    private fun readFromDisk(): StoredLocks {
        if (!file.isFile) {
            unreadable = false
            return StoredLocks()
        }
        val text = try {
            file.readText()
        } catch (_: Exception) {
            unreadable = true
            return StoredLocks()
        }
        return when (val parsed = parseLocksText(text, json)) {
            null -> {
                unreadable = true
                StoredLocks()
            }
            is ParsedLocks.Schema1 -> {
                unreadable = false
                val migrated = migrateSchema1(parsed.locks)
                writeFile(migrated)
                migrated
            }
            is ParsedLocks.Schema2 -> {
                unreadable = false
                val normalized = normalizeStored(parsed.stored)
                if (normalized != parsed.stored) writeFile(normalized)
                normalized
            }
        }
    }

    private fun writeFile(state: StoredLocks) {
        if (unreadable) return
        val normalized = normalizeStored(state)
        directory.mkdirs()
        val payload = json.encodeToString(
            LocksEnvelope.serializer(),
            LocksEnvelope(
                schemaVersion = LOCKS_SCHEMA_VERSION,
                credential = normalized.credential,
                enabled = LockKind.entries.filter { it in normalized.enabled },
                mergedFromSeparateSecrets = normalized.mergedFromSeparateSecrets,
            ),
        )
        val tmp = File(directory, "$FILE_NAME.tmp")
        tmp.writeText(payload)
        if (!tmp.renameTo(file)) {
            file.writeText(payload)
            tmp.delete()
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
