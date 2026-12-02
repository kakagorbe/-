package com.example.domain.model

import java.util.Locale

enum class AppThemeMode(val storageKey: String) {
  EMERALD("emerald"),
  CRIMSON("crimson"),
  BLEND("blend"),
  // 1.0.12: four new themes (Amin picked all four from the samples).
  GOLD("gold"),
  EMERALD_CINEMA("emerald_cinema"),
  VIOLET_NIGHT("violet_night"),
  OCEAN_CALM("ocean_calm"),
  // 1.0.13 (Phase 3): the four sample directions as themes — Royal
  // Cinema is the upgraded main-theme language; Neon Tokyo, Glass &
  // Light and Black-White Manga are the other three directions.
  // 11 themes total; storage keys are new, so no existing saved
  // theme can collide with them.
  ROYAL_CINEMA("royal_cinema"),
  NEON_TOKYO("neon_tokyo"),
  GLASS_LIGHT("glass_light"),
  MANGA("manga");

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

/**
 * 1.0.11: the anime audio language the user prefers. The sources only
 * ever carry the ORIGINAL audio (Persian dub was removed in 1.0.2 and
 * stays removed): an anime's original audio is Japanese, and some files
 * (animex .mkv) carry an extra English audio track as well. The
 * preference is applied in the player through ExoPlayer's preferred
 * audio language, and the player also lets the user switch between the
 * file's real audio tracks per episode. [exoLanguage] is the BCP 47 code
 * ExoPlayer expects ("ja" / "en").
 */
enum class AppAudioLanguage(val storageKey: String, val exoLanguage: String) {
  JAPANESE("ja", "ja"),
  ENGLISH("en", "en");

  companion object {
    fun fromStorageKey(value: String?): AppAudioLanguage =
      entries.firstOrNull { it.storageKey == value } ?: JAPANESE
  }
}

data class UserSettings(
  val themeMode: AppThemeMode = AppThemeMode.EMERALD,
  val fontStyle: AppFontStyle = AppFontStyle.VAZIRMATN,
  val language: AppLanguage = AppLanguage.PERSIAN,
  val numberFormatMode: NumberFormatMode = NumberFormatMode.AUTO,
  val defaultQuality: DefaultStreamQuality = DefaultStreamQuality.Q720P,
  // 1.0.11: preferred anime audio language (Japanese original by default).
  val audioLanguage: AppAudioLanguage = AppAudioLanguage.JAPANESE,
  val autoPlayNextEpisode: Boolean = true,
  // 1.0.5 (group E): auto-skip openings/endings in the player. Off by
  // default: skipping without asking would surprise users who watch the
  // songs. Read by PlayerActivity; toggled from the player's more menu
  // (Settings UI toggle is group H's, on the same field).
  val autoSkipOpenings: Boolean = false,
  val enableSubtitlesByDefault: Boolean = true,
  val dataSaverEnabled: Boolean = false,
  // 1.0.5 (group H): per-source playback toggles. Generic, no brand names;
  // wired into the playback resolver in 1.0.10 (source 1/2/3 in resolver
  // order) — turning one off removes that source from probing.
  val playbackSource1Enabled: Boolean = true,
  val playbackSource2Enabled: Boolean = true,
  val playbackSource3Enabled: Boolean = true,
  val subtitleFontSizeSp: Float = 18f,
  val playbackSpeed: Float = 1.0f,
  val subtitleTextColorName: String = "WHITE",
  val subtitleBackgroundName: String = "TRANSLUCENT",
)
