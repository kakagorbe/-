package com.example.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.view.WindowCompat
import com.example.domain.model.AppFontStyle
import com.example.domain.model.AppLanguage
import com.example.domain.model.AppThemeMode
import com.example.domain.model.NumberFormatMode

object NumberFormatConfig {
  @Volatile var mode: NumberFormatMode = NumberFormatMode.AUTO
  @Volatile var language: AppLanguage = AppLanguage.PERSIAN

  fun shouldUsePersianDigits(): Boolean =
    when (mode) {
      NumberFormatMode.PERSIAN -> true
      NumberFormatMode.LATIN -> false
      NumberFormatMode.AUTO -> language == AppLanguage.PERSIAN
    }
}

val LocalNumberFormatMode = staticCompositionLocalOf { NumberFormatMode.AUTO }

/**
 * The theme mode the user picked (Glass = AppThemeMode.GLASS_LIGHT).
 * GlassBackground / glassBackdropBlur read this to stay a strict no-op
 * in every other theme. Default = Emerald, the current default theme.
 */
val LocalMehrThemeMode = staticCompositionLocalOf { AppThemeMode.EMERALD }

/**
 * The font family the user picked in Settings. Previously the choice only
 * reached MaterialTheme.typography, so any composable building its own
 * TextStyle (or caching one) silently ignored it. Anything that needs a
 * font family directly should read this instead of hardcoding one.
 * Default = Vazirmatn, the current default font (unchanged).
 */
val LocalMehrFontFamily = staticCompositionLocalOf { VazirmatnFontFamily }

@Composable
fun MehrAnimeTheme(
  themeMode: AppThemeMode = AppThemeMode.EMERALD,
  fontStyle: AppFontStyle = AppFontStyle.VAZIRMATN,
  layoutDirection: LayoutDirection = LayoutDirection.Rtl,
  numberFormatMode: NumberFormatMode = NumberFormatMode.AUTO,
  language: AppLanguage = AppLanguage.PERSIAN,
  content: @Composable () -> Unit,
) {
  // The NumberFormatConfig global must not be mutated during composition
  // (it ran on every recomposition). It is set in a SideEffect instead, so
  // the write happens once per committed composition. LocalNumberFormatMode
  // above keeps being provided for composables that read the mode directly.
  SideEffect {
    NumberFormatConfig.mode = numberFormatMode
    NumberFormatConfig.language = language
  }

  val colorScheme =
    when (themeMode) {
      AppThemeMode.EMERALD -> EmeraldDarkColorScheme
      AppThemeMode.CRIMSON -> CrimsonDarkColorScheme
      AppThemeMode.BLEND -> BlendDarkColorScheme
      // 1.0.12: four new themes (Amin picked all four from the samples).
      AppThemeMode.GOLD -> GoldWarmDarkColorScheme
      AppThemeMode.EMERALD_CINEMA -> EmeraldCinemaDarkColorScheme
      AppThemeMode.VIOLET_NIGHT -> VioletNightDarkColorScheme
      AppThemeMode.OCEAN_CALM -> OceanCalmDarkColorScheme
      // 1.0.13 (Phase 3): the four sample directions.
      AppThemeMode.ROYAL_CINEMA -> RoyalCinemaDarkColorScheme
      AppThemeMode.NEON_TOKYO -> NeonTokyoDarkColorScheme
      AppThemeMode.GLASS_LIGHT -> GlassLightDarkColorScheme
      AppThemeMode.MANGA -> MangaDarkColorScheme
    }

  val extendedColors = remember(themeMode) { extendedColorsFor(themeMode) }
  // 1.0.13: the theme's structural style (hero frame, episode-card
  // shape, nav shape, texture, display font) — components read it
  // from LocalMehrThemeStyle.
  val themeStyle = remember(themeMode) { themeStyleFor(themeMode) }
  // Keyed on BOTH font and theme: the typography now depends on both
  // (per-font metrics + Crimson's extra-bold headings), so changing either
  // rebuilds it. Previously it was keyed on font only.
  val typography = remember(fontStyle, themeMode) { createMehrTypography(fontStyle, themeMode) }
  val fontFamily: FontFamily = remember(fontStyle) { fontStyle.toFontFamily() }
  // Shapes are per-theme now (soft Emerald / sharp Crimson / mixed Blend),
  // not one shared set — see shapesForTheme in Shape.kt.
  val shapes = remember(themeMode) { shapesForTheme(themeMode) }

  val view = LocalView.current
  if (!view.isInEditMode) {
    SideEffect {
      val window = (view.context as? Activity)?.window ?: return@SideEffect
      val controller = WindowCompat.getInsetsController(window, view)
      controller.isAppearanceLightStatusBars = false
      controller.isAppearanceLightNavigationBars = false
    }
  }

  CompositionLocalProvider(
    LocalLayoutDirection provides layoutDirection,
    LocalMehrColors provides extendedColors,
    LocalMehrThemeStyle provides themeStyle,
    LocalMehrFontFamily provides fontFamily,
    LocalNumberFormatMode provides numberFormatMode,
    LocalMehrThemeMode provides themeMode,
  ) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = typography,
      shapes = shapes,
      content = content,
    )
  }
}
