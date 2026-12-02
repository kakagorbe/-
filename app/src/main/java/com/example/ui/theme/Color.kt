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

// Gold line of the brand ("Mehr" = sun): the third accent of the design
// language, and the main tertiary of the Blend theme, so Blend is
// unmistakably different from Emerald.
val Gold = Color(0xFFD4AF37)
val GoldBright = Color(0xFFE9C767)
val GoldDeep = Color(0xFF6B5210)

// Per-theme dark neutrals ----------------------------------------------------
// Root cause of "all themes look the same": every theme shared ONE background
// and ONE surface set (ObsidianBackground / ObsidianSurface), so switching
// themes only re-tinted the primary accent. Each theme now has its own
// tinted neutrals, so the whole screen — background, cards, dividers —
// changes with the theme. All three stay dark (the user wants dark only).

// Emerald — calm green-black (1.0.3: deeper green neutrals so the
// theme reads green, not plain black — primaries untouched)
private val EmeraldBackground = Color(0xFF0A1710)
private val EmeraldSurface = Color(0xFF122019)
private val EmeraldSurfaceLowest = Color(0xFF071009)
private val EmeraldSurfaceLow = Color(0xFF0D1A11)
private val EmeraldSurfaceHigh = Color(0xFF1B2F22)
private val EmeraldSurfaceHighest = Color(0xFF243B2C)

// Crimson — wine-black (1.0.3: deeper wine neutrals so the theme
// reads wine-red, not plain black — primaries untouched)
private val CrimsonBackground = Color(0xFF1A0B0E)
private val CrimsonSurface = Color(0xFF27161A)
private val CrimsonSurfaceLowest = Color(0xFF120709)
private val CrimsonSurfaceLow = Color(0xFF1D0D11)
private val CrimsonSurfaceHigh = Color(0xFF3A2129)
private val CrimsonSurfaceHighest = Color(0xFF472A33)

// Blend — warm bronze-black (neither green nor wine)
private val BlendBackground = Color(0xFF100E0B)
private val BlendSurface = Color(0xFF1D1913)
private val BlendSurfaceLowest = Color(0xFF0B0906)
private val BlendSurfaceLow = Color(0xFF14110D)
private val BlendSurfaceHigh = Color(0xFF292219)
private val BlendSurfaceHighest = Color(0xFF362C1E)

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
    background = EmeraldBackground,
    onBackground = Color(0xFFF3F4F0),
    surface = EmeraldSurface,
    onSurface = Color(0xFFF3F4F0),
    surfaceVariant = EmeraldSurfaceHigh,
    onSurfaceVariant = Color(0xFFA9C6B4),
    surfaceContainerLowest = EmeraldSurfaceLowest,
    surfaceContainerLow = EmeraldSurfaceLow,
    surfaceContainer = EmeraldSurface,
    surfaceContainerHigh = EmeraldSurfaceHigh,
    surfaceContainerHighest = EmeraldSurfaceHighest,
    outline = Color(0xFF2C5240),
    outlineVariant = Color(0xFF1E3A2C),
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
    background = CrimsonBackground,
    onBackground = Color(0xFFF6F1F1),
    surface = CrimsonSurface,
    onSurface = Color(0xFFF6F1F1),
    surfaceVariant = CrimsonSurfaceHigh,
    onSurfaceVariant = Color(0xFFD8B7BE),
    surfaceContainerLowest = CrimsonSurfaceLowest,
    surfaceContainerLow = CrimsonSurfaceLow,
    surfaceContainer = CrimsonSurface,
    surfaceContainerHigh = CrimsonSurfaceHigh,
    surfaceContainerHighest = CrimsonSurfaceHighest,
    outline = Color(0xFF6E3542),
    outlineVariant = Color(0xFF3D2029),
    error = Color(0xFFFF7D7D),
    onError = Color(0xFF3B0004),
  )

