package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp
import com.example.domain.model.AppThemeMode

// Default (Emerald) shapes: soft, calm, rounded — unchanged.
val MehrShapes =
  Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
  )

/**
 * Structural shape per theme — part of making the themes actually differ
 * instead of only re-tinting the primary colour:
 *
 * - EMERALD: soft and calm, the existing rounded shapes.
 * - CRIMSON: sharp, cinematic cuts — noticeably more angular everywhere,
 *   matching the aggressive action-oriented character.
 * - BLEND: mixed on purpose — sharp small shapes (chips, badges) against
 *   very round large shapes (hero cards, sheets), so it reads as neither
 *   Emerald nor Crimson at a glance.
 */
fun shapesForTheme(themeMode: AppThemeMode): Shapes =
  when (themeMode) {
    AppThemeMode.EMERALD -> MehrShapes
    // 1.0.3: sharper corners than Emerald, so Crimson feels like a
    // different theme, not the same cards in another colour.
    AppThemeMode.CRIMSON ->
      Shapes(
        extraSmall = RoundedCornerShape(2.dp),
        small = RoundedCornerShape(4.dp),
        medium = RoundedCornerShape(8.dp),
        large = RoundedCornerShape(12.dp),
        extraLarge = RoundedCornerShape(16.dp),
      )
    AppThemeMode.BLEND ->
      Shapes(
        extraSmall = RoundedCornerShape(2.dp),
        small = RoundedCornerShape(12.dp),
        medium = RoundedCornerShape(20.dp),
        large = RoundedCornerShape(28.dp),
        extraLarge = RoundedCornerShape(40.dp),
      )
    // 1.0.13: every theme now has its own radii. Gold is warmer and
    // rounder than Emerald; Emerald Cinema takes the Royal radii
    // (13/9 from the samples); Violet keeps its mixed set; Ocean
    // keeps its sharp set.
    AppThemeMode.GOLD ->
      Shapes(
        extraSmall = RoundedCornerShape(8.dp),
        small = RoundedCornerShape(14.dp),
        medium = RoundedCornerShape(20.dp),
        large = RoundedCornerShape(28.dp),
        extraLarge = RoundedCornerShape(38.dp),
      )
    AppThemeMode.EMERALD_CINEMA ->
      Shapes(
        extraSmall = RoundedCornerShape(9.dp),
        small = RoundedCornerShape(13.dp),
        medium = RoundedCornerShape(20.dp),
        large = RoundedCornerShape(28.dp),
        extraLarge = RoundedCornerShape(36.dp),
      )
    AppThemeMode.VIOLET_NIGHT ->
      Shapes(
        extraSmall = RoundedCornerShape(2.dp),
        small = RoundedCornerShape(12.dp),
        medium = RoundedCornerShape(20.dp),
        large = RoundedCornerShape(28.dp),
        extraLarge = RoundedCornerShape(40.dp),
      )
    AppThemeMode.OCEAN_CALM ->
      Shapes(
        extraSmall = RoundedCornerShape(2.dp),
        small = RoundedCornerShape(4.dp),
        medium = RoundedCornerShape(8.dp),
        large = RoundedCornerShape(12.dp),
        extraLarge = RoundedCornerShape(16.dp),
      )
    // 1.0.13: the four new directions use the samples' exact radii
    // (card / small): Royal 13/9, Neon 5/4, Glass 20/14, Manga 3/2.
    AppThemeMode.ROYAL_CINEMA ->
      Shapes(
        extraSmall = RoundedCornerShape(9.dp),
        small = RoundedCornerShape(13.dp),
        medium = RoundedCornerShape(18.dp),
        large = RoundedCornerShape(26.dp),
        extraLarge = RoundedCornerShape(34.dp),
      )
    AppThemeMode.NEON_TOKYO ->
      Shapes(
        extraSmall = RoundedCornerShape(4.dp),
        small = RoundedCornerShape(5.dp),
        medium = RoundedCornerShape(8.dp),
        large = RoundedCornerShape(12.dp),
        extraLarge = RoundedCornerShape(16.dp),
      )
    AppThemeMode.GLASS_LIGHT ->
      Shapes(
        extraSmall = RoundedCornerShape(14.dp),
        small = RoundedCornerShape(20.dp),
        medium = RoundedCornerShape(26.dp),
        large = RoundedCornerShape(32.dp),
        extraLarge = RoundedCornerShape(40.dp),
      )
    AppThemeMode.MANGA ->
      Shapes(
        extraSmall = RoundedCornerShape(2.dp),
        small = RoundedCornerShape(3.dp),
        medium = RoundedCornerShape(5.dp),
        large = RoundedCornerShape(8.dp),
        extraLarge = RoundedCornerShape(12.dp),
      )
  }
