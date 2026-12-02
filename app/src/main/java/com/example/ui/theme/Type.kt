package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.model.AppFontStyle
import com.example.domain.model.AppThemeMode

val VazirmatnFontFamily =
  FontFamily(
    Font(R.font.vazirmatn, FontWeight.Normal),
    Font(R.font.vazirmatn, FontWeight.Medium),
    Font(R.font.vazirmatn, FontWeight.SemiBold),
    Font(R.font.vazirmatn, FontWeight.Bold),
    Font(R.font.vazirmatn, FontWeight.ExtraBold),
  )

// Bundled local Persian-script fonts serving the three typography presets
val ShabnamFontFamily =
  FontFamily(
    Font(R.font.ibm_plex_sans_arabic, FontWeight.Normal),
    Font(R.font.ibm_plex_sans_arabic, FontWeight.Medium),
    Font(R.font.ibm_plex_sans_arabic, FontWeight.SemiBold),
    Font(R.font.ibm_plex_sans_arabic, FontWeight.Bold),
    Font(R.font.ibm_plex_sans_arabic, FontWeight.ExtraBold),
  )

val YekanFontFamily =
  FontFamily(
    Font(R.font.shabnam, FontWeight.Normal),
    Font(R.font.shabnam, FontWeight.Medium),
    Font(R.font.shabnam, FontWeight.SemiBold),
    Font(R.font.shabnam, FontWeight.Bold),
    Font(R.font.shabnam, FontWeight.ExtraBold),
  )

// 1.0.13 (Phase 3): Lalezar display face for the Royal / Manga
// titles. Single Regular weight (the family has no Bold); headings
// using it stay Normal weight. Shipped like the other fonts: the
// .ttf is base64 text (lalezar.ttf.b64.part1..4) decoded by Gradle
// into res/font at configuration time.
val LalezarFontFamily =
  FontFamily(
    Font(R.font.lalezar, FontWeight.Normal),
  )

fun AppFontStyle.toFontFamily(): FontFamily =
  when (this) {
    AppFontStyle.VAZIRMATN -> VazirmatnFontFamily
    AppFontStyle.SHABNAM -> ShabnamFontFamily
    AppFontStyle.YEKAN -> YekanFontFamily
  }

/**
 * Per-font metrics. (The real cause of "the font doesn't change" was
 * not the metrics: the three bundled .ttf files were Latin-only subsets
 * with no Persian glyphs, so Persian text always fell back to the system
 * font. 1.0.3 replaced Vazirmatn and IBM Plex Sans Arabic with full
 * Persian builds; the Yekan preset now uses the full Persian Shabnam
 * build (Readex Pro has no Persian-capable build). The Shabnam preset
 * keeps IBM Plex Sans Arabic.)
 * Each preset now has its own rhythm (line height, letter spacing, heading
 * weight) so picking another font is obvious at a glance. Font sizes are
 * the same for all presets, so no layout breaks.
 *
 * Note: each bundled font is a single .ttf mapped to all five weights, so
 * real weight grades do not exist — Android synthesises the heavier weights.
 * The default (Vazirmatn) metrics are byte-for-byte the old values.
 */
private data class FontStyleMetrics(
  val lineHeightFactor: Float,
  val letterSpacing: TextUnit,
  val headingWeight: FontWeight,
)

private fun metricsFor(fontStyle: AppFontStyle): FontStyleMetrics =
  when (fontStyle) {
    AppFontStyle.VAZIRMATN -> FontStyleMetrics(
      lineHeightFactor = 1.00f,
      letterSpacing = (-0.25).sp,
      headingWeight = FontWeight.Bold,
    )
    // IBM Plex Sans Arabic is wider and airier: more line height, no
    // negative tracking, same heading weight.
    AppFontStyle.SHABNAM -> FontStyleMetrics(
      lineHeightFactor = 1.08f,
      letterSpacing = 0.sp,
      headingWeight = FontWeight.Bold,
    )
    // Shabnam is compact and readable: tighter lines and tracking,
    // extra-bold headings.
    AppFontStyle.YEKAN -> FontStyleMetrics(
      lineHeightFactor = 0.96f,
      letterSpacing = (-0.5).sp,
      headingWeight = FontWeight.ExtraBold,
    )
  }

fun createMehrTypography(
  fontStyle: AppFontStyle,
  themeMode: AppThemeMode = AppThemeMode.EMERALD,
): Typography {
  val family = fontStyle.toFontFamily()
  val metrics = metricsFor(fontStyle)
  // 1.0.13: the display face is per-theme now. Royal, Emerald Cinema
  // and Manga set their big titles in Lalezar (the samples' display
  // font); body text always stays in the user's picked font.
  val displayFamily =
    when (themeMode) {
      AppThemeMode.ROYAL_CINEMA,
      AppThemeMode.EMERALD_CINEMA,
      AppThemeMode.MANGA -> LalezarFontFamily
      else -> family
    }
  // Crimson is the aggressive theme: its headings are always extra-bold,
  // whatever font is picked. Neon and Glass use the same extra-bold
  // (Vazirmatn Black in the samples — the bundled Vazirmatn is one
  // file, so ExtraBold is the closest real weight). Other themes keep
  // the font's own heading weight.
  val headingWeight =
    when (themeMode) {
      AppThemeMode.CRIMSON,
      AppThemeMode.NEON_TOKYO,
      AppThemeMode.GLASS_LIGHT -> FontWeight.ExtraBold
      else -> metrics.headingWeight
    }
  val titleWeight =
    when (themeMode) {
      AppThemeMode.CRIMSON,
      AppThemeMode.NEON_TOKYO,
      AppThemeMode.GLASS_LIGHT -> FontWeight.ExtraBold
      else -> FontWeight.Bold
    }
  fun lh(baseSp: Float) = (baseSp * metrics.lineHeightFactor).sp

  return Typography(
    displayLarge =
      TextStyle(
        fontFamily = displayFamily,
        fontWeight = headingWeight,
        fontSize = 34.sp,
        lineHeight = lh(46f),
        letterSpacing = metrics.letterSpacing,
      ),
    displayMedium =
      TextStyle(
        fontFamily = displayFamily,
        fontWeight = headingWeight,
        fontSize = 28.sp,
        lineHeight = lh(38f),
        letterSpacing = metrics.letterSpacing,
      ),
    headlineLarge =
      TextStyle(
        fontFamily = displayFamily,
        fontWeight = headingWeight,
        fontSize = 24.sp,
        lineHeight = lh(34f),
        letterSpacing = metrics.letterSpacing,
      ),
    headlineMedium =
      TextStyle(
        fontFamily = displayFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = lh(30f),
      ),
    headlineSmall =
      TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = lh(28f),
      ),
    titleLarge =
      TextStyle(
        fontFamily = displayFamily,
        fontWeight = titleWeight,
        fontSize = 17.sp,
        lineHeight = lh(26f),
      ),
    titleMedium =
      TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = lh(24f),
      ),
    titleSmall =
      TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = lh(22f),
      ),
    bodyLarge =
      TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = lh(25f),
      ),
    bodyMedium =
      TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = lh(23f),
      ),
    bodySmall =
      TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = lh(20f),
      ),
    labelLarge =
      TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = lh(20f),
      ),
    labelMedium =
      TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = lh(18f),
      ),
    labelSmall =
      TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = lh(16f),
      ),
  )
}
