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
private val EmeraldBackground = Color(0xFF08130C)
private val EmeraldSurface = Color(0xFF12211A)
private val EmeraldSurfaceLowest = Color(0xFF071009)
private val EmeraldSurfaceLow = Color(0xFF0D1A11)
private val EmeraldSurfaceHigh = Color(0xFF1E3325)
private val EmeraldSurfaceHighest = Color(0xFF2A4232)

// Crimson — wine-black (1.0.3: deeper wine neutrals so the theme
// reads wine-red, not plain black — primaries untouched)
private val CrimsonBackground = Color(0xFF16090C)
private val CrimsonSurface = Color(0xFF2A171B)
private val CrimsonSurfaceLowest = Color(0xFF120709)
private val CrimsonSurfaceLow = Color(0xFF1D0D11)
private val CrimsonSurfaceHigh = Color(0xFF40232C)
private val CrimsonSurfaceHighest = Color(0xFF4E2D37)

// Blend — warm bronze-black (neither green nor wine)
private val BlendBackground = Color(0xFF0E0C09)
private val BlendSurface = Color(0xFF201B13)
private val BlendSurfaceLowest = Color(0xFF0B0906)
private val BlendSurfaceLow = Color(0xFF14110D)
private val BlendSurfaceHigh = Color(0xFF2E2519)
private val BlendSurfaceHighest = Color(0xFF3D3220)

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
    onSurfaceVariant = Color(0xFFB9D6C2),
    surfaceContainerLowest = EmeraldSurfaceLowest,
    surfaceContainerLow = EmeraldSurfaceLow,
    surfaceContainer = EmeraldSurface,
    surfaceContainerHigh = EmeraldSurfaceHigh,
    surfaceContainerHighest = EmeraldSurfaceHighest,
    outline = Color(0xFF33594A),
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
    onSurfaceVariant = Color(0xFFE2C2C9),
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
    onSurfaceVariant = Color(0xFFD6CDB4),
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
private val GoldWarmBackground = Color(0xFF140F0A)
private val GoldWarmSurface = Color(0xFF271D11)
private val GoldWarmSurfaceLowest = Color(0xFF0F0B07)
private val GoldWarmSurfaceLow = Color(0xFF1C150E)
private val GoldWarmSurfaceHigh = Color(0xFF342917)
private val GoldWarmSurfaceHighest = Color(0xFF463722)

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
    onSurfaceVariant = Color(0xFFCDBD9E),
    surfaceContainerLowest = GoldWarmSurfaceLowest,
    surfaceContainerLow = GoldWarmSurfaceLow,
    surfaceContainer = GoldWarmSurface,
    surfaceContainerHigh = GoldWarmSurfaceHigh,
    surfaceContainerHighest = GoldWarmSurfaceHighest,
    outline = Color(0x38FFC531),
    outlineVariant = Color(0x1AFFC531),
    error = Color(0xFFFF6B6B),
    onError = Color(0xFF370003),
  )

// Emerald Cinema — زمردی سینمایی: a stronger emerald; gold (#E8B84B)
// is only the gold line / emphasis, never the primary accent; crimson
// is only for the subtitle chip.
private val EmeraldCinemaBackground = Color(0xFF0A120E)
private val EmeraldCinemaSurface = Color(0xFF15251C)
private val EmeraldCinemaSurfaceLowest = Color(0xFF060D08)
private val EmeraldCinemaSurfaceLow = Color(0xFF0D1A12)
private val EmeraldCinemaSurfaceHigh = Color(0xFF1E3327)
private val EmeraldCinemaSurfaceHighest = Color(0xFF283F31)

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
    onSurfaceVariant = Color(0xFFAAC6B4),
    surfaceContainerLowest = EmeraldCinemaSurfaceLowest,
    surfaceContainerLow = EmeraldCinemaSurfaceLow,
    surfaceContainer = EmeraldCinemaSurface,
    surfaceContainerHigh = EmeraldCinemaSurfaceHigh,
    surfaceContainerHighest = EmeraldCinemaSurfaceHighest,
    outline = Color(0x40E8B84B),
    outlineVariant = Color(0x1FE8B84B),
    error = Color(0xFFFF6B6B),
    onError = Color(0xFF370003),
  )

