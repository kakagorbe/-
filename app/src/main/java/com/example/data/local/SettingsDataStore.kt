package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.AppFontStyle
import com.example.domain.model.AppLanguage
import com.example.domain.model.AppThemeMode
import com.example.domain.model.DefaultStreamQuality
import com.example.domain.model.NumberFormatMode
import com.example.domain.model.UserSettings
import com.example.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by
  preferencesDataStore(name = "mehr_anime_settings")

class SettingsDataStoreRepository(private val context: Context) : SettingsRepository {

  private object Keys {
    val THEME_MODE = stringPreferencesKey("theme_mode")
    val FONT_STYLE = stringPreferencesKey("font_style")
    val LANGUAGE = stringPreferencesKey("app_language")
    val NUMBER_FORMAT = stringPreferencesKey("number_format_mode")
    val DEFAULT_QUALITY = stringPreferencesKey("default_stream_quality")
    val AUTO_PLAY_NEXT = booleanPreferencesKey("auto_play_next_episode")
    val ENABLE_SUBTITLES_BY_DEFAULT = booleanPreferencesKey("enable_subtitles_by_default")
    val DATA_SAVER = booleanPreferencesKey("data_saver_enabled")
    val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
    val SUBTITLE_FONT_SIZE = floatPreferencesKey("subtitle_font_size")
    val PLAYBACK_SPEED = floatPreferencesKey("playback_speed")
    val SUBTITLE_TEXT_COLOR = stringPreferencesKey("subtitle_text_color")
    val SUBTITLE_BACKGROUND = stringPreferencesKey("subtitle_background")
  }

  override val settingsFlow: Flow<UserSettings> =
    context.settingsDataStore.data
      .catch {
        // m-P14: a corrupt/odd DataStore read must not crash the app; fall back to defaults
        // for any failure, not only IOException.
        emit(emptyPreferences())
      }
      .map { prefs ->
        UserSettings(
          themeMode = AppThemeMode.fromStorageKey(prefs[Keys.THEME_MODE]),
          fontStyle = AppFontStyle.fromStorageKey(prefs[Keys.FONT_STYLE]),
          language = AppLanguage.fromStorageKey(prefs[Keys.LANGUAGE]),
          numberFormatMode = NumberFormatMode.fromStorageKey(prefs[Keys.NUMBER_FORMAT]),
          defaultQuality = DefaultStreamQuality.fromStorageKey(prefs[Keys.DEFAULT_QUALITY]),
          autoPlayNextEpisode = prefs[Keys.AUTO_PLAY_NEXT] ?: true,
          enableSubtitlesByDefault = prefs[Keys.ENABLE_SUBTITLES_BY_DEFAULT] ?: true,
          dataSaverEnabled = prefs[Keys.DATA_SAVER] ?: false,
          notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
          // m-P12: clamp the persisted font size into the supported range on load.
          subtitleFontSizeSp = (prefs[Keys.SUBTITLE_FONT_SIZE] ?: 18f).coerceIn(14f, 28f),
          playbackSpeed = (prefs[Keys.PLAYBACK_SPEED] ?: 1.0f).coerceIn(0.5f, 2.0f),
          subtitleTextColorName = prefs[Keys.SUBTITLE_TEXT_COLOR] ?: "WHITE",
          subtitleBackgroundName = prefs[Keys.SUBTITLE_BACKGROUND] ?: "TRANSLUCENT",
        )
      }

  override suspend fun updateThemeMode(themeMode: AppThemeMode) {
    context.settingsDataStore.edit { prefs -> prefs[Keys.THEME_MODE] = themeMode.storageKey }
  }

  override suspend fun updateFontStyle(fontStyle: AppFontStyle) {
    context.settingsDataStore.edit { prefs -> prefs[Keys.FONT_STYLE] = fontStyle.storageKey }
  }

  override suspend fun updateLanguage(language: AppLanguage) {
    context.settingsDataStore.edit { prefs -> prefs[Keys.LANGUAGE] = language.storageKey }
  }

  override suspend fun updateNumberFormatMode(mode: NumberFormatMode) {
    context.settingsDataStore.edit { prefs -> prefs[Keys.NUMBER_FORMAT] = mode.storageKey }
  }

  override suspend fun updateDefaultQuality(quality: DefaultStreamQuality) {
    context.settingsDataStore.edit { prefs -> prefs[Keys.DEFAULT_QUALITY] = quality.storageKey }
  }

  override suspend fun updateAutoPlayNextEpisode(enabled: Boolean) {
    context.settingsDataStore.edit { prefs -> prefs[Keys.AUTO_PLAY_NEXT] = enabled }
  }

  override suspend fun updateEnableSubtitlesByDefault(enabled: Boolean) {
    context.settingsDataStore.edit { prefs -> prefs[Keys.ENABLE_SUBTITLES_BY_DEFAULT] = enabled }
  }

  override suspend fun updateDataSaverEnabled(enabled: Boolean) {
    context.settingsDataStore.edit { prefs -> prefs[Keys.DATA_SAVER] = enabled }
  }

  override suspend fun updateNotificationsEnabled(enabled: Boolean) {
    context.settingsDataStore.edit { prefs -> prefs[Keys.NOTIFICATIONS_ENABLED] = enabled }
  }

  override suspend fun updateSubtitleFontSize(sizeSp: Float) {
    context.settingsDataStore.edit { prefs ->
      prefs[Keys.SUBTITLE_FONT_SIZE] = sizeSp.coerceIn(14f, 28f)
    }
  }

  override suspend fun updatePlaybackSpeed(speed: Float) {
    context.settingsDataStore.edit { prefs ->
      prefs[Keys.PLAYBACK_SPEED] = speed.coerceIn(0.5f, 2.0f)
    }
  }

  override suspend fun updateSubtitleTextColor(colorName: String) {
    context.settingsDataStore.edit { prefs -> prefs[Keys.SUBTITLE_TEXT_COLOR] = colorName }
  }

  override suspend fun updateSubtitleBackground(backgroundName: String) {
    context.settingsDataStore.edit { prefs -> prefs[Keys.SUBTITLE_BACKGROUND] = backgroundName }
  }
}