// Blend Theme — emerald + crimson + GOLD, all three at once.
// Unlike before (emerald primary, crimson secondary, same grey-black
// surfaces as Emerald — i.e. visually just Emerald), Blend now has:
//  - its own warm bronze-black background/surfaces,
//  - gold as tertiary (chips, highlights, hero glow) with gold-tinted
//    outlines and glass borders,
//  - crimson kept for badges/alerts and emerald for primary actions,
// so all three brand colours are visible on one screen.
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
    tertiary = GoldBright,
    onTertiary = Color(0xFF3A2A00),
    tertiaryContainer = Color(0xFF3A2C10),
    onTertiaryContainer = Color(0xFFF3DFA0),
    background = BlendBackground,
    onBackground = Color(0xFFF4F1EA),
    surface = BlendSurface,
    onSurface = Color(0xFFF4F1EA),
    surfaceVariant = BlendSurfaceHigh,
    onSurfaceVariant = Color(0xFFC9BFA9),
    surfaceContainerLowest = BlendSurfaceLowest,
    surfaceContainerLow = BlendSurfaceLow,
    surfaceContainer = BlendSurface,
    surfaceContainerHigh = BlendSurfaceHigh,
    surfaceContainerHighest = BlendSurfaceHighest,
    outline = Color(0xFF5C4A26),
    outlineVariant = Color(0xFF3A2F1C),
    error = CrimsonRed,
    onError = Color(0xFFFFFFFF),
  )

// 1.0.12: four new themes (Amin picked all four from the samples).
// Each follows the same token roles as the sample page:
// cards = surface + line border; primary actions/progress/active tab =
// accent (+ ink text); subtitle/audio chips = chip / chip-text;
// secondary text = muted. The rating badge stays hard-coded dark +
// #FFD34D and on-video subtitles stay white on black (untouched).

// Gold Warm — طلایی گرم: warm amber-black, closest to the app Amin liked.
private val GoldWarmBackground = Color(0xFF17120D)
private val GoldWarmSurface = Color(0xFF241B12)
private val GoldWarmSurfaceLowest = Color(0xFF0F0B07)
private val GoldWarmSurfaceLow = Color(0xFF1C150E)
private val GoldWarmSurfaceHigh = Color(0xFF2F2417)
private val GoldWarmSurfaceHighest = Color(0xFF3D2F1E)

val GoldWarmDarkColorScheme: ColorScheme =
  darkColorScheme(
    primary = Color(0xFFFFC531),
    onPrimary = Color(0xFF241A04),
    primaryContainer = Color(0xFF3D2F0D),
    onPrimaryContainer = Color(0xFFFFE9A8),
    secondary = Color(0xFF7ED3C6),
    onSecondary = Color(0xFF062A26),
    secondaryContainer = Color(0xFF173F3B),
    onSecondaryContainer = Color(0xFF8FE3D4),
    tertiary = Color(0xFF7ED3C6),
    onTertiary = Color(0xFF062A26),
    tertiaryContainer = Color(0xFF173F3B),
    onTertiaryContainer = Color(0xFF8FE3D4),
    background = GoldWarmBackground,
    onBackground = Color(0xFFF7EDD8),
    surface = GoldWarmSurface,
    onSurface = Color(0xFFF7EDD8),
    surfaceVariant = GoldWarmSurfaceHigh,
    onSurfaceVariant = Color(0xFFBFAE92),
    surfaceContainerLowest = GoldWarmSurfaceLowest,
    surfaceContainerLow = GoldWarmSurfaceLow,
    surfaceContainer = GoldWarmSurface,
    surfaceContainerHigh = GoldWarmSurfaceHigh,
    surfaceContainerHighest = GoldWarmSurfaceHighest,
    outline = Color(0x2EFFC531),
    outlineVariant = Color(0x1AFFC531),
    error = Color(0xFFFF6B6B),
    onError = Color(0xFF370003),
  )

