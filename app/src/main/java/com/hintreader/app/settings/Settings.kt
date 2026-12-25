package com.hintreader.app.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.hintreader.ai.AiEndpoint
import com.hintreader.ai.BaseUrl
import com.hintreader.app.ai.KeyCipher
import com.hintreader.app.library.LibrarySort
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** Colour theme of the whole app (B-12). */
enum class ThemeMode {
    Light, Dark, System;

    /** Whether to use dark colours, given the device's dark mode. */
    fun isDark(systemDark: Boolean): Boolean = when (this) {
        Light -> false
        Dark -> true
        System -> systemDark
    }

    companion object {
        val DEFAULT = System

        /** Stored name → mode; unknown or missing values fall back to [DEFAULT]. */
        fun parse(stored: String?): ThemeMode = entries.firstOrNull { it.name == stored } ?: DEFAULT
    }
}

private val Context.settingsStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

/** App settings, stored locally (Jetpack DataStore). The AI key is stored encrypted ([KeyCipher]). */
class Settings(context: Context) {
    private val store = context.applicationContext.settingsStore
    private val keyCipher by lazy { KeyCipher() }

    val theme: Flow<ThemeMode> = store.data.map { ThemeMode.parse(it[THEME]) }.distinctUntilChanged()

    val text: Flow<TextSettings> = store.data
        .map { TextSettings(FontSizes.coerce(it[FONT_SIZE]), FontIds.coerce(it[FONT])) }
        .distinctUntilChanged()

    /** Brightness level of the reader, 0..1; null: the device's brightness (B-33). */
    val brightness: Flow<Float?> = store.data.map { it[BRIGHTNESS]?.coerceIn(0f, 1f) }.distinctUntilChanged()

    /** Order of the books in the library, and whether they are a list rather than covers. */
    val librarySort: Flow<LibrarySort> = store.data.map { LibrarySort.parse(it[LIBRARY_SORT]) }.distinctUntilChanged()
    val libraryAsList: Flow<Boolean> = store.data.map { it[LIBRARY_AS_LIST] ?: false }.distinctUntilChanged()

    /** The AI server as entered; fields not entered yet are empty. */
    val ai: Flow<AiEndpoint> = store.data
        .map { prefs ->
            AiEndpoint(
                baseUrl = prefs[AI_BASE_URL].orEmpty(),
                apiKey = prefs[AI_KEY]?.let { keyCipher.decrypt(it) }.orEmpty(),
                model = prefs[AI_MODEL].orEmpty(),
            )
        }
        .distinctUntilChanged()

    suspend fun setAiBaseUrl(url: String) {
        store.edit { it[AI_BASE_URL] = url }
    }

    suspend fun setAiKey(key: String) {
        store.edit { if (key.isEmpty()) it.remove(AI_KEY) else it[AI_KEY] = keyCipher.encrypt(key) }
    }

    suspend fun setAiModel(model: String) {
        store.edit { it[AI_MODEL] = model }
    }

    suspend fun setLibrarySort(sort: LibrarySort) {
        store.edit { it[LIBRARY_SORT] = sort.name }
    }

    suspend fun setLibraryAsList(asList: Boolean) {
        store.edit { it[LIBRARY_AS_LIST] = asList }
    }

    suspend fun setTheme(mode: ThemeMode) {
        store.edit { it[THEME] = mode.name }
    }

    suspend fun setFontSize(sp: Int) {
        store.edit { it[FONT_SIZE] = FontSizes.coerce(sp) }
    }

    suspend fun setFont(id: String) {
        store.edit { it[FONT] = FontIds.coerce(id) }
    }

    suspend fun setBrightness(level: Float?) {
        store.edit { if (level == null) it.remove(BRIGHTNESS) else it[BRIGHTNESS] = level }
    }

    private companion object {
        val THEME = stringPreferencesKey("theme")
        val FONT_SIZE = intPreferencesKey("fontSize")
        val FONT = stringPreferencesKey("font")
        val BRIGHTNESS = floatPreferencesKey("brightness")
        val LIBRARY_SORT = stringPreferencesKey("librarySort")
        val LIBRARY_AS_LIST = booleanPreferencesKey("libraryAsList")
        val AI_BASE_URL = stringPreferencesKey("aiBaseUrl")
        val AI_KEY = stringPreferencesKey("aiKeyEncrypted")
        val AI_MODEL = stringPreferencesKey("aiModel")
    }
}

/** Whether [AiEndpoint] is complete enough to send requests (a usable URL and a model). */
val AiEndpoint.isSetUp: Boolean get() = BaseUrl.normalize(baseUrl) != null && model.isNotBlank()