// Violet Night — بنفش شبانه: violet-tinted line, NO gold line.
private val VioletNightBackground = Color(0xFF110E1E)
private val VioletNightSurface = Color(0xFF211B3A)
private val VioletNightSurfaceLowest = Color(0xFF0B0817)
private val VioletNightSurfaceLow = Color(0xFF171226)
private val VioletNightSurfaceHigh = Color(0xFF2C244E)
private val VioletNightSurfaceHighest = Color(0xFF382F60)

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
    onSurfaceVariant = Color(0xFFBDB2D8),
    surfaceContainerLowest = VioletNightSurfaceLowest,
    surfaceContainerLow = VioletNightSurfaceLow,
    surfaceContainer = VioletNightSurface,
    surfaceContainerHigh = VioletNightSurfaceHigh,
    surfaceContainerHighest = VioletNightSurfaceHighest,
    outline = Color(0x40A78BFA),
    outlineVariant = Color(0x1FA78BFA),
    error = Color(0xFFFF7D7D),
    onError = Color(0xFF3B0004),
  )

// Ocean Calm — اقیانوس آرام: turquoise-tinted line, NO gold line.
private val OceanCalmBackground = Color(0xFF071019)
private val OceanCalmSurface = Color(0xFF102437)
private val OceanCalmSurfaceLowest = Color(0xFF050D14)
private val OceanCalmSurfaceLow = Color(0xFF0A1826)
private val OceanCalmSurfaceHigh = Color(0xFF193650)
private val OceanCalmSurfaceHighest = Color(0xFF24466E)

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
    onSurfaceVariant = Color(0xFFA2BDD2),
    surfaceContainerLowest = OceanCalmSurfaceLowest,
    surfaceContainerLow = OceanCalmSurfaceLow,
    surfaceContainer = OceanCalmSurface,
    surfaceContainerHigh = OceanCalmSurfaceHigh,
    surfaceContainerHighest = OceanCalmSurfaceHighest,
    outline = Color(0x3D2EC4D8),
    outlineVariant = Color(0x1A2EC4D8),
    error = Color(0xFFFF6B6B),
    onError = Color(0xFF370003),
  )

// 1.0.13 (Phase 3): the four sample directions as themes. Tokens are
// the samples page's exact CSS values — do not "improve" the hex codes.
// surface2 maps to surfaceContainerHigh (the app's second surface);
// glass surfaces stay translucent in extendedColors below, while the
// ColorScheme itself uses solid composites (Glass: white 9%/13% over
// the background, muted = white 62% over the background).

// Royal Cinema — سینمای سلطنتی: the upgraded main-theme language.
// Same colours as the app's identity (emerald #10b981, crimson
// #b3122e, gold #d9b64a); the upgrade is structural (ThemeStyle).
private val RoyalCinemaBackground = Color(0xFF0A0F0C)
private val RoyalCinemaSurface = Color(0xFF131B15)
private val RoyalCinemaSurfaceLowest = Color(0xFF060A07)
private val RoyalCinemaSurfaceLow = Color(0xFF0D130E)
private val RoyalCinemaSurfaceHigh = Color(0xFF182219)
private val RoyalCinemaSurfaceHighest = Color(0xFF1F2C20)

val RoyalCinemaDarkColorScheme: ColorScheme =
  darkColorScheme(
    primary = Color(0xFF10B981),
    onPrimary = Color(0xFF04150D),
    primaryContainer = Color(0xFF0E3D2C),
    onPrimaryContainer = Color(0xFFA7F3D0),
    secondary = Color(0xFFB3122E),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFF3A1622),
    onSecondaryContainer = Color(0xFFF093B4),
    tertiary = Color(0xFFD9B64A),
    onTertiary = Color(0xFF241A04),
    tertiaryContainer = Color(0xFF3A2C10),
    onTertiaryContainer = Color(0xFFF3DFA0),
    background = RoyalCinemaBackground,
    onBackground = Color(0xFFF3ECD9),
    surface = RoyalCinemaSurface,
    onSurface = Color(0xFFF3ECD9),
    surfaceVariant = RoyalCinemaSurfaceHigh,
    onSurfaceVariant = Color(0xFF9DB1A1),
    surfaceContainerLowest = RoyalCinemaSurfaceLowest,
    surfaceContainerLow = RoyalCinemaSurfaceLow,
    surfaceContainer = RoyalCinemaSurface,
    surfaceContainerHigh = RoyalCinemaSurfaceHigh,
    surfaceContainerHighest = RoyalCinemaSurfaceHighest,
    outline = Color(0x47D9B64A),
    outlineVariant = Color(0x2ED9B64A),
    error = Color(0xFFFF6B6B),
    onError = Color(0xFF370003),
  )

