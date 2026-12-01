package com.example.domain.model

import java.util.Locale

enum class AppThemeMode(val storageKey: String) {
  EMERALD("emerald"),
  CRIMSON("crimson"),
  BLEND("blend");

  companion object {
    fun fromStorageKey(value: String?): AppThemeMode =
      entries.firstOrNull { it.storageKey == value } ?: EMERALD
  }
}

enum class AppFontStyle(val storageKey: String) {
  VAZIRMATN("vazirmatn"),
  SHABNAM("shabnam"),
  YEKAN("yekan");

  companion object {
    fun fromStorageKey(value: String?): AppFontStyle =
      entries.firstOrNull { it.storageKey == value } ?: VAZIRMATN
  }
}

enum class AppLanguage(val storageKey: String) {
  PERSIAN("fa"),
  ENGLISH("en");

  companion object {
    fun fromStorageKey(value: String?): AppLanguage =
      entries.firstOrNull { it.storageKey == value } ?: PERSIAN
  }
}

/** The real [Locale] this language choice maps to. Persian uses "fa" (not "fa-IR"). */
fun AppLanguage.toLocale(): Locale =
  when (this) {
    AppLanguage.PERSIAN -> Locale("fa")
    AppLanguage.ENGLISH -> Locale.ENGLISH
  }

/** BCP 47 tag of the locale, e.g. "fa" / "en". */
val AppLanguage.localeTag: String
  get() = toLocale().toLanguageTag()

val AppLanguage.isRtl: Boolean
  get() = this == AppLanguage.PERSIAN

enum class NumberFormatMode(val storageKey: String) {
  AUTO("auto"),
  PERSIAN("persian"),
  LATIN("latin");

  companion object {
    fun fromStorageKey(value: String?): NumberFormatMode =
      entries.firstOrNull { it.storageKey == value } ?: AUTO
  }
}

enum class DefaultStreamQuality(val storageKey: String, val label: String) {
  Q480P("480p", "480p"),
  Q720P("720p", "720p"),
  Q1080P("1080p", "1080p");

  companion object {
    fun fromStorageKey(value: String?): DefaultStreamQuality =
      entries.firstOrNull { it.storageKey == value } ?: Q720P
  }
}

data class UserSettings(
  val themeMode: AppThemeMode = AppThemeMode.EMERALD,
  val fontStyle: AppFontStyle = AppFontStyle.VAZIRMATN,
  val language: AppLanguage = AppLanguage.PERSIAN,
  val numberFormatMode: NumberFormatMode = NumberFormatMode.AUTO,
  val defaultQuality: DefaultStreamQuality = DefaultStreamQuality.Q720P,
  val autoPlayNextEpisode: Boolean = true,
  val enableSubtitlesByDefault: Boolean = true,
  val dataSaverEnabled: Boolean = false,
  val notificationsEnabled: Boolean = true,
  val subtitleFontSizeSp: Float = 18f,
  val playbackSpeed: Float = 1.0f,
  val subtitleTextColorName: String = "WHITE",
  val subtitleBackgroundName: String = "TRANSLUCENT",
)
