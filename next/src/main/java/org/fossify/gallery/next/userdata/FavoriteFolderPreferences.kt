package org.fossify.gallery.next.userdata

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.fossify.gallery.next.browse.AlbumLayout

/**
 * Grid or list, and column counts, for favorite folders only.
 * Album home and the favorite-photo grid keep their own keys.
 */
data class FavoriteFolderPrefs(
    val layout: AlbumLayout = AlbumLayout.Grid,
    val columnsPortrait: Int = FavoriteFolderPreferences.DEFAULT_COLUMNS_PORTRAIT,
    val columnsLandscape: Int = FavoriteFolderPreferences.DEFAULT_COLUMNS_LANDSCAPE,
)

class FavoriteFolderPreferences(
    private val dataStore: DataStore<Preferences>,
) {
    val prefs: Flow<FavoriteFolderPrefs> = dataStore.data.map { it.toFavoriteFolderPrefs() }

    suspend fun setLayout(layout: AlbumLayout) {
        dataStore.edit { it[KEY_LAYOUT] = layout.name }
    }

    suspend fun setColumnsPortrait(columns: Int) {
        dataStore.edit { it[KEY_COLUMNS_PORTRAIT] = columns.coerceIn(MIN_COLUMNS, MAX_COLUMNS) }
    }

    suspend fun setColumnsLandscape(columns: Int) {
        dataStore.edit { it[KEY_COLUMNS_LANDSCAPE] = columns.coerceIn(MIN_COLUMNS, MAX_COLUMNS) }
    }

    suspend fun replace(prefs: FavoriteFolderPrefs) {
        dataStore.edit {
            it[KEY_LAYOUT] = prefs.layout.name
            it[KEY_COLUMNS_PORTRAIT] = prefs.columnsPortrait.coerceIn(MIN_COLUMNS, MAX_COLUMNS)
            it[KEY_COLUMNS_LANDSCAPE] = prefs.columnsLandscape.coerceIn(MIN_COLUMNS, MAX_COLUMNS)
        }
    }

    companion object {
        const val DATASTORE_NAME = "favorite_folder_view"
        const val MIN_COLUMNS = 2
        const val MAX_COLUMNS = 6
        const val DEFAULT_COLUMNS_PORTRAIT = 3
        const val DEFAULT_COLUMNS_LANDSCAPE = 5

        val KEY_LAYOUT = stringPreferencesKey("layout")
        val KEY_COLUMNS_PORTRAIT = intPreferencesKey("columns_portrait")
        val KEY_COLUMNS_LANDSCAPE = intPreferencesKey("columns_landscape")
    }
}

fun Preferences.toFavoriteFolderPrefs(): FavoriteFolderPrefs {
    val layout = runCatching {
        AlbumLayout.valueOf(this[FavoriteFolderPreferences.KEY_LAYOUT] ?: AlbumLayout.Grid.name)
    }.getOrDefault(AlbumLayout.Grid)
    return FavoriteFolderPrefs(
        layout = layout,
        columnsPortrait = (this[FavoriteFolderPreferences.KEY_COLUMNS_PORTRAIT]
            ?: FavoriteFolderPreferences.DEFAULT_COLUMNS_PORTRAIT)
            .coerceIn(FavoriteFolderPreferences.MIN_COLUMNS, FavoriteFolderPreferences.MAX_COLUMNS),
        columnsLandscape = (this[FavoriteFolderPreferences.KEY_COLUMNS_LANDSCAPE]
            ?: FavoriteFolderPreferences.DEFAULT_COLUMNS_LANDSCAPE)
            .coerceIn(FavoriteFolderPreferences.MIN_COLUMNS, FavoriteFolderPreferences.MAX_COLUMNS),
    )
}