// Emerald Cinema — زمردی سینمایی: a stronger emerald; gold (#E8B84B)
// is only the gold line / emphasis, never the primary accent; crimson
// is only for the subtitle chip.
private val EmeraldCinemaBackground = Color(0xFF0B1410)
private val EmeraldCinemaSurface = Color(0xFF14231B)
private val EmeraldCinemaSurfaceLowest = Color(0xFF060D08)
private val EmeraldCinemaSurfaceLow = Color(0xFF0D1A12)
private val EmeraldCinemaSurfaceHigh = Color(0xFF1B2F24)
private val EmeraldCinemaSurfaceHighest = Color(0xFF243B2C)

val EmeraldCinemaDarkColorScheme: ColorScheme =
  darkColorScheme(
    primary = Color(0xFF34D399),
    onPrimary = Color(0xFF06231A),
    primaryContainer = Color(0xFF0E3D2C),
    onPrimaryContainer = Color(0xFFA7F3D0),
    secondary = Color(0xFFE8B84B),
    onSecondary = Color(0xFF241A04),
    secondaryContainer = Color(0xFF3A2C10),
    onSecondaryContainer = Color(0xFFF3DFA0),
    tertiary = Color(0xFFE8B84B),
    onTertiary = Color(0xFF241A04),
    tertiaryContainer = Color(0xFF3A2C10),
    onTertiaryContainer = Color(0xFFF3DFA0),
    background = EmeraldCinemaBackground,
    onBackground = Color(0xFFEAF6EE),
    surface = EmeraldCinemaSurface,
    onSurface = Color(0xFFEAF6EE),
    surfaceVariant = EmeraldCinemaSurfaceHigh,
    onSurfaceVariant = Color(0xFF9DB8A8),
    surfaceContainerLowest = EmeraldCinemaSurfaceLowest,
    surfaceContainerLow = EmeraldCinemaSurfaceLow,
    surfaceContainer = EmeraldCinemaSurface,
    surfaceContainerHigh = EmeraldCinemaSurfaceHigh,
    surfaceContainerHighest = EmeraldCinemaSurfaceHighest,
    outline = Color(0x38E8B84B),
    outlineVariant = Color(0x1FE8B84B),
    error = Color(0xFFFF6B6B),
    onError = Color(0xFF370003),
  )

// Violet Night — بنفش شبانه: violet-tinted line, NO gold line.
private val VioletNightBackground = Color(0xFF131022)
private val VioletNightSurface = Color(0xFF1E1836)
private val VioletNightSurfaceLowest = Color(0xFF0B0817)
private val VioletNightSurfaceLow = Color(0xFF171226)
private val VioletNightSurfaceHigh = Color(0xFF282046)
private val VioletNightSurfaceHighest = Color(0xFF322A56)

val VioletNightDarkColorScheme: ColorScheme =
  darkColorScheme(
    primary = Color(0xFFA78BFA),
    onPrimary = Color(0xFF1D1440),
    primaryContainer = Color(0xFF33255E),
    onPrimaryContainer = Color(0xFFCDBFFB),
    secondary = Color(0xFFF0A6C0),
    onSecondary = Color(0xFF3D0A24),
    secondaryContainer = Color(0xFF4A2A44),
    onSecondaryContainer = Color(0xFFF8C8DC),
    tertiary = Color(0xFFF0A6C0),
    onTertiary = Color(0xFF3D0A24),
    tertiaryContainer = Color(0xFF4A2A44),
    onTertiaryContainer = Color(0xFFF8C8DC),
    background = VioletNightBackground,
    onBackground = Color(0xFFF0EBFC),
    surface = VioletNightSurface,
    onSurface = Color(0xFFF0EBFC),
    surfaceVariant = VioletNightSurfaceHigh,
    onSurfaceVariant = Color(0xFFADA3C8),
    surfaceContainerLowest = VioletNightSurfaceLowest,
    surfaceContainerLow = VioletNightSurfaceLow,
    surfaceContainer = VioletNightSurface,
    surfaceContainerHigh = VioletNightSurfaceHigh,
    surfaceContainerHighest = VioletNightSurfaceHighest,
    outline = Color(0x38A78BFA),
    outlineVariant = Color(0x1FA78BFA),
    error = Color(0xFFFF7D7D),
    onError = Color(0xFF3B0004),
  )