// Neon Tokyo — نئون توکیو: cyberpunk cyan/pink on near-black.
private val NeonTokyoBackground = Color(0xFF04060E)
private val NeonTokyoSurface = Color(0xFF0B1122)
private val NeonTokyoSurfaceLowest = Color(0xFF02040A)
private val NeonTokyoSurfaceLow = Color(0xFF060A18)
private val NeonTokyoSurfaceHigh = Color(0xFF101830)
private val NeonTokyoSurfaceHighest = Color(0xFF16203C)

val NeonTokyoDarkColorScheme: ColorScheme =
  darkColorScheme(
    primary = Color(0xFF00E0FF),
    onPrimary = Color(0xFF001318),
    primaryContainer = Color(0xFF0A2E3D),
    onPrimaryContainer = Color(0xFF7DEEFF),
    secondary = Color(0xFFFF2E7E),
    onSecondary = Color(0xFF2B0015),
    secondaryContainer = Color(0xFF3D0A24),
    onSecondaryContainer = Color(0xFFFFB1D1),
    tertiary = Color(0xFFFFE14D),
    onTertiary = Color(0xFF241A04),
    tertiaryContainer = Color(0xFF3D350B),
    onTertiaryContainer = Color(0xFFFFF3B0),
    background = NeonTokyoBackground,
    onBackground = Color(0xFFEAF6FF),
    surface = NeonTokyoSurface,
    onSurface = Color(0xFFEAF6FF),
    surfaceVariant = NeonTokyoSurfaceHigh,
    onSurfaceVariant = Color(0xFF7F93B8),
    surfaceContainerLowest = NeonTokyoSurfaceLowest,
    surfaceContainerLow = NeonTokyoSurfaceLow,
    surfaceContainer = NeonTokyoSurface,
    surfaceContainerHigh = NeonTokyoSurfaceHigh,
    surfaceContainerHighest = NeonTokyoSurfaceHighest,
    outline = Color(0x4D00E0FF),
    outlineVariant = Color(0x2600E0FF),
    error = Color(0xFFFF7D7D),
    onError = Color(0xFF3B0004),
  )

// Glass & Light — شیشه و نور: frosted glass. The ColorScheme uses
// solid composites of the sample's translucent whites over #0d1526
// (surface = white 9%, surface2 = white 13%, muted = white 62%);
// the real translucency lives in extendedColors' glassSurface.
private val GlassLightBackground = Color(0xFF0D1526)
private val GlassLightSurface = Color(0xFF232A3A)
private val GlassLightSurfaceLowest = Color(0xFF080D18)
private val GlassLightSurfaceLow = Color(0xFF101828)
private val GlassLightSurfaceHigh = Color(0xFF2C3342)
private val GlassLightSurfaceHighest = Color(0xFF39415A)

val GlassLightDarkColorScheme: ColorScheme =
  darkColorScheme(
    primary = Color(0xFF6FF2C4),
    onPrimary = Color(0xFF04231A),
    primaryContainer = Color(0xFF123B2E),
    onPrimaryContainer = Color(0xFFB5F7C8),
    secondary = Color(0xFFFFB86B),
    onSecondary = Color(0xFF2B1A04),
    secondaryContainer = Color(0xFF3D2A12),
    onSecondaryContainer = Color(0xFFFFE1B8),
    tertiary = Color(0xFFFFD9A0),
    onTertiary = Color(0xFF2B1A04),
    tertiaryContainer = Color(0xFF3D2A12),
    onTertiaryContainer = Color(0xFFFFE1B8),
    background = GlassLightBackground,
    onBackground = Color(0xFFFFFFFF),
    surface = GlassLightSurface,
    onSurface = Color(0xFFFFFFFF),
    surfaceVariant = GlassLightSurfaceHigh,
    onSurfaceVariant = Color(0xFFA3A6AD),
    surfaceContainerLowest = GlassLightSurfaceLowest,
    surfaceContainerLow = GlassLightSurfaceLow,
    surfaceContainer = GlassLightSurface,
    surfaceContainerHigh = GlassLightSurfaceHigh,
    surfaceContainerHighest = GlassLightSurfaceHighest,
    outline = Color(0x33FFFFFF),
    outlineVariant = Color(0x1FFFFFFF),
    error = Color(0xFFFF8A80),
    onError = Color(0xFF370003),
  )

