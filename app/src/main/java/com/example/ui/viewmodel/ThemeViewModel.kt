package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.domain.model.AppFontStyle
import com.example.domain.model.AppThemeMode
import com.example.domain.model.UserSettings
import com.example.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ThemeViewModel(private val settingsRepository: SettingsRepository) : ViewModel() {

  val settings: StateFlow<UserSettings> =
    settingsRepository.settingsFlow.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = UserSettings(),
    )

  fun setThemeMode(themeMode: AppThemeMode) {
    viewModelScope.launch { settingsRepository.updateThemeMode(themeMode) }
  }

  fun setFontStyle(fontStyle: AppFontStyle) {
    viewModelScope.launch { settingsRepository.updateFontStyle(fontStyle) }
  }

  class Factory(private val settingsRepository: SettingsRepository) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      if (modelClass.isAssignableFrom(ThemeViewModel::class.java)) {
        return ThemeViewModel(settingsRepository) as T
      }
      throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
  }
}
