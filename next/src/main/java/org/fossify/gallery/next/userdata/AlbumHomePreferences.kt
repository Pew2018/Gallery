package org.fossify.gallery.next.userdata

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.fossify.gallery.next.browse.AlbumLayout
import org.fossify.gallery.next.browse.AlbumSortMode
import org.fossify.gallery.next.browse.defaultAlbumSortDescending
import org.fossify.gallery.next.browse.DEFAULT_NAV_SLOTS
import org.fossify.gallery.next.browse.HomeNavSlot
import org.fossify.gallery.next.browse.encodeNavSlots
import org.fossify.gallery.next.browse.sanitizeNavSlots

data class AlbumHomePrefs(
    val layout: AlbumLayout = AlbumLayout.Grid,
    val columnsPortrait: Int = 3,
    val columnsLandscape: Int = 5,
    val sort: AlbumSortMode = AlbumSortMode.Name,
    val sortDescending: Boolean = false,
    val randomSeed: Long = 0L,
    val navSlots: List<HomeNavSlot> = DEFAULT_NAV_SLOTS,
)

class AlbumHomePreferences(
    private val dataStore: DataStore<Preferences>,
) {
    val prefs: Flow<AlbumHomePrefs> = dataStore.data.map { it.toAlbumHomePrefs() }

    suspend fun setLayout(layout: AlbumLayout) {
        dataStore.edit { it[KEY_LAYOUT] = layout.name }
    }

    suspend fun setColumnsPortrait(columns: Int) {
        dataStore.edit { it[KEY_COLUMNS_PORTRAIT] = columns.coerceIn(MIN_COLUMNS, MAX_COLUMNS) }
    }

    suspend fun setColumnsLandscape(columns: Int) {
        dataStore.edit { it[KEY_COLUMNS_LANDSCAPE] = columns.coerceIn(MIN_COLUMNS, MAX_COLUMNS) }
    }

    suspend fun setSort(sort: AlbumSortMode, descending: Boolean = defaultDescending(sort)) {
        dataStore.edit {
            it[KEY_SORT] = sort.name
            it[KEY_SORT_DESCENDING] = descending
            if (sort == AlbumSortMode.Random && (it[KEY_RANDOM_SEED] ?: 0L) == 0L) {
                it[KEY_RANDOM_SEED] = System.currentTimeMillis()
            }
        }
    }

    /** Reshuffle only when the user explicitly picks Random again. */
    suspend fun reshuffleRandom() {
        dataStore.edit {
            it[KEY_SORT] = AlbumSortMode.Random.name
            it[KEY_SORT_DESCENDING] = false
            it[KEY_RANDOM_SEED] = System.currentTimeMillis()
        }
    }

    suspend fun setNavSlots(slots: List<HomeNavSlot>) {
        dataStore.edit { it[KEY_NAV_SLOTS] = encodeNavSlots(slots) }
    }

    /**
     * Replaces navigation and sort. Layout, columns, and the random seed are written
     * only when the backup actually contains them, so an older file leaves those alone.
     */
    suspend fun importTransfer(
        navSlots: List<HomeNavSlot>,
        sort: AlbumSortMode,
        descending: Boolean,
        layout: AlbumLayout?,
        columnsPortrait: Int?,
        columnsLandscape: Int?,
        randomSeed: Long?,
    ) {
        dataStore.edit {
            it[KEY_NAV_SLOTS] = encodeNavSlots(navSlots)
            it[KEY_SORT] = sort.name
            it[KEY_SORT_DESCENDING] = descending
            if (layout != null) it[KEY_LAYOUT] = layout.name
            if (columnsPortrait != null) {
                it[KEY_COLUMNS_PORTRAIT] = columnsPortrait.coerceIn(MIN_COLUMNS, MAX_COLUMNS)
            }
            if (columnsLandscape != null) {
                it[KEY_COLUMNS_LANDSCAPE] = columnsLandscape.coerceIn(MIN_COLUMNS, MAX_COLUMNS)
            }
            if (randomSeed != null) it[KEY_RANDOM_SEED] = randomSeed
        }
    }

    companion object {
        const val DATASTORE_NAME = "album_home"
        const val MIN_COLUMNS = 2
        const val MAX_COLUMNS = 6
        const val DEFAULT_COLUMNS_PORTRAIT = 3
        const val DEFAULT_COLUMNS_LANDSCAPE = 5

        val KEY_LAYOUT = stringPreferencesKey("layout")
        val KEY_COLUMNS_PORTRAIT = intPreferencesKey("columns_portrait")
        val KEY_COLUMNS_LANDSCAPE = intPreferencesKey("columns_landscape")
        val KEY_SORT = stringPreferencesKey("sort")
        val KEY_SORT_DESCENDING = booleanPreferencesKey("sort_descending")
        val KEY_RANDOM_SEED = longPreferencesKey("random_seed")
        val KEY_NAV_SLOTS = stringPreferencesKey("nav_slots")
    }
}

fun Preferences.toAlbumHomePrefs(): AlbumHomePrefs {
    val sort = runCatching {
        AlbumSortMode.valueOf(this[AlbumHomePreferences.KEY_SORT] ?: AlbumSortMode.Name.name)
    }.getOrDefault(AlbumSortMode.Name)
    val layout = runCatching {
        AlbumLayout.valueOf(this[AlbumHomePreferences.KEY_LAYOUT] ?: AlbumLayout.Grid.name)
    }.getOrDefault(AlbumLayout.Grid)
    val descending = this[AlbumHomePreferences.KEY_SORT_DESCENDING]
        ?: defaultDescending(sort)
    return AlbumHomePrefs(
        layout = layout,
        columnsPortrait = (this[AlbumHomePreferences.KEY_COLUMNS_PORTRAIT]
            ?: AlbumHomePreferences.DEFAULT_COLUMNS_PORTRAIT)
            .coerceIn(AlbumHomePreferences.MIN_COLUMNS, AlbumHomePreferences.MAX_COLUMNS),
        columnsLandscape = (this[AlbumHomePreferences.KEY_COLUMNS_LANDSCAPE]
            ?: AlbumHomePreferences.DEFAULT_COLUMNS_LANDSCAPE)
            .coerceIn(AlbumHomePreferences.MIN_COLUMNS, AlbumHomePreferences.MAX_COLUMNS),
        sort = sort,
        sortDescending = descending,
        randomSeed = this[AlbumHomePreferences.KEY_RANDOM_SEED] ?: 0L,
        navSlots = sanitizeNavSlots(
            (this[AlbumHomePreferences.KEY_NAV_SLOTS] ?: "").split(','),
        ),
    )
}

fun defaultDescending(sort: AlbumSortMode): Boolean = defaultAlbumSortDescending(sort)

fun MutablePreferences.applyAlbumHomePrefs(prefs: AlbumHomePrefs) {
    this[AlbumHomePreferences.KEY_LAYOUT] = prefs.layout.name
    this[AlbumHomePreferences.KEY_COLUMNS_PORTRAIT] = prefs.columnsPortrait
    this[AlbumHomePreferences.KEY_COLUMNS_LANDSCAPE] = prefs.columnsLandscape
    this[AlbumHomePreferences.KEY_SORT] = prefs.sort.name
    this[AlbumHomePreferences.KEY_SORT_DESCENDING] = prefs.sortDescending
    this[AlbumHomePreferences.KEY_RANDOM_SEED] = prefs.randomSeed
    this[AlbumHomePreferences.KEY_NAV_SLOTS] = encodeNavSlots(prefs.navSlots)
}
