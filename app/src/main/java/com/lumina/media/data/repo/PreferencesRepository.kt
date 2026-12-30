package com.lumina.media.data.repo

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "lumina_prefs")

data class UserPrefs(
    val darkTheme: Boolean = true,
    val dynamicColors: Boolean = false,
    val galleryColumns: Int = 3,
    val showHiddenFiles: Boolean = false,
    val highQualityExport: Boolean = true,
    val favoriteUris: Set<String> = emptySet()
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val DYNAMIC_COLORS = booleanPreferencesKey("dynamic_colors")
        val GALLERY_COLS = intPreferencesKey("gallery_cols")
        val SHOW_HIDDEN = booleanPreferencesKey("show_hidden")
        val HIGH_QUALITY_EXPORT = booleanPreferencesKey("hq_export")
        val FAVORITES = stringSetPreferencesKey("favorite_uris")
    }

    val prefs: Flow<UserPrefs> = context.dataStore.data.map { p ->
        UserPrefs(
            darkTheme = p[Keys.DARK_THEME] ?: true,
            dynamicColors = p[Keys.DYNAMIC_COLORS] ?: false,
            galleryColumns = (p[Keys.GALLERY_COLS] ?: 3).coerceIn(2, 5),
            showHiddenFiles = p[Keys.SHOW_HIDDEN] ?: false,
            highQualityExport = p[Keys.HIGH_QUALITY_EXPORT] ?: true,
            favoriteUris = p[Keys.FAVORITES] ?: emptySet()
        )
    }

    suspend fun setDarkTheme(value: Boolean) = context.dataStore.edit { it[Keys.DARK_THEME] = value }
    suspend fun setDynamicColors(value: Boolean) = context.dataStore.edit { it[Keys.DYNAMIC_COLORS] = value }
    suspend fun setGalleryColumns(cols: Int) = context.dataStore.edit { it[Keys.GALLERY_COLS] = cols.coerceIn(2, 5) }
    suspend fun setShowHidden(value: Boolean) = context.dataStore.edit { it[Keys.SHOW_HIDDEN] = value }
    suspend fun setHighQualityExport(value: Boolean) = context.dataStore.edit { it[Keys.HIGH_QUALITY_EXPORT] = value }

    suspend fun toggleFavorite(uriString: String) = context.dataStore.edit { p ->
        val set = (p[Keys.FAVORITES] ?: emptySet()).toMutableSet()
        if (!set.add(uriString)) set.remove(uriString)
        p[Keys.FAVORITES] = set
    }
}