// Ocean Calm — اقیانوس آرام: turquoise-tinted line, NO gold line.
private val OceanCalmBackground = Color(0xFF08131D)
private val OceanCalmSurface = Color(0xFF0F2133)
private val OceanCalmSurfaceLowest = Color(0xFF050D14)
private val OceanCalmSurfaceLow = Color(0xFF0A1826)
private val OceanCalmSurfaceHigh = Color(0xFF16304A)
private val OceanCalmSurfaceHighest = Color(0xFF1E4066)

val OceanCalmDarkColorScheme: ColorScheme =
  darkColorScheme(
    primary = Color(0xFF2EC4D8),
    onPrimary = Color(0xFF04222B),
    primaryContainer = Color(0xFF123B4A),
    onPrimaryContainer = Color(0xFF8FE3F2),
    secondary = Color(0xFF7DD3A8),
    onSecondary = Color(0xFF06231A),
    secondaryContainer = Color(0xFF123B2A),
    onSecondaryContainer = Color(0xFFB5F7C8),
    tertiary = Color(0xFF7DD3A8),
    onTertiary = Color(0xFF06231A),
    tertiaryContainer = Color(0xFF123B2A),
    onTertiaryContainer = Color(0xFFB5F7C8),
    background = OceanCalmBackground,
    onBackground = Color(0xFFE8F3F9),
    surface = OceanCalmSurface,
    onSurface = Color(0xFFE8F3F9),
    surfaceVariant = OceanCalmSurfaceHigh,
    onSurfaceVariant = Color(0xFF93AEC2),
    surfaceContainerLowest = OceanCalmSurfaceLowest,
    surfaceContainerLow = OceanCalmSurfaceLow,
    surfaceContainer = OceanCalmSurface,
    surfaceContainerHigh = OceanCalmSurfaceHigh,
    surfaceContainerHighest = OceanCalmSurfaceHighest,
    outline = Color(0x332EC4D8),
    outlineVariant = Color(0x1A2EC4D8),
    error = Color(0xFFFF6B6B),
    onError = Color(0xFF370003),
  )

/** Preview dot colour of each theme in the Settings picker. */
fun themePreviewAccent(themeMode: AppThemeMode): Color =
  when (themeMode) {
    AppThemeMode.EMERALD -> EmeraldGreen
    AppThemeMode.CRIMSON -> CrimsonRed
    AppThemeMode.BLEND -> GoldBright
    AppThemeMode.GOLD -> Color(0xFFFFC531)
    AppThemeMode.EMERALD_CINEMA -> Color(0xFF34D399)
    AppThemeMode.VIOLET_NIGHT -> Color(0xFFA78BFA)
    AppThemeMode.OCEAN_CALM -> Color(0xFF2EC4D8)
  }

