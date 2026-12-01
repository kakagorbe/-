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
    AppThemeMode.CRIMSON ->
      Shapes(
        extraSmall = RoundedCornerShape(2.dp),
        small = RoundedCornerShape(6.dp),
        medium = RoundedCornerShape(10.dp),
        large = RoundedCornerShape(16.dp),
        extraLarge = RoundedCornerShape(20.dp),
      )
    AppThemeMode.BLEND ->
      Shapes(
        extraSmall = RoundedCornerShape(2.dp),
        small = RoundedCornerShape(12.dp),
        medium = RoundedCornerShape(20.dp),
        large = RoundedCornerShape(28.dp),
        extraLarge = RoundedCornerShape(40.dp),
      )
  }
