package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.engine.ExportFormat
import com.example.ui.theme.AppLanguage
import com.example.ui.theme.ThemePreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.studioDataStore by preferencesDataStore(name = "photo_studio_settings")

data class StudioSettings(
    val language: AppLanguage = AppLanguage.ENGLISH,
    val theme: ThemePreference = ThemePreference.DARK,
    val defaultExportFormat: ExportFormat = ExportFormat.JPEG,
    val defaultQuality: Int = 92,
    val defaultSaveFolder: String = "Pictures/Photo Studio Pro",
    val autoSaveEnabled: Boolean = true,
    val textScale: Float = 1.0f
)

class SettingsStore(private val context: Context) {
    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val THEME = stringPreferencesKey("theme")
        val EXPORT_FORMAT = stringPreferencesKey("export_format")
        val QUALITY = intPreferencesKey("quality")
        val SAVE_FOLDER = stringPreferencesKey("save_folder")
        val AUTO_SAVE = booleanPreferencesKey("auto_save")
        val TEXT_SCALE = floatPreferencesKey("text_scale")
    }

    val settingsFlow: Flow<StudioSettings> = context.studioDataStore.data.map { prefs ->
        StudioSettings(
            language = runCatching { AppLanguage.valueOf(prefs[Keys.LANGUAGE] ?: AppLanguage.ENGLISH.name) }
                .getOrDefault(AppLanguage.ENGLISH),
            theme = runCatching { ThemePreference.valueOf(prefs[Keys.THEME] ?: ThemePreference.DARK.name) }
                .getOrDefault(ThemePreference.DARK),
            defaultExportFormat = runCatching { ExportFormat.valueOf(prefs[Keys.EXPORT_FORMAT] ?: ExportFormat.JPEG.name) }
                .getOrDefault(ExportFormat.JPEG),
            defaultQuality = prefs[Keys.QUALITY] ?: 92,
            defaultSaveFolder = prefs[Keys.SAVE_FOLDER] ?: "Pictures/Photo Studio Pro",
            autoSaveEnabled = prefs[Keys.AUTO_SAVE] ?: true,
            textScale = prefs[Keys.TEXT_SCALE] ?: 1.0f
        )
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.studioDataStore.edit { it[Keys.LANGUAGE] = language.name }
    }

    suspend fun setTheme(theme: ThemePreference) {
        context.studioDataStore.edit { it[Keys.THEME] = theme.name }
    }

    suspend fun setDefaultExportFormat(format: ExportFormat) {
        context.studioDataStore.edit { it[Keys.EXPORT_FORMAT] = format.name }
    }

    suspend fun setDefaultQuality(quality: Int) {
        context.studioDataStore.edit { it[Keys.QUALITY] = quality.coerceIn(50, 100) }
    }

    suspend fun setAutoSave(enabled: Boolean) {
        context.studioDataStore.edit { it[Keys.AUTO_SAVE] = enabled }
    }

    suspend fun setTextScale(scale: Float) {
        context.studioDataStore.edit { it[Keys.TEXT_SCALE] = scale.coerceIn(0.85f, 1.25f) }
    }
}
