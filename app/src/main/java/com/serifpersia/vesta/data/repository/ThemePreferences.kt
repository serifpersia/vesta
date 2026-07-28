package com.serifpersia.vesta.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class AppPreferences(private val context: Context) {
    companion object {
        private val THEME_MODE_KEY = intPreferencesKey("theme_mode")
        private val WIKI_LANG_KEY = stringPreferencesKey("wiki_language")
    }

    val themeMode: Flow<ThemeMode> = context.dataStore.data.map { preferences ->
        when (preferences[THEME_MODE_KEY]) {
            1 -> ThemeMode.LIGHT
            2 -> ThemeMode.DARK
            else -> ThemeMode.SYSTEM
        }
    }

    val wikiLanguageCode: Flow<String> = context.dataStore.data.map { preferences ->
        preferences[WIKI_LANG_KEY] ?: "en"
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { preferences ->
            preferences[THEME_MODE_KEY] = when (mode) {
                ThemeMode.SYSTEM -> 0
                ThemeMode.LIGHT -> 1
                ThemeMode.DARK -> 2
            }
        }
    }

    suspend fun setWikiLanguageCode(code: String) {
        context.dataStore.edit { preferences ->
            preferences[WIKI_LANG_KEY] = code
        }
    }
}

enum class ThemeMode { SYSTEM, LIGHT, DARK }
