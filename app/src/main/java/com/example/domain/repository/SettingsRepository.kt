package com.example.domain.repository

import com.example.domain.model.AppFontStyle
import com.example.domain.model.AppLanguage
import com.example.domain.model.AppThemeMode
import com.example.domain.model.DefaultStreamQuality
import com.example.domain.model.NumberFormatMode
import com.example.domain.model.UserSettings
import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
  val settingsFlow: Flow<UserSettings>

  suspend fun updateThemeMode(themeMode: AppThemeMode)

  suspend fun updateFontStyle(fontStyle: AppFontStyle)

  suspend fun updateLanguage(language: AppLanguage)

  suspend fun updateNumberFormatMode(mode: NumberFormatMode)

  suspend fun updateDefaultQuality(quality: DefaultStreamQuality)

  suspend fun updateAutoPlayNextEpisode(enabled: Boolean)

  suspend fun updateEnableSubtitlesByDefault(enabled: Boolean)

  suspend fun updateDataSaverEnabled(enabled: Boolean)

  suspend fun updateNotificationsEnabled(enabled: Boolean)

  suspend fun updateSubtitleFontSize(sizeSp: Float)

  suspend fun updatePlaybackSpeed(speed: Float)

  suspend fun updateSubtitleTextColor(colorName: String)

  suspend fun updateSubtitleBackground(backgroundName: String)
}
