package org.fossify.gallery.next.userdata

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.fossify.gallery.next.browse.AlbumLayout
import org.fossify.gallery.next.browse.ContentGroupMode
import org.fossify.gallery.next.browse.ContentShortcutAction
import org.fossify.gallery.next.browse.ContentSortMode
import org.fossify.gallery.next.browse.DEFAULT_CONTENT_SHORTCUTS
import org.fossify.gallery.next.browse.encodeContentShortcuts
import org.fossify.gallery.next.browse.isSyntheticContentKey
import org.fossify.gallery.next.browse.parseContentShortcuts
import org.fossify.gallery.next.browse.sanitizeContentShortcutsForSave
import org.fossify.gallery.next.index.MediaKind
import org.fossify.gallery.next.index.normalizeAbsolutePath

data class ContentViewPrefs(
    val sort: ContentSortMode = ContentSortMode.DateModified,
    val sortDescending: Boolean = true,
    val randomSeed: Long = 0L,
    val groupMode: ContentGroupMode = ContentGroupMode.ModifiedDay,
    val reverseGroups: Boolean = false,
    val showCount: Boolean = true,
    val layout: AlbumLayout = AlbumLayout.Grid,
    val columnsPortrait: Int = 3,
    val columnsLandscape: Int = 5,
    val showFileName: Boolean = false,
    val filterKinds: Set<MediaKind> = emptySet(),
    val shortcuts: List<ContentShortcutAction> = DEFAULT_CONTENT_SHORTCUTS,
)

class ContentViewPreferences(
    private val dataStore: DataStore<Preferences>,
) {
    fun prefsFor(folderKey: String): Flow<ContentViewPrefs> {
        val key = encodeFolderKey(folderKey)
        return dataStore.data.map { it.toContentViewPrefs(key) }
    }

    suspend fun setSort(folderKey: String, sort: ContentSortMode, descending: Boolean) {
        val prefix = encodeFolderKey(folderKey)
        dataStore.edit {
            it[stringPreferencesKey("${prefix}_sort")] = sort.name
            it[booleanPreferencesKey("${prefix}_sort_desc")] = descending
            if (sort == ContentSortMode.Random && (it[longPreferencesKey("${prefix}_seed")] ?: 0L) == 0L) {
                it[longPreferencesKey("${prefix}_seed")] = System.currentTimeMillis()
            }
        }
    }

    suspend fun reshuffleRandom(folderKey: String) {
        val prefix = encodeFolderKey(folderKey)
        dataStore.edit {
            it[stringPreferencesKey("${prefix}_sort")] = ContentSortMode.Random.name
            it[booleanPreferencesKey("${prefix}_sort_desc")] = false
            it[longPreferencesKey("${prefix}_seed")] = System.currentTimeMillis()
        }
    }

    suspend fun setGroupMode(folderKey: String, mode: ContentGroupMode) {
        val prefix = encodeFolderKey(folderKey)
        dataStore.edit { it[stringPreferencesKey("${prefix}_group")] = mode.name }
    }

    suspend fun setReverseGroups(folderKey: String, reverse: Boolean) {
        val prefix = encodeFolderKey(folderKey)
        dataStore.edit { it[booleanPreferencesKey("${prefix}_group_rev")] = reverse }
    }

    suspend fun setShowCount(folderKey: String, show: Boolean) {
        val prefix = encodeFolderKey(folderKey)
        dataStore.edit { it[booleanPreferencesKey("${prefix}_show_count")] = show }
    }

    suspend fun setLayout(folderKey: String, layout: AlbumLayout) {
        val prefix = encodeFolderKey(folderKey)
        dataStore.edit { it[stringPreferencesKey("${prefix}_layout")] = layout.name }
    }

    suspend fun setColumnsPortrait(folderKey: String, columns: Int) {
        val prefix = encodeFolderKey(folderKey)
        dataStore.edit {
            it[intPreferencesKey("${prefix}_cols_p")] =
                columns.coerceIn(AlbumHomePreferences.MIN_COLUMNS, AlbumHomePreferences.MAX_COLUMNS)
        }
    }

    suspend fun setColumnsLandscape(folderKey: String, columns: Int) {
        val prefix = encodeFolderKey(folderKey)
        dataStore.edit {
            it[intPreferencesKey("${prefix}_cols_l")] =
                columns.coerceIn(AlbumHomePreferences.MIN_COLUMNS, AlbumHomePreferences.MAX_COLUMNS)
        }
    }

    suspend fun setShowFileName(folderKey: String, show: Boolean) {
        val prefix = encodeFolderKey(folderKey)
        dataStore.edit { it[booleanPreferencesKey("${prefix}_show_name")] = show }
    }

    suspend fun setFilterKinds(folderKey: String, kinds: Set<MediaKind>) {
        val prefix = encodeFolderKey(folderKey)
        dataStore.edit {
            it[stringPreferencesKey("${prefix}_filter")] =
                kinds.sortedBy { k -> k.ordinal }.joinToString(",") { k -> k.name }
        }
    }

    /**
     * Persists at most [org.fossify.gallery.next.browse.MAX_CONTENT_SHORTCUTS] shortcuts.
     * Returns false and writes nothing when [actions] has more than five distinct entries.
     */
    suspend fun setShortcuts(folderKey: String, actions: List<ContentShortcutAction>): Boolean {
        val sanitized = sanitizeContentShortcutsForSave(actions) ?: return false
        val prefix = encodeFolderKey(folderKey)
        dataStore.edit {
            it[stringPreferencesKey("${prefix}_shortcuts")] = encodeContentShortcuts(sanitized)
        }
        return true
    }

    suspend fun resetShortcuts(folderKey: String) {
        val prefix = encodeFolderKey(folderKey)
        dataStore.edit { it.remove(stringPreferencesKey("${prefix}_shortcuts")) }
    }

    companion object {
        const val DATASTORE_NAME = "content_view"
        /** DataStore suffix for per-folder shortcut list; frozen in contracts. */
        const val SHORTCUTS_KEY_SUFFIX = "shortcuts"
    }
}

