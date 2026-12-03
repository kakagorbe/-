package com.example.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.AppThemeMode

// 1.0.20 (Phase 3 gap-fill): Neon / Manga / Royal details.
//
// Shared helpers for the three sample directions live here instead of
// scattered across the screens, so the sample values exist in exactly
// one place. Every helper is a strict no-op outside its own theme —
// other themes keep byte-for-byte their 1.0.19 look. Colours are the
// sample tokens already in Color.kt (read from the colour scheme
// wherever a @Composable context exists, literals only where the
// sample value differs from the theme's own slot, e.g. the Royal
// button glow, which the sample fixes at rgba(16,185,129,.35) for
// both Royal and Emerald Cinema).

/** True only in Neon Tokyo — never in Crimson (it is not a sample direction). */
@Composable
fun isNeonTheme(): Boolean = LocalMehrThemeMode.current == AppThemeMode.NEON_TOKYO

/** True only in Manga (Ink Manga). */
@Composable
fun isMangaTheme(): Boolean = LocalMehrThemeMode.current == AppThemeMode.MANGA

/**
 * Neon title glow — sample: text-shadow 0 0 12px rgba(0,224,255,.45).
 * Applied to the app/details titles (hero title, details title).
 * No-op outside Neon.
 */
@Composable
fun TextStyle.withNeonTitleGlow(): TextStyle =
  if (LocalMehrThemeMode.current == AppThemeMode.NEON_TOKYO) {
    copy(
      shadow =
        Shadow(
          color = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
          offset = Offset.Zero,
          blurRadius = 12f,
        )
    )
  } else {
    this
  }

/**
 * Neon section-title glow — sample: text-shadow 0 0 8px
 * rgba(255,46,126,.5). Applied to HomeSectionHeader. No-op outside Neon.
 */
@Composable
fun TextStyle.withNeonSectionGlow(): TextStyle =
  if (LocalMehrThemeMode.current == AppThemeMode.NEON_TOKYO) {
    copy(
      shadow =
        Shadow(
          color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f),
          offset = Offset.Zero,
          blurRadius = 8f,
        )
    )
  } else {
    this
  }

/**
 * Neon full-screen scanlines — sample, verbatim:
 * repeating-linear-gradient(to bottom, transparent 0-3px,
 * rgba(255,255,255,.022) 3-4px). Static draw, no animation.
 * (The 1.0.13 card texture is a different, stronger pattern — 5px
 * step, alpha .05 — and stays untouched on the nav bar / cards.)
 *
 * 1.0.20 (performance): drawWithCache — the line positions depend
 * only on the size, so they are computed once per size change, not
 * once per draw. The overlay itself sits on its own hardware layer
 * (see ThemeScreenOverlays), so it is recorded once and not
 * re-drawn while the content underneath scrolls.
 */
fun Modifier.neonScanlines(): Modifier =
  this.drawWithCache {
    val step = 4.dp.toPx()
    val lineWidth = 1.dp.toPx()
    val lineColor = Color.White.copy(alpha = 0.022f)
    val lineYs = mutableListOf<Float>()
    var y = 3.dp.toPx()
    while (y < size.height) {
      lineYs += y
      y += step
    }
    onDrawBehind {
      lineYs.forEach { lineY ->
        drawLine(
          color = lineColor,
          start = Offset(0f, lineY),
          end = Offset(size.width, lineY),
          strokeWidth = lineWidth,
        )
      }
    }
  }

/**
 * Manga full-screen halftone — sample, verbatim:
 * radial-gradient(rgba(255,255,255,.055) 1px, transparent 1.4px),
 * 9px grid. The sample's opacity .5 is applied by the caller
 * (ThemeScreenOverlays) via Modifier.alpha, so the dots themselves
 * carry exactly .055. Static draw, no animation.
 * (The 1.0.13 card texture is a different pattern — staggered grid,
 * alpha .09 — and stays untouched on the episode cards.)
 *
 * 1.0.20 (performance): drawWithCache — the dot centres depend only
 * on the size, so they are computed once per size change, not once
 * per draw. Same hardware-layer note as neonScanlines above.
 */
