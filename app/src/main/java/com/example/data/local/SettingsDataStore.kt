package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.engine.ExportFormat
import com.example.ui.theme.ThemePreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONObject

private val Context.studioDataStore: DataStore<Preferences> by preferencesDataStore(name = "zchilucxs_settings")

enum class StudioLanguage(val code: String, val label: String) {
    EN("en", "English"),
    ID("id", "Bahasa Indonesia");

    companion object {
        fun fromCode(code: String?): StudioLanguage =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: EN
    }
}

data class StudioSettings(
    val themePreference: ThemePreference = ThemePreference.DARK,
    val language: StudioLanguage = StudioLanguage.EN,
    val defaultExportFormat: ExportFormat = ExportFormat.PNG,
    val defaultExportQuality: Int = 92,
    val showGridByDefault: Boolean = true,
    val autosaveEnabled: Boolean = true,
    val allowGuestEditors: Boolean = true,
    val storageWarnThresholdPct: Int = 80,
    val activeSessionId: String = "",
    val autosavePhotoJson: String = "",
    val autosaveBannerJson: String = "",
    val autosaveTextJson: String = ""
) {
    fun toExportJson(): String = JSONObject().apply {
        put("themePreference", themePreference.name)
        put("language", language.code)
        put("defaultExportFormat", defaultExportFormat.name)
        put("defaultExportQuality", defaultExportQuality)
        put("showGridByDefault", showGridByDefault)
        put("autosaveEnabled", autosaveEnabled)
        put("allowGuestEditors", allowGuestEditors)
        put("storageWarnThresholdPct", storageWarnThresholdPct)
    }.toString(2)
}

class SettingsRepository(private val context: Context) {
    private object Keys {
        val THEME = stringPreferencesKey("theme_preference")
        val LANGUAGE = stringPreferencesKey("language_code")
        val EXPORT_FORMAT = stringPreferencesKey("export_format")
        val EXPORT_QUALITY = intPreferencesKey("export_quality")
        val SHOW_GRID = booleanPreferencesKey("show_grid")
        val AUTOSAVE_ENABLED = booleanPreferencesKey("autosave_enabled")
        val ALLOW_GUEST = booleanPreferencesKey("allow_guest_editors")
        val STORAGE_WARN_PCT = intPreferencesKey("storage_warn_pct")
        val ACTIVE_SESSION_ID = stringPreferencesKey("active_session_id")
        val AUTOSAVE_PHOTO = stringPreferencesKey("autosave_photo_json")
        val AUTOSAVE_BANNER = stringPreferencesKey("autosave_banner_json")
        val AUTOSAVE_TEXT = stringPreferencesKey("autosave_text_json")
    }

    val settingsFlow: Flow<StudioSettings> = context.studioDataStore.data.map { prefs ->
        StudioSettings(
            themePreference = ThemePreference.fromName(prefs[Keys.THEME]),
            language = StudioLanguage.fromCode(prefs[Keys.LANGUAGE]),
            defaultExportFormat = ExportFormat.fromName(prefs[Keys.EXPORT_FORMAT]),
            defaultExportQuality = (prefs[Keys.EXPORT_QUALITY] ?: 92).coerceIn(10, 100),
            showGridByDefault = prefs[Keys.SHOW_GRID] ?: true,
            autosaveEnabled = prefs[Keys.AUTOSAVE_ENABLED] ?: true,
            allowGuestEditors = prefs[Keys.ALLOW_GUEST] ?: true,
            storageWarnThresholdPct = (prefs[Keys.STORAGE_WARN_PCT] ?: 80).coerceIn(50, 95),
            activeSessionId = prefs[Keys.ACTIVE_SESSION_ID] ?: "",
            autosavePhotoJson = prefs[Keys.AUTOSAVE_PHOTO] ?: "",
            autosaveBannerJson = prefs[Keys.AUTOSAVE_BANNER] ?: "",
            autosaveTextJson = prefs[Keys.AUTOSAVE_TEXT] ?: ""
        )
    }

    suspend fun setTheme(theme: ThemePreference) {
        context.studioDataStore.edit { it[Keys.THEME] = theme.name }
    }

    suspend fun setLanguage(language: StudioLanguage) {
        context.studioDataStore.edit { it[Keys.LANGUAGE] = language.code }
    }

    suspend fun setExportFormat(format: ExportFormat) {
        context.studioDataStore.edit { it[Keys.EXPORT_FORMAT] = format.name }
    }

    suspend fun setExportQuality(quality: Int) {
        context.studioDataStore.edit { it[Keys.EXPORT_QUALITY] = quality.coerceIn(10, 100) }
    }

    suspend fun setShowGrid(enabled: Boolean) {
        context.studioDataStore.edit { it[Keys.SHOW_GRID] = enabled }
    }

    suspend fun setAutosaveEnabled(enabled: Boolean) {
        context.studioDataStore.edit { it[Keys.AUTOSAVE_ENABLED] = enabled }
    }

    suspend fun setAllowGuestEditors(allowed: Boolean) {
        context.studioDataStore.edit { it[Keys.ALLOW_GUEST] = allowed }
    }

    suspend fun setStorageWarnThresholdPct(pct: Int) {
        context.studioDataStore.edit { it[Keys.STORAGE_WARN_PCT] = pct.coerceIn(50, 95) }
    }

    suspend fun setActiveSessionId(sessionId: String) {
        context.studioDataStore.edit { it[Keys.ACTIVE_SESSION_ID] = sessionId }
    }

    suspend fun saveAutosavePhoto(json: String) {
        context.studioDataStore.edit { it[Keys.AUTOSAVE_PHOTO] = json }
    }

    suspend fun saveAutosaveBanner(json: String) {
        context.studioDataStore.edit { it[Keys.AUTOSAVE_BANNER] = json }
    }

    suspend fun saveAutosaveText(json: String) {
        context.studioDataStore.edit { it[Keys.AUTOSAVE_TEXT] = json }
    }

    suspend fun importSettingsJson(json: String): Boolean {
        return try {
            val o = JSONObject(json)
            context.studioDataStore.edit { prefs ->
                if (o.has("themePreference")) prefs[Keys.THEME] = ThemePreference.fromName(o.optString("themePreference")).name
                if (o.has("language")) prefs[Keys.LANGUAGE] = StudioLanguage.fromCode(o.optString("language")).code
                if (o.has("defaultExportFormat")) prefs[Keys.EXPORT_FORMAT] = ExportFormat.fromName(o.optString("defaultExportFormat")).name
                if (o.has("defaultExportQuality")) prefs[Keys.EXPORT_QUALITY] = o.optInt("defaultExportQuality", 92).coerceIn(10, 100)
                if (o.has("showGridByDefault")) prefs[Keys.SHOW_GRID] = o.optBoolean("showGridByDefault", true)
                if (o.has("autosaveEnabled")) prefs[Keys.AUTOSAVE_ENABLED] = o.optBoolean("autosaveEnabled", true)
                if (o.has("allowGuestEditors")) prefs[Keys.ALLOW_GUEST] = o.optBoolean("allowGuestEditors", true)
                if (o.has("storageWarnThresholdPct")) prefs[Keys.STORAGE_WARN_PCT] = o.optInt("storageWarnThresholdPct", 80).coerceIn(50, 95)
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    suspend fun clearAutosaveCache() {
        context.studioDataStore.edit {
            it.remove(Keys.AUTOSAVE_PHOTO)
            it.remove(Keys.AUTOSAVE_BANNER)
            it.remove(Keys.AUTOSAVE_TEXT)
        }
    }
}
