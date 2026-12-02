package com.example.ui.player

import android.content.Context
import android.graphics.Color as AndroidColor
import android.graphics.Typeface
import androidx.annotation.StringRes
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.R
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

enum class SubtitleTextColorOption(
  @StringRes val labelRes: Int,
  val androidColor: Int,
  val composeColor: Color,
) {
  WHITE(R.string.player_color_white, AndroidColor.WHITE, Color.White),
  YELLOW(R.string.player_color_yellow, AndroidColor.YELLOW, Color(0xFFFFEB3B)),
  EMERALD(R.string.player_color_emerald, AndroidColor.parseColor("#50C878"), Color(0xFF50C878)),
  CRIMSON(R.string.player_color_crimson, AndroidColor.parseColor("#FF4D6D"), Color(0xFFFF4D6D)),
}

enum class SubtitleBackgroundOption(
  @StringRes val labelRes: Int,
  val androidColor: Int,
) {
  TRANSPARENT(R.string.player_bg_transparent, AndroidColor.TRANSPARENT),
  TRANSLUCENT(R.string.player_bg_translucent, AndroidColor.argb(150, 0, 0, 0)),
  SOLID(R.string.player_bg_solid, AndroidColor.BLACK),
}

/**
 * Subtitle typeface family. Applied through [CaptionStyleCompat]'s typeface
 * slot — [SubtitleView] itself exposes no `setTypeface`, so this is the only
 * supported way to change the subtitle font/boldness (see NOTES.md).
 * Note: for Persian glyphs the system font is used as a fallback whatever
 * family is picked; the family mainly shapes Latin letters and digits.
 */
enum class SubtitleFontFamilyOption(
  val androidTypeface: Typeface,
  val composeFontFamily: FontFamily,
) {
  DEFAULT(Typeface.DEFAULT, FontFamily.Default),
  SANS_SERIF(Typeface.SANS_SERIF, FontFamily.SansSerif),
  SERIF(Typeface.SERIF, FontFamily.Serif),
  MONOSPACE(Typeface.MONOSPACE, FontFamily.Monospace),
}

/**
 * Vertical position of the subtitles, as the fraction of the view height
 * used by [SubtitleView.setBottomPaddingFraction]. Only cues without an
 * explicit WebVTT `line:` position honour it (cues that ship `line:90%`
 * render at their declared position); see NOTES.md.
 */
enum class SubtitleVerticalPositionOption(val bottomPaddingFraction: Float) {
  LOW(0.02f),
  DEFAULT(0.08f),
  RAISED(0.22f),
}

data class PlayerSubtitleStyle(
  val fontSizeSp: Float = 18f,
  val textColor: SubtitleTextColorOption = SubtitleTextColorOption.WHITE,
  val background: SubtitleBackgroundOption = SubtitleBackgroundOption.TRANSLUCENT,
  val fontFamily: SubtitleFontFamilyOption = SubtitleFontFamilyOption.DEFAULT,
  val bold: Boolean = false,
  val verticalPosition: SubtitleVerticalPositionOption = SubtitleVerticalPositionOption.DEFAULT,
  /**
   * Subtitle sync offset in milliseconds, -10_000..+10_000 in 500 ms steps.
   * Positive = show each subtitle later (subtitles are ahead of the audio);
   * negative = show earlier. Applied by the activity's cue scheduler (see
   * PlayerActivity), which works for in-stream subtitles (HLS-embedded and
   * mkv-internal) because it re-times the decoded cues instead of asking
   * the decoder to do it — Media3 has no public subtitle-delay API.
   */
  val subtitleOffsetMs: Long = 0L,
) {
  fun resolveTypeface(): Typeface =
    Typeface.create(
      fontFamily.androidTypeface,
      if (bold) Typeface.BOLD else Typeface.NORMAL,
    )
}

data class PlayerQualityOption(
  val url: String,
  val qualityLabel: String,
  val referer: String,
  val userAgent: String,
  // 1.0.10 (#10): subtitle file URL for this quality, when the source
  // provides one (Filmjoo links carry subtitle_url; Animex/Bolbol pass
  // null). Plumb from StreamLink.subtitleUrl; PlayerActivity hands it to
  // openWithExternalPlayer so MX Player / VLC / mpv-android can show it.
  // Null means "no external subtitle for this quality" — the branch that
  // sends subtitles stays skipped, as before.
  val subtitleUrl: String? = null,
)

data class PlayerUpNextState(
  val nextEpisodeNumber: Int,
  val nextEpisodeTitle: String,
  val coverImageUrl: String?,
  val countdownSeconds: Int,
  val autoPlayEnabled: Boolean,
  val isLoading: Boolean = false,
  val errorMessage: String? = null,
)

/**
 * The player-only subtitle extras (font family, bold, vertical position,
 * sync offset) live in their own DataStore file because the shared
 * [SettingsDataStoreRepository] (owned by the settings area) only persists
 * font size, text colour and background. [PlayerActivity] merges both
 * sources on load and writes both on change; see NOTES.md for the proposal
 * to consolidate these keys into the shared settings store.
 */