// Black-White Manga — مانگای سیاه‌وسفید: ink black, paper white,
// red as the only colour.
private val MangaBackground = Color(0xFF101010)
private val MangaSurface = Color(0xFF1B1B1B)
private val MangaSurfaceLowest = Color(0xFF080808)
private val MangaSurfaceLow = Color(0xFF0E0E0E)
private val MangaSurfaceHigh = Color(0xFF232323)
private val MangaSurfaceHighest = Color(0xFF2E2E2E)

val MangaDarkColorScheme: ColorScheme =
  darkColorScheme(
    primary = Color(0xFFF5F5F5),
    onPrimary = Color(0xFF0D0D0D),
    primaryContainer = Color(0xFF2E2E2E),
    onPrimaryContainer = Color(0xFFFFFFFF),
    secondary = Color(0xFFE62E2E),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFF4A1010),
    onSecondaryContainer = Color(0xFFFFC2C2),
    tertiary = Color(0xFFE62E2E),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFF4A1010),
    onTertiaryContainer = Color(0xFFFFC2C2),
    background = MangaBackground,
    onBackground = Color(0xFFFFFFFF),
    surface = MangaSurface,
    onSurface = Color(0xFFFFFFFF),
    surfaceVariant = MangaSurfaceHigh,
    onSurfaceVariant = Color(0xFFA8A8A8),
    surfaceContainerLowest = MangaSurfaceLowest,
    surfaceContainerLow = MangaSurfaceLow,
    surfaceContainer = MangaSurface,
    surfaceContainerHigh = MangaSurfaceHigh,
    surfaceContainerHighest = MangaSurfaceHighest,
    outline = Color(0xFF3D3D3D),
    outlineVariant = Color(0xFF262626),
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
    AppThemeMode.ROYAL_CINEMA -> Color(0xFF10B981)
    AppThemeMode.NEON_TOKYO -> Color(0xFF00E0FF)
    AppThemeMode.GLASS_LIGHT -> Color(0xFF6FF2C4)
    AppThemeMode.MANGA -> Color(0xFFF5F5F5)
  }