fun Modifier.mangaHalftone(): Modifier =
  this.drawWithCache {
    val step = 9.dp.toPx()
    val radius = 1.dp.toPx()
    val dotColor = Color.White.copy(alpha = 0.055f)
    val dots = mutableListOf<Offset>()
    var y = step / 2f
    while (y < size.height) {
      var x = step / 2f
      while (x < size.width) {
        dots += Offset(x, y)
        x += step
      }
      y += step
    }
    onDrawBehind {
      dots.forEach { center ->
        drawCircle(
          color = dotColor,
          radius = radius,
          center = center,
        )
      }
    }
  }

/**
 * Manga hard offset shadow — sample: 3px 3px 0 #e62e2e (buttons),
 * 2px 2px 0 #e62e2e (active segment), 2.5px 2.5px 0 rgba(0,0,0,.8)
 * (stickers). A blurred elevation shadow is NOT the same thing, so
 * this draws the shape's own outline translated by [offset] behind
 * the content. Must be placed BEFORE any .clip() in the chain, or
 * the offset part gets clipped away.
 */
fun Modifier.mangaHardShadow(
  shape: Shape,
  offset: androidx.compose.ui.unit.Dp = 3.dp,
  color: Color = Color(0xFFE62E2E),
): Modifier =
  this.drawBehind {
    val outline = shape.createOutline(size, layoutDirection, this)
    translate(left = offset.toPx(), top = offset.toPx()) {
      // There is no single outline-drawing helper in this project's
      // Compose version (BOM 2024.09.00 / Compose UI 1.7.x), so draw
      // the outline explicitly per subtype. Exact same shape and
      // colour as the outline the Shape produced — the Rounded case
      // goes through a Path so all four corner radii survive.
      when (outline) {
        is Outline.Rectangle ->
          drawRect(color, topLeft = outline.rect.topLeft, size = outline.rect.size)
        is Outline.Rounded ->
          drawPath(Path().apply { addRoundRect(outline.roundRect) }, color)
        is Outline.Generic -> drawPath(outline.path, color)
      }
    }
  }

/**
 * Primary-button glow. Neon — sample: 0 0 14px rgba(0,224,255,.55).
 * Royal + Emerald Cinema — sample: 0 4px 14px rgba(16,185,129,.35)
 * (Compose shadows have no y-offset; the 4px offset is dropped and
 * the 14px blur / .35 alpha are kept). No-op in every other theme.
 */
fun Modifier.primaryButtonGlow(themeMode: AppThemeMode, shape: Shape): Modifier =
  when (themeMode) {
    AppThemeMode.NEON_TOKYO ->
      shadow(
        elevation = 14.dp,
        shape = shape,
        spotColor = Color(0xFF00E0FF).copy(alpha = 0.55f),
        ambientColor = Color(0xFF00E0FF).copy(alpha = 0.55f),
      )
    AppThemeMode.ROYAL_CINEMA, AppThemeMode.EMERALD_CINEMA ->
      shadow(
        elevation = 14.dp,
        shape = shape,
        spotColor = Color(0xFF10B981).copy(alpha = 0.35f),
        ambientColor = Color(0xFF10B981).copy(alpha = 0.35f),
      )
    else -> this
  }

/**
 * Neon badge glow — sample: 0 0 10px rgba(255,46,126,.7) on the
 * pink (#ff2e7e) badges. The caller gates it on Neon.
 */
fun Modifier.neonBadgeGlow(shape: Shape): Modifier =
  shadow(
    elevation = 10.dp,
    shape = shape,
    spotColor = Color(0xFFFF2E7E).copy(alpha = 0.7f),
    ambientColor = Color(0xFFFF2E7E).copy(alpha = 0.7f),
  )

