package com.example.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.example.domain.model.AppThemeMode

// Core Cinematic Palette Tokens (Part 4 Upgrade)
val EmeraldGreen = Color(0xFF50C878)
val EmeraldBright = Color(0xFF7DE8A0)
val EmeraldDeep = Color(0xFF103E23)

val CrimsonRed = Color(0xFFDC143C)
val CrimsonBright = Color(0xFFFF5A76)
val CrimsonDeep = Color(0xFF5A091B)

// Warm Obsidian Dark Neutrals shared across themes
private val ObsidianBackground = Color(0xFF0F0E0C)
private val ObsidianSurface = Color(0xFF1B1A17)
private val ObsidianSurfaceLowest = Color(0xFF0A0908)
private val ObsidianSurfaceLow = Color(0xFF151411)
private val ObsidianSurfaceHigh = Color(0xFF24231F)
private val ObsidianSurfaceHighest = Color(0xFF2E2C27)

// Calm, natural, serene Emerald Theme
val EmeraldDarkColorScheme: ColorScheme =
  darkColorScheme(
    primary = EmeraldGreen,
    onPrimary = Color(0xFF00210D),
    primaryContainer = EmeraldDeep,
    onPrimaryContainer = Color(0xFFB5F7C8),
    secondary = EmeraldBright,
    onSecondary = Color(0xFF00210E),
    secondaryContainer = Color(0xFF153B27),
    onSecondaryContainer = Color(0xFFA2EEC0),
    tertiary = Color(0xFF5BE0B4),
    onTertiary = Color(0xFF002116),
    tertiaryContainer = Color(0xFF12362B),
    onTertiaryContainer = Color(0xFFB8F7DF),
    background = ObsidianBackground,
    onBackground = Color(0xFFF3F4F0),
    surface = ObsidianSurface,
    onSurface = Color(0xFFF3F4F0),
    surfaceVariant = ObsidianSurfaceHigh,
    onSurfaceVariant = Color(0xFFB0B8B1),
    surfaceContainerLowest = ObsidianSurfaceLowest,
    surfaceContainerLow = ObsidianSurfaceLow,
    surfaceContainer = ObsidianSurface,
    surfaceContainerHigh = ObsidianSurfaceHigh,
    surfaceContainerHighest = ObsidianSurfaceHighest,
    outline = Color(0xFF33483B),
    outlineVariant = Color(0xFF243129),
    error = Color(0xFFFF6B6B),
    onError = Color(0xFF370003),
  )

// Aggressive, action-oriented Crimson Theme
val CrimsonDarkColorScheme: ColorScheme =
  darkColorScheme(
    primary = CrimsonRed,
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = CrimsonDeep,
    onPrimaryContainer = Color(0xFFFFD9DF),
    secondary = CrimsonBright,
    onSecondary = Color(0xFF3D0011),
    secondaryContainer = Color(0xFF42121D),
    onSecondaryContainer = Color(0xFFFFC2CD),
    tertiary = Color(0xFFFF8C69),
    onTertiary = Color(0xFF3C0E00),
    tertiaryContainer = Color(0xFF481709),
    onTertiaryContainer = Color(0xFFFFDBCF),
    background = ObsidianBackground,
    onBackground = Color(0xFFF6F1F1),
    surface = ObsidianSurface,
    onSurface = Color(0xFFF6F1F1),
    surfaceVariant = ObsidianSurfaceHigh,
    onSurfaceVariant = Color(0xFFC4B1B5),
    surfaceContainerLowest = ObsidianSurfaceLowest,
    surfaceContainerLow = ObsidianSurfaceLow,
    surfaceContainer = ObsidianSurface,
    surfaceContainerHigh = ObsidianSurfaceHigh,
    surfaceContainerHighest = ObsidianSurfaceHighest,
    outline = Color(0xFF4F2831),
    outlineVariant = Color(0xFF331D22),
    error = Color(0xFFFF7D7D),
    onError = Color(0xFF3B0004),
  )

