package com.hintreader.app.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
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

/** App settings, stored locally (Jetpack DataStore). */
class Settings(context: Context) {
    private val store = context.applicationContext.settingsStore

    val theme: Flow<ThemeMode> = store.data.map { ThemeMode.parse(it[THEME]) }.distinctUntilChanged()

    val text: Flow<TextSettings> = store.data
        .map { TextSettings(FontSizes.coerce(it[FONT_SIZE]), FontIds.coerce(it[FONT])) }
        .distinctUntilChanged()

    suspend fun setTheme(mode: ThemeMode) {
        store.edit { it[THEME] = mode.name }
    }

    suspend fun setFontSize(sp: Int) {
        store.edit { it[FONT_SIZE] = FontSizes.coerce(sp) }
    }

    suspend fun setFont(id: String) {
        store.edit { it[FONT] = FontIds.coerce(id) }
    }

    private companion object {
        val THEME = stringPreferencesKey("theme")
        val FONT_SIZE = intPreferencesKey("fontSize")
        val FONT = stringPreferencesKey("font")
    }
}
