package com.serifpersia.vesta.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.serifpersia.vesta.data.repository.AppPreferences
import com.serifpersia.vesta.data.repository.ThemeMode
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(application: Application) : AndroidViewModel(application) {
    private val preferences = AppPreferences(application)

    val themeMode: StateFlow<ThemeMode> = preferences.themeMode
        .stateIn(viewModelScope, SharingStarted.Eagerly, ThemeMode.SYSTEM)

    val wikiLanguageCode: StateFlow<String> = preferences.wikiLanguageCode
        .stateIn(viewModelScope, SharingStarted.Eagerly, "en")

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            preferences.setThemeMode(mode)
        }
    }

    fun setWikiLanguageCode(code: String) {
        viewModelScope.launch {
            preferences.setWikiLanguageCode(code)
        }
    }
}