/** Second accent dot in the Settings picker (the theme's accent2). */
fun themePreviewSecondary(themeMode: AppThemeMode): Color =
  when (themeMode) {
    AppThemeMode.EMERALD -> EmeraldBright
    AppThemeMode.CRIMSON -> CrimsonBright
    AppThemeMode.BLEND -> CrimsonRed
    AppThemeMode.GOLD -> Color(0xFF7ED3C6)
    AppThemeMode.EMERALD_CINEMA -> Color(0xFFE8B84B)
    AppThemeMode.VIOLET_NIGHT -> Color(0xFFF0A6C0)
    AppThemeMode.OCEAN_CALM -> Color(0xFF7DD3A8)
    AppThemeMode.ROYAL_CINEMA -> Color(0xFFB3122E)
    AppThemeMode.NEON_TOKYO -> Color(0xFFFF2E7E)
    AppThemeMode.GLASS_LIGHT -> Color(0xFFFFB86B)
    AppThemeMode.MANGA -> Color(0xFFE62E2E)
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
    shimmerHighlight = Color(0xFF31403A),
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
        glassSurface = Color(0xD6122019),
        glassBorder = Color(0x7350C878),
        shimmerBase = Color(0xFF141C15),
        shimmerHighlight = Color(0xFF2B352D),
        heroAmbientPrimary = Color(0x5250C878),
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
        glassSurface = Color(0xE62A171B),
        glassBorder = Color(0x73DC143C),
        shimmerBase = Color(0xFF1E1416),
        shimmerHighlight = Color(0xFF3A2327),
        heroAmbientPrimary = Color(0x55DC143C),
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
        glassBorder = Color(0x73D4AF37),
        shimmerBase = Color(0xFF1D1913),
        shimmerHighlight = Color(0xFF413824),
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
        shimmerHighlight = Color(0xFF3A2E18),
        heroAmbientPrimary = Color(0x4DFFC531),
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
        glassBorder = Color(0x73E8B84B),
        shimmerBase = Color(0xFF0D1A12),
        shimmerHighlight = Color(0xFF223528),
        heroAmbientPrimary = Color(0x4D34D399),
        heroAmbientSecondary = Color(0x4DE8B84B),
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
        shimmerHighlight = Color(0xFF302A58),
        heroAmbientPrimary = Color(0x4DA78BFA),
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
        shimmerHighlight = Color(0xFF1F415C),
        heroAmbientPrimary = Color(0x4D2EC4D8),
        heroAmbientSecondary = Color(0x247DD3A8),
        dubBadgeContainer = Color(0xFF123B4A),
        dubBadgeContent = Color(0xFF8FE3F2),
        subBadgeContainer = Color(0xFF123B4A),
        subBadgeContent = Color(0xFF8FE3F2),
      )

    // 1.0.13: the four new directions. Glass follows each theme's own
    // surface + line colour; subtitle/audio chips use the theme's
    // chip / chip-text (dub is removed, so both badge pairs use them).
    AppThemeMode.ROYAL_CINEMA ->
      MehrExtendedColors(
        emeraldAccent = Color(0xFF10B981),
        crimsonAccent = Color(0xFFB3122E),
        goldAccent = Color(0xFFD9B64A),
        glassSurface = Color(0xCC131B15),
        glassBorder = Color(0x66D9B64A),
        shimmerBase = Color(0xFF0D130E),
        shimmerHighlight = Color(0xFF223528),
        heroAmbientPrimary = Color(0x4010B981),
        heroAmbientSecondary = Color(0x40D9B64A),
        dubBadgeContainer = Color(0xFF3A1622),
        dubBadgeContent = Color(0xFFF093B4),
        subBadgeContainer = Color(0xFF3A1622),
        subBadgeContent = Color(0xFFF093B4),
      )

    AppThemeMode.NEON_TOKYO ->
      MehrExtendedColors(
        emeraldAccent = Color(0xFF00E0FF),
        crimsonAccent = Color(0xFFFF2E7E),
        goldAccent = Color(0xFFFFE14D),
        glassSurface = Color(0xCC0B1122),
        glassBorder = Color(0x6600E0FF),
        shimmerBase = Color(0xFF060A18),
        shimmerHighlight = Color(0xFF16203C),
        heroAmbientPrimary = Color(0x4000E0FF),
        heroAmbientSecondary = Color(0x24FF2E7E),
        dubBadgeContainer = Color(0xFF101830),
        dubBadgeContent = Color(0xFF7DEEFF),
        subBadgeContainer = Color(0xFF101830),
        subBadgeContent = Color(0xFF7DEEFF),
      )

    AppThemeMode.GLASS_LIGHT ->
      MehrExtendedColors(
        emeraldAccent = Color(0xFF6FF2C4),
        crimsonAccent = Color(0xFFFFB86B),
        goldAccent = Color(0xFFFFD9A0),
        // Real translucency here (white 9% / line white 20%) — the
        // ColorScheme above holds the solid composites for opaque use.
        glassSurface = Color(0x17FFFFFF),
        glassBorder = Color(0x33FFFFFF),
        shimmerBase = Color(0xFF101828),
        shimmerHighlight = Color(0xFF2C3342),
        heroAmbientPrimary = Color(0x406FF2C4),
        heroAmbientSecondary = Color(0x24FFB86B),
        dubBadgeContainer = Color(0x24FFFFFF),
        dubBadgeContent = Color(0xFFEAFFF5),
        subBadgeContainer = Color(0x24FFFFFF),
        subBadgeContent = Color(0xFFEAFFF5),
      )

    AppThemeMode.MANGA ->
      MehrExtendedColors(
        emeraldAccent = Color(0xFFF5F5F5),
        crimsonAccent = Color(0xFFE62E2E),
        goldAccent = Color(0xFFE62E2E),
        glassSurface = Color(0xCC1B1B1B),
        glassBorder = Color(0x663D3D3D),
        shimmerBase = Color(0xFF0E0E0E),
        shimmerHighlight = Color(0xFF2E2E2E),
        heroAmbientPrimary = Color(0x40F5F5F5),
        heroAmbientSecondary = Color(0x40E62E2E),
        dubBadgeContainer = Color(0xFF262626),
        dubBadgeContent = Color(0xFFF0F0F0),
        subBadgeContainer = Color(0xFF262626),
        subBadgeContent = Color(0xFFF0F0F0),
      )
  }