// Dynamic, balanced Blend Theme (Emerald for primary actions, Crimson for badges/alerts)
val BlendDarkColorScheme: ColorScheme =
  darkColorScheme(
    primary = EmeraldGreen,
    onPrimary = Color(0xFF00210D),
    primaryContainer = EmeraldDeep,
    onPrimaryContainer = Color(0xFFB5F7C8),
    secondary = CrimsonRed,
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = CrimsonDeep,
    onSecondaryContainer = Color(0xFFFFD9DF),
    tertiary = CrimsonBright,
    onTertiary = Color(0xFF3D0011),
    tertiaryContainer = Color(0xFF3A121D),
    onTertiaryContainer = Color(0xFFFFD6DF),
    background = ObsidianBackground,
    onBackground = Color(0xFFF4F3F0),
    surface = ObsidianSurface,
    onSurface = Color(0xFFF4F3F0),
    surfaceVariant = ObsidianSurfaceHigh,
    onSurfaceVariant = Color(0xFFB8B6B0),
    surfaceContainerLowest = ObsidianSurfaceLowest,
    surfaceContainerLow = ObsidianSurfaceLow,
    surfaceContainer = ObsidianSurface,
    surfaceContainerHigh = ObsidianSurfaceHigh,
    surfaceContainerHighest = ObsidianSurfaceHighest,
    outline = Color(0xFF3E3B36),
    outlineVariant = Color(0xFF2B2925),
    error = CrimsonRed,
    onError = Color(0xFFFFFFFF),
  )

@Immutable
data class MehrExtendedColors(
  val emeraldAccent: Color,
  val crimsonAccent: Color,
  val glassSurface: Color,
  val glassBorder: Color,
  val shimmerBase: Color,
  val shimmerHighlight: Color,
  val heroAmbientPrimary: Color,
  val heroAmbientSecondary: Color,
  val dubBadgeContainer: Color,
  val dubBadgeContent: Color,
  val subBadgeContainer: Color,
  val subBadgeContent: Color,
)

val LocalMehrColors = staticCompositionLocalOf {
  MehrExtendedColors(
    emeraldAccent = EmeraldGreen,
    crimsonAccent = CrimsonRed,
    glassSurface = Color(0xCC1B1A17),
    glassBorder = Color(0x5550C878),
    shimmerBase = Color(0xFF1B1A17),
    shimmerHighlight = Color(0xFF2D2C27),
    heroAmbientPrimary = Color(0x4250C878),
    heroAmbientSecondary = Color(0x1E7DE8A0),
    dubBadgeContainer = Color(0xFF123923),
    dubBadgeContent = Color(0xFF7DE8A0),
    subBadgeContainer = Color(0xFF3F101B),
    subBadgeContent = Color(0xFFFF8FA3),
  )
}

fun extendedColorsFor(themeMode: AppThemeMode): MehrExtendedColors =
  when (themeMode) {
    AppThemeMode.EMERALD ->
      MehrExtendedColors(
        emeraldAccent = EmeraldGreen,
        crimsonAccent = CrimsonRed,
        glassSurface = Color(0xCC1B1A17),
        glassBorder = Color(0x5950C878),
        shimmerBase = Color(0xFF1B1A17),
        shimmerHighlight = Color(0xFF2B352D),
        heroAmbientPrimary = Color(0x4550C878),
        heroAmbientSecondary = Color(0x207DE8A0),
        dubBadgeContainer = Color(0xFF123923),
        dubBadgeContent = Color(0xFF7DE8A0),
        subBadgeContainer = Color(0xFF212B25),
        subBadgeContent = Color(0xFFD0E3D8),
      )

    AppThemeMode.CRIMSON ->
      MehrExtendedColors(
        emeraldAccent = EmeraldGreen,
        crimsonAccent = CrimsonRed,
        glassSurface = Color(0xCC1B1A17),
        glassBorder = Color(0x5EDC143C),
        shimmerBase = Color(0xFF1B1A17),
        shimmerHighlight = Color(0xFF352024),
        heroAmbientPrimary = Color(0x4ADC143C),
        heroAmbientSecondary = Color(0x24FF5A76),
        dubBadgeContainer = Color(0xFF47101E),
        dubBadgeContent = Color(0xFFFF8FA3),
        subBadgeContainer = Color(0xFF2E181C),
        subBadgeContent = Color(0xFFEBCCD2),
      )

    AppThemeMode.BLEND ->
      MehrExtendedColors(
        emeraldAccent = EmeraldGreen,
        crimsonAccent = CrimsonRed,
        glassSurface = Color(0xCC1B1A17),
        glassBorder = Color(0x5550C878),
        shimmerBase = Color(0xFF1B1A17),
        shimmerHighlight = Color(0xFF2F2B28),
        heroAmbientPrimary = Color(0x3D50C878),
        heroAmbientSecondary = Color(0x36DC143C),
        dubBadgeContainer = Color(0xFF123923),
        dubBadgeContent = Color(0xFF7DE8A0),
        subBadgeContainer = Color(0xFF47101E),
        subBadgeContent = Color(0xFFFF96AA),
      )
  }