/**
 * Primary-button shape per theme. Neon — sample chamfer: 10px cut
 * corners. Manga — the theme's radii token (3px). Every other theme
 * keeps the app's pill (100.dp).
 */
fun primaryButtonShape(themeMode: AppThemeMode): Shape =
  when (themeMode) {
    AppThemeMode.NEON_TOKYO -> CutCornerShape(10.dp)
    AppThemeMode.MANGA -> RoundedCornerShape(3.dp)
    else -> RoundedCornerShape(100.dp)
  }

/**
 * Manga tilted sticker — sample: background #e62e2e, Lalezar 10px,
 * padding 3px 9px, rotate(5deg), border 1.6px #fff, shadow 2.5px
 * 2.5px 0 rgba(0,0,0,.8). Manga only: any other theme renders
 * nothing. The TEXT itself is the caller's job and must be real
 * data (see the call sites for the exact rule); this composable
 * never invents text.
 */
@Composable
fun MangaSticker(
  text: String,
  modifier: Modifier = Modifier,
) {
  if (LocalMehrThemeMode.current != AppThemeMode.MANGA) return
  val stickerShape = RoundedCornerShape(2.dp)
  Box(
    modifier =
      modifier
        .graphicsLayer { rotationZ = 5f }
        .mangaHardShadow(
          shape = stickerShape,
          offset = 2.5.dp,
          color = Color.Black.copy(alpha = 0.8f),
        )
        .border(width = 1.6.dp, color = Color.White, shape = stickerShape)
        .background(color = MaterialTheme.colorScheme.secondary, shape = stickerShape)
        .padding(horizontal = 9.dp, vertical = 3.dp),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = text,
      style =
        TextStyle(
          fontFamily = LalezarFontFamily,
          fontSize = 10.sp,
          color = Color.White,
        ),
      maxLines = 1,
    )
  }
}

/**
 * Full-screen theme overlays, placed once in MainShell above the
 * screens and below the splash/dialogs. Plain Boxes: they never
 * handle pointer input, so taps pass straight through to the
 * screens underneath.
 *
 * - Neon: full-screen scanlines (sample values, see neonScanlines).
 * - Manga: full-screen halftone at the sample's opacity .5.
 * - Royal / Emerald Cinema / Blend / Gold (heroFrame DOUBLE_GOLD):
 *   the screen-level inset gold frame — 1px rgba(217,182,74,.14) —
 *   the second half of the double-gold frame (the hero/backdrop
 *   outline already exists from 1.0.13).
 *
 * The pattern is static, so it is pinned to its own hardware layer
 * and drawn once, not once per scroll frame.
 */
@Composable
fun ThemeScreenOverlays(
  modifier: Modifier = Modifier,
) {
  val themeMode = LocalMehrThemeMode.current
  val themeStyle = LocalMehrThemeStyle.current
  val mehrColors = LocalMehrColors.current
  val isNeon = themeMode == AppThemeMode.NEON_TOKYO
  val isManga = themeMode == AppThemeMode.MANGA
  val isDoubleGold = themeStyle.heroFrame == HeroFrame.DOUBLE_GOLD
  if (!isNeon && !isManga && !isDoubleGold) return

  Box(
    modifier =
      modifier
        .fillMaxSize()
        // Static pattern: its own hardware layer, drawn once.
        .graphicsLayer {}
        .then(
          when {
            isNeon -> Modifier.neonScanlines()
            isManga -> Modifier.mangaHalftone()
            else -> Modifier
          }
        )
        // Sample halftone opacity .5 (dots themselves are .055).
        .then(if (isManga) Modifier.alpha(0.5f) else Modifier),
  ) {
    if (isDoubleGold) {
      Box(
        modifier =
          Modifier.fillMaxSize()
            .padding(4.dp)
            .border(
              width = 1.dp,
              color = mehrColors.goldAccent.copy(alpha = 0.14f),
              shape = RoundedCornerShape(8.dp),
            )
      )
    }
  }
}
