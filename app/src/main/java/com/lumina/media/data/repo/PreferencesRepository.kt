package com.lumina.media.data.repo

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.lumina.media.core.theme.AppFont
import com.lumina.media.core.theme.AppFontScale
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "lumina_prefs")

enum class MediaViewMode(val label: String) {
    GRID("Grid"),
    LIST("List")
}

enum class MediaSortBy(val label: String) {
    DATE_DESC("Newest"),
    DATE_ASC("Oldest"),
    NAME_ASC("Name A–Z"),
    NAME_DESC("Name Z–A"),
    SIZE_DESC("Largest"),
    SIZE_ASC("Smallest"),
    DURATION_DESC("Longest")
}

enum class FileSortBy(val label: String) {
    NAME_ASC("Name A–Z"),
    NAME_DESC("Name Z–A"),
    DATE_DESC("Newest"),
    DATE_ASC("Oldest"),
    SIZE_DESC("Largest"),
    SIZE_ASC("Smallest"),
    TYPE("Type")
}

data class UserPrefs(
    val darkTheme: Boolean = true,
    val dynamicColors: Boolean = false,
    val appFont: AppFont = AppFont.GOOGLE_SANS,
    val fontScale: AppFontScale = AppFontScale.DEFAULT,
    val galleryColumns: Int = 3,
    val photoViewMode: MediaViewMode = MediaViewMode.GRID,
    val photoSort: MediaSortBy = MediaSortBy.DATE_DESC,
    val fileViewMode: MediaViewMode = MediaViewMode.LIST,
    val fileSort: FileSortBy = FileSortBy.NAME_ASC,
    val musicViewMode: MediaViewMode = MediaViewMode.LIST,
    val musicSort: MediaSortBy = MediaSortBy.DATE_DESC,
    val showHiddenFiles: Boolean = false,
    val highQualityExport: Boolean = true,
    val favoriteUris: Set<String> = emptySet()
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val DYNAMIC_COLORS = booleanPreferencesKey("dynamic_colors")
        val APP_FONT = stringPreferencesKey("app_font")
        val FONT_SCALE = stringPreferencesKey("font_scale")
        val GALLERY_COLS = intPreferencesKey("gallery_cols")
        val PHOTO_VIEW = stringPreferencesKey("photo_view")
        val PHOTO_SORT = stringPreferencesKey("photo_sort")
        val FILE_VIEW = stringPreferencesKey("file_view")
        val FILE_SORT = stringPreferencesKey("file_sort")
        val MUSIC_VIEW = stringPreferencesKey("music_view")
        val MUSIC_SORT = stringPreferencesKey("music_sort")
        val SHOW_HIDDEN = booleanPreferencesKey("show_hidden")
        val HIGH_QUALITY_EXPORT = booleanPreferencesKey("hq_export")
        val FAVORITES = stringSetPreferencesKey("favorite_uris")
    }

    val prefs: Flow<UserPrefs> = context.dataStore.data.map { p ->
        UserPrefs(
            darkTheme = p[Keys.DARK_THEME] ?: true,
            dynamicColors = p[Keys.DYNAMIC_COLORS] ?: false,
            appFont = runCatching { AppFont.valueOf(p[Keys.APP_FONT] ?: "GOOGLE_SANS") }.getOrDefault(AppFont.GOOGLE_SANS),
            fontScale = runCatching { AppFontScale.valueOf(p[Keys.FONT_SCALE] ?: "DEFAULT") }.getOrDefault(AppFontScale.DEFAULT),
            galleryColumns = (p[Keys.GALLERY_COLS] ?: 3).coerceIn(2, 5),
            photoViewMode = runCatching { MediaViewMode.valueOf(p[Keys.PHOTO_VIEW] ?: "GRID") }.getOrDefault(MediaViewMode.GRID),
            photoSort = runCatching { MediaSortBy.valueOf(p[Keys.PHOTO_SORT] ?: "DATE_DESC") }.getOrDefault(MediaSortBy.DATE_DESC),
            fileViewMode = runCatching { MediaViewMode.valueOf(p[Keys.FILE_VIEW] ?: "LIST") }.getOrDefault(MediaViewMode.LIST),
            fileSort = runCatching { FileSortBy.valueOf(p[Keys.FILE_SORT] ?: "NAME_ASC") }.getOrDefault(FileSortBy.NAME_ASC),
            musicViewMode = runCatching { MediaViewMode.valueOf(p[Keys.MUSIC_VIEW] ?: "LIST") }.getOrDefault(MediaViewMode.LIST),
            musicSort = runCatching { MediaSortBy.valueOf(p[Keys.MUSIC_SORT] ?: "DATE_DESC") }.getOrDefault(MediaSortBy.DATE_DESC),
            showHiddenFiles = p[Keys.SHOW_HIDDEN] ?: false,
            highQualityExport = p[Keys.HIGH_QUALITY_EXPORT] ?: true,
            favoriteUris = p[Keys.FAVORITES] ?: emptySet()
        )
    }

    suspend fun setDarkTheme(value: Boolean) = context.dataStore.edit { it[Keys.DARK_THEME] = value }
    suspend fun setDynamicColors(value: Boolean) = context.dataStore.edit { it[Keys.DYNAMIC_COLORS] = value }
    suspend fun setAppFont(font: AppFont) = context.dataStore.edit { it[Keys.APP_FONT] = font.name }
    suspend fun setFontScale(scale: AppFontScale) = context.dataStore.edit { it[Keys.FONT_SCALE] = scale.name }
    suspend fun setGalleryColumns(cols: Int) = context.dataStore.edit { it[Keys.GALLERY_COLS] = cols.coerceIn(2, 5) }
    suspend fun setPhotoViewMode(m: MediaViewMode) = context.dataStore.edit { it[Keys.PHOTO_VIEW] = m.name }
    suspend fun setPhotoSort(s: MediaSortBy) = context.dataStore.edit { it[Keys.PHOTO_SORT] = s.name }
    suspend fun setFileViewMode(m: MediaViewMode) = context.dataStore.edit { it[Keys.FILE_VIEW] = m.name }
    suspend fun setFileSort(s: FileSortBy) = context.dataStore.edit { it[Keys.FILE_SORT] = s.name }
    suspend fun setMusicViewMode(m: MediaViewMode) = context.dataStore.edit { it[Keys.MUSIC_VIEW] = m.name }
    suspend fun setMusicSort(s: MediaSortBy) = context.dataStore.edit { it[Keys.MUSIC_SORT] = s.name }
    suspend fun setShowHidden(value: Boolean) = context.dataStore.edit { it[Keys.SHOW_HIDDEN] = value }
    suspend fun setHighQualityExport(value: Boolean) = context.dataStore.edit { it[Keys.HIGH_QUALITY_EXPORT] = value }

    suspend fun toggleFavorite(uriString: String) = context.dataStore.edit { p ->
        val set = (p[Keys.FAVORITES] ?: emptySet()).toMutableSet()
        if (!set.add(uriString)) set.remove(uriString)
        p[Keys.FAVORITES] = set
    }
}