@Immutable
data class MehrExtendedColors(
  val emeraldAccent: Color,
  val crimsonAccent: Color,
  val goldAccent: Color = Gold,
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
    goldAccent = Gold,
    glassSurface = Color(0xCC141C15),
    glassBorder = Color(0x5950C878),
    shimmerBase = Color(0xFF141C15),
    shimmerHighlight = Color(0xFF2B352D),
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
        goldAccent = Gold,
        // Airy translucent glass, emerald rim.
        glassSurface = Color(0xCC122019),
        glassBorder = Color(0x6650C878),
        shimmerBase = Color(0xFF141C15),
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
        goldAccent = Gold,
        // Heavier, more solid glass (0xE6) — denser and more dramatic
        // than Emerald's airy 0xCC — with a crimson rim.
        glassSurface = Color(0xE627161A),
        glassBorder = Color(0x73DC143C),
        shimmerBase = Color(0xFF1E1416),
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
        goldAccent = GoldBright,
        // Lightest, airiest glass (0xB8) with a GOLD rim, gold-tinted
        // shimmer, emerald primary glow + GOLD secondary glow.
        glassSurface = Color(0xB81D1913),
        glassBorder = Color(0x66D4AF37),
        shimmerBase = Color(0xFF1D1913),
        shimmerHighlight = Color(0xFF3A3222),
        heroAmbientPrimary = Color(0x3D50C878),
        heroAmbientSecondary = Color(0x40E9C767),
        dubBadgeContainer = Color(0xFF123923),
        dubBadgeContent = Color(0xFF7DE8A0),
        subBadgeContainer = Color(0xFF47101E),
        subBadgeContent = Color(0xFFFF96AA),
      )

    // 1.0.12: the four new themes. Glass follows each theme's own
    // surface + line colour; subtitle/audio chips use the theme's
    // chip / chip-text (dub is removed, so both badge pairs use them).
    AppThemeMode.GOLD ->
      MehrExtendedColors(
        emeraldAccent = EmeraldGreen,
        crimsonAccent = CrimsonRed,
        goldAccent = Color(0xFFFFC531),
        glassSurface = Color(0xCC241B12),
        glassBorder = Color(0x66FFC531),
        shimmerBase = Color(0xFF1C150E),
        shimmerHighlight = Color(0xFF332917),
        heroAmbientPrimary = Color(0x40FFC531),
        heroAmbientSecondary = Color(0x207ED3C6),
        dubBadgeContainer = Color(0xFF173F3B),
        dubBadgeContent = Color(0xFF8FE3D4),
        subBadgeContainer = Color(0xFF173F3B),
        subBadgeContent = Color(0xFF8FE3D4),
      )

    AppThemeMode.EMERALD_CINEMA ->
      MehrExtendedColors(
        emeraldAccent = Color(0xFF34D399),
        crimsonAccent = CrimsonRed,
        goldAccent = Color(0xFFE8B84B),
        glassSurface = Color(0xCC14231B),
        glassBorder = Color(0x66E8B84B),
        shimmerBase = Color(0xFF0D1A12),
        shimmerHighlight = Color(0xFF223528),
        heroAmbientPrimary = Color(0x4034D399),
        heroAmbientSecondary = Color(0x40E8B84B),
        dubBadgeContainer = Color(0xFF3A1622),
        dubBadgeContent = Color(0xFFF093B4),
        subBadgeContainer = Color(0xFF3A1622),
        subBadgeContent = Color(0xFFF093B4),
      )

    AppThemeMode.VIOLET_NIGHT ->
      MehrExtendedColors(
        emeraldAccent = EmeraldGreen,
        crimsonAccent = CrimsonRed,
        goldAccent = Color(0xFFFFC65C),
        glassSurface = Color(0xCC1E1836),
        glassBorder = Color(0x66A78BFA),
        shimmerBase = Color(0xFF171226),
        shimmerHighlight = Color(0xFF2B2450),
        heroAmbientPrimary = Color(0x40A78BFA),
        heroAmbientSecondary = Color(0x24F0A6C0),
        dubBadgeContainer = Color(0xFF33255E),
        dubBadgeContent = Color(0xFFCDBFFB),
        subBadgeContainer = Color(0xFF33255E),
        subBadgeContent = Color(0xFFCDBFFB),
      )

    AppThemeMode.OCEAN_CALM ->
      MehrExtendedColors(
        emeraldAccent = EmeraldGreen,
        crimsonAccent = CrimsonRed,
        goldAccent = Color(0xFFFFC65C),
        glassSurface = Color(0xCC0F2133),
        glassBorder = Color(0x662EC4D8),
        shimmerBase = Color(0xFF0A1826),
        shimmerHighlight = Color(0xFF1B3A52),
        heroAmbientPrimary = Color(0x402EC4D8),
        heroAmbientSecondary = Color(0x247DD3A8),
        dubBadgeContainer = Color(0xFF123B4A),
        dubBadgeContent = Color(0xFF8FE3F2),
        subBadgeContainer = Color(0xFF123B4A),
        subBadgeContent = Color(0xFF8FE3F2),
      )
  }
