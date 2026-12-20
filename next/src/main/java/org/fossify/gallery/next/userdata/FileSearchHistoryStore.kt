package org.fossify.gallery.next.userdata

import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

const val SEARCH_HISTORY_SCHEMA_VERSION = 1
const val MAX_SEARCH_HISTORY = 8

@Serializable
internal data class SearchHistoryEnvelope(
    val schemaVersion: Int = SEARCH_HISTORY_SCHEMA_VERSION,
    val recent: List<String> = emptyList(),
)

/** Last few committed search queries, stored as a small JSON file in userdata. */
class FileSearchHistoryStore(
    private val directory: File,
    private val json: Json = Json { ignoreUnknownKeys = true },
) {
    private val file get() = File(directory, FILE_NAME)
    private val mutable = MutableStateFlow(load())
    val state: StateFlow<List<String>> = mutable.asStateFlow()

    fun record(query: String) {
        val cleaned = query.trim()
        if (cleaned.isEmpty()) return
        val next = buildList {
            add(cleaned)
            current().forEach { existing ->
                if (!existing.equals(cleaned, ignoreCase = true) && size < MAX_SEARCH_HISTORY) add(existing)
            }
        }
        if (next == current()) return
        persist(next)
    }

    fun remove(query: String) {
        val next = current().filterNot { it == query }
        if (next.size == current().size) return
        persist(next)
    }

    fun clear() {
        if (current().isEmpty()) return
        persist(emptyList())
    }

    fun reload() {
        mutable.value = load()
    }

    private fun current(): List<String> = mutable.value

    private fun persist(next: List<String>) {
        mutable.value = next
        directory.mkdirs()
        val payload = json.encodeToString(
            SearchHistoryEnvelope.serializer(),
            SearchHistoryEnvelope(recent = next),
        )
        val tmp = File(directory, "$FILE_NAME.tmp")
        tmp.writeText(payload)
        if (!tmp.renameTo(file)) {
            file.writeText(payload)
            tmp.delete()
        }
    }

    private fun load(): List<String> {
        if (!file.isFile) return emptyList()
        return try {
            val envelope = json.decodeFromString(SearchHistoryEnvelope.serializer(), file.readText())
            if (envelope.schemaVersion != SEARCH_HISTORY_SCHEMA_VERSION) {
                emptyList()
            } else {
                envelope.recent.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(MAX_SEARCH_HISTORY)
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    companion object {
        const val FILE_NAME = "search_history.json"
    }
}