data class PlayerSubtitleExtras(
  val fontFamily: SubtitleFontFamilyOption = SubtitleFontFamilyOption.DEFAULT,
  val bold: Boolean = false,
  val verticalPosition: SubtitleVerticalPositionOption = SubtitleVerticalPositionOption.DEFAULT,
  val subtitleOffsetMs: Long = 0L,
)

private val Context.playerSubtitleDataStore: DataStore<Preferences> by
  preferencesDataStore(name = "player_subtitle_style")

class PlayerSubtitleStyleStore(private val context: Context) {

  private object Keys {
    val FONT_FAMILY = stringPreferencesKey("subtitle_font_family")
    val BOLD = booleanPreferencesKey("subtitle_bold")
    val VERTICAL_POSITION = stringPreferencesKey("subtitle_vertical_position")
    val SUBTITLE_OFFSET_MS = longPreferencesKey("subtitle_offset_ms")
  }

  val extrasFlow: Flow<PlayerSubtitleExtras> =
    context.playerSubtitleDataStore.data
      .catch { emit(emptyPreferences()) }
      .map { prefs ->
        PlayerSubtitleExtras(
          fontFamily =
            runCatching {
                SubtitleFontFamilyOption.valueOf(prefs[Keys.FONT_FAMILY] ?: "DEFAULT")
              }
              .getOrDefault(SubtitleFontFamilyOption.DEFAULT),
          bold = prefs[Keys.BOLD] ?: false,
          verticalPosition =
            runCatching {
                SubtitleVerticalPositionOption.valueOf(
                  prefs[Keys.VERTICAL_POSITION] ?: "DEFAULT"
                )
              }
              .getOrDefault(SubtitleVerticalPositionOption.DEFAULT),
          subtitleOffsetMs = (prefs[Keys.SUBTITLE_OFFSET_MS] ?: 0L).coerceIn(-10_000L, 10_000L),
        )
      }

  suspend fun updateAll(style: PlayerSubtitleStyle) {
    context.playerSubtitleDataStore.edit { prefs ->
      prefs[Keys.FONT_FAMILY] = style.fontFamily.name
      prefs[Keys.BOLD] = style.bold
      prefs[Keys.VERTICAL_POSITION] = style.verticalPosition.name
      prefs[Keys.SUBTITLE_OFFSET_MS] = style.subtitleOffsetMs.coerceIn(-10_000L, 10_000L)
    }
  }

  suspend fun updateSubtitleOffset(offsetMs: Long) {
    context.playerSubtitleDataStore.edit { prefs ->
      prefs[Keys.SUBTITLE_OFFSET_MS] = offsetMs.coerceIn(-10_000L, 10_000L)
    }
  }
}

/**
 * 1.0.11: one audio track of the file being played (see
 * PlayerActivity.refreshAudioTracks). [groupIndex] is the index into
 * the player's current track groups and [trackIndex] the index inside
 * that group — together they are what [TrackSelectionOverride] needs
 * to select the track. [language] is the raw code from the file
 * (mkv reports 3-letter codes like "jpn"/"eng"); [label] is the
 * file's own track label when it has one.
 */
data class PlayerAudioTrack(
  val groupIndex: Int,
  val trackIndex: Int,
  val language: String?,
  val label: String?,
) {
  /** The track's language as a 2-letter BCP 47 code ("ja"/"en"/"fa"), or null when unknown. */
  val languageCode: String?
    get() = normalizeAudioLanguageCode(language)

  /** True when this track's language matches the given BCP 47 code. */
  fun matchesLanguage(code: String): Boolean =
    languageCode?.equals(code, ignoreCase = true) == true
}

/**
 * 1.0.11: normalizes an audio-track language code to a 2-letter BCP
 * 47 code. Container formats (mkv) report ISO 639-2 3-letter codes
 * ("jpn", "eng", "per"); ExoPlayer's own preference matching
 * normalizes the same way. Unknown / undefined ("und", blank, or an
 * unmapped code) is null — the UI shows "نامشخص" for it, never a
 * guessed language.
 */
fun normalizeAudioLanguageCode(language: String?): String? {
  val raw = language?.trim()?.lowercase().orEmpty()
  if (raw.isBlank() || raw == "und") return null
  if (raw.length == 2) return raw
  return when (raw) {
    "jpn" -> "ja"
    "eng" -> "en"
    "per", "fas" -> "fa"
    "kor" -> "ko"
    "chi", "zho" -> "zh"
    "fre", "fra" -> "fr"
    "ger", "deu" -> "de"
    "spa" -> "es"
    "ara" -> "ar"
    "rus" -> "ru"
    "ita" -> "it"
    "por" -> "pt"
    "tur" -> "tr"
    "hin" -> "hi"
    else -> null
  }
}