fun encodeFolderKey(folderKey: String): String {
    val raw = if (isSyntheticContentKey(folderKey)) {
        folderKey
    } else {
        normalizeAbsolutePath(folderKey)
    }
    return URLEncoder.encode(raw, StandardCharsets.UTF_8)
}

fun decodeFolderKey(encoded: String): String =
    URLDecoder.decode(encoded, StandardCharsets.UTF_8)

fun Preferences.toContentViewPrefs(encodedKey: String): ContentViewPrefs {
    fun sk(suffix: String) = stringPreferencesKey("${encodedKey}_$suffix")
    fun bk(suffix: String) = booleanPreferencesKey("${encodedKey}_$suffix")
    fun ik(suffix: String) = intPreferencesKey("${encodedKey}_$suffix")
    fun lk(suffix: String) = longPreferencesKey("${encodedKey}_$suffix")

    val sort = runCatching {
        ContentSortMode.valueOf(this[sk("sort")] ?: ContentSortMode.DateModified.name)
    }.getOrDefault(ContentSortMode.DateModified)
    val group = runCatching {
        ContentGroupMode.valueOf(this[sk("group")] ?: ContentGroupMode.ModifiedDay.name)
    }.getOrDefault(ContentGroupMode.ModifiedDay)
    val layout = runCatching {
        AlbumLayout.valueOf(this[sk("layout")] ?: AlbumLayout.Grid.name)
    }.getOrDefault(AlbumLayout.Grid)
    val filterRaw = this[sk("filter")].orEmpty()
    val kinds = if (filterRaw.isBlank()) {
        emptySet()
    } else {
        filterRaw.split(',')
            .mapNotNull { runCatching { MediaKind.valueOf(it) }.getOrNull() }
            .toSet()
    }
    return ContentViewPrefs(
        sort = sort,
        sortDescending = this[bk("sort_desc")] ?: (sort != ContentSortMode.Name && sort != ContentSortMode.Path && sort != ContentSortMode.NameNumeric && sort != ContentSortMode.PathNumeric),
        randomSeed = this[lk("seed")] ?: 0L,
        groupMode = group,
        reverseGroups = this[bk("group_rev")] ?: false,
        showCount = this[bk("show_count")] ?: true,
        layout = layout,
        columnsPortrait = (this[ik("cols_p")] ?: 3)
            .coerceIn(AlbumHomePreferences.MIN_COLUMNS, AlbumHomePreferences.MAX_COLUMNS),
        columnsLandscape = (this[ik("cols_l")] ?: 5)
            .coerceIn(AlbumHomePreferences.MIN_COLUMNS, AlbumHomePreferences.MAX_COLUMNS),
        showFileName = this[bk("show_name")] ?: false,
        filterKinds = kinds,
        shortcuts = parseContentShortcuts(this[sk("shortcuts")]),
    )
}

/** Pure helper for tests: encode two keys and show they differ. */
fun contentPrefKeyPrefix(folderKey: String): String = encodeFolderKey(folderKey)
