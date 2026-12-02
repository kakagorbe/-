package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.domain.model.AppThemeMode

// 1.0.13 (Phase 3): structural theme styles.
//
// Colours alone stopped differentiating the themes — every theme was the
// same screens in another tint. Each theme now also carries a structural
// identity: how its hero is framed, how its episode cards look, how its
// bottom nav is shaped, what texture it carries, and which display face
// its titles use. Components read LocalMehrThemeStyle and adjust only
// their framing/borders/shapes — layout, navigation and behaviour are
// identical in every theme, so nothing functional can break by switching.

enum class HeroFrame {
  /** No extra framing (Emerald, Ocean). */
  NONE,
  /** Two nested gold rules around the hero (Royal, Emerald Cinema, Blend, Gold). */
  DOUBLE_GOLD,
  /** Cut corners + glow edge (Crimson, Neon). */
  CLIPPED,
  /** Translucent glass border (Violet, Glass). */
  GLASS,
  /** Thick white frame + red offset shadow (Manga). */
  THICK_WHITE,
}

enum class EpisodeCardStyle {
  STANDARD,
  /** Cinema ticket: big number stub + perforated divider + edge notches. */
  TICKET,
  /** Cut corners + glow border. */
  CLIPPED,
  /** Frosted glass card. */
  GLASS,
  /** Sticker: white frame + red offset shadow. */
  STICKER,
}

enum class NavStyle {
  STANDARD,
  /** Gold rule on top of the bar. */
  GOLD_LINE,
  /** Floating translucent capsule. */
  CAPSULE,
  /** Thick white frame + red offset shadow. */
  THICK,
  /** Cut corners + glow border. */
  CLIPPED,
}

enum class CardTexture {
  NONE,
  /** Faint horizontal scanlines (Neon). */
  SCANLINES,
  /** Halftone dot grid (Manga). */
  HALFTONE,
}

enum class DisplayFont {
  /** The user's picked font (Vazirmatn / Plex / Shabnam). */
  SYSTEM,
  /** Lalezar display face for titles (Royal, Emerald Cinema, Manga). */
  LALEZAR,
  /** Vazirmatn ExtraBold headings (Crimson, Neon, Glass). */
  BLACK,
}

data class MehrThemeStyle(
  val heroFrame: HeroFrame,
  val episodeCardStyle: EpisodeCardStyle,
  val navStyle: NavStyle,
  val cardTexture: CardTexture,
  val displayFont: DisplayFont,
  /** Gold rule under section headers / on top of the nav bar. */
  val goldLine: Boolean,
  /** Glow accent for neon/clipped themes (null = no glow). */
  val glowColor: Color?,
  /** Shape of episode cards. */
  val episodeCardShape: Shape,
  /** Shape of posters (hero poster + grid cards). */
  val posterShape: Shape,
  /** Ticket perforation notches on episode cards. */
  val ticketNotch: Boolean,
)

val LocalMehrThemeStyle = staticCompositionLocalOf { themeStyleFor(AppThemeMode.EMERALD) }

fun themeStyleFor(themeMode: AppThemeMode): MehrThemeStyle =
  when (themeMode) {
    AppThemeMode.EMERALD ->
      MehrThemeStyle(
        heroFrame = HeroFrame.NONE,
        episodeCardStyle = EpisodeCardStyle.STANDARD,
        navStyle = NavStyle.STANDARD,
        cardTexture = CardTexture.NONE,
        displayFont = DisplayFont.SYSTEM,
        goldLine = false,
        glowColor = null,
        episodeCardShape = RoundedCornerShape(18.dp),
        posterShape = RoundedCornerShape(16.dp),
        ticketNotch = false,
      )
    AppThemeMode.CRIMSON ->
      MehrThemeStyle(
        heroFrame = HeroFrame.CLIPPED,
        episodeCardStyle = EpisodeCardStyle.CLIPPED,
        navStyle = NavStyle.CLIPPED,
        cardTexture = CardTexture.NONE,
        displayFont = DisplayFont.BLACK,
        goldLine = false,
        glowColor = CrimsonRed,
        episodeCardShape = CutCornerShape(10.dp),
        posterShape = CutCornerShape(12.dp),
        ticketNotch = false,
      )
    AppThemeMode.BLEND ->
      MehrThemeStyle(
        heroFrame = HeroFrame.DOUBLE_GOLD,
        episodeCardStyle = EpisodeCardStyle.STANDARD,
        navStyle = NavStyle.GOLD_LINE,
        cardTexture = CardTexture.NONE,
        displayFont = DisplayFont.SYSTEM,
        goldLine = true,
        glowColor = null,
        episodeCardShape = RoundedCornerShape(18.dp),
        posterShape = RoundedCornerShape(16.dp),
        ticketNotch = false,
      )
    AppThemeMode.GOLD ->
      MehrThemeStyle(
        heroFrame = HeroFrame.DOUBLE_GOLD,
        episodeCardStyle = EpisodeCardStyle.STANDARD,
        navStyle = NavStyle.GOLD_LINE,
        cardTexture = CardTexture.NONE,
        displayFont = DisplayFont.SYSTEM,
        goldLine = true,
        glowColor = null,
        episodeCardShape = RoundedCornerShape(18.dp),
        posterShape = RoundedCornerShape(16.dp),
        ticketNotch = false,
      )
    // Royal Cinema v2: the deepest upgrade — ticket episode cards,
    // double gold frame everywhere, Lalezar display titles.
    AppThemeMode.EMERALD_CINEMA ->
      MehrThemeStyle(
        heroFrame = HeroFrame.DOUBLE_GOLD,
        episodeCardStyle = EpisodeCardStyle.TICKET,
        navStyle = NavStyle.GOLD_LINE,
        cardTexture = CardTexture.NONE,
        displayFont = DisplayFont.LALEZAR,
        goldLine = true,
        glowColor = null,
        episodeCardShape = RoundedCornerShape(13.dp),
        posterShape = RoundedCornerShape(13.dp),
        ticketNotch = true,
      )
    AppThemeMode.VIOLET_NIGHT ->
      MehrThemeStyle(
        heroFrame = HeroFrame.GLASS,
        episodeCardStyle = EpisodeCardStyle.GLASS,
        navStyle = NavStyle.STANDARD,
        cardTexture = CardTexture.NONE,
        displayFont = DisplayFont.SYSTEM,
        goldLine = false,
        glowColor = Color(0xFFA78BFA),
        episodeCardShape = RoundedCornerShape(20.dp),
        posterShape = RoundedCornerShape(20.dp),
        ticketNotch = false,
      )
    AppThemeMode.OCEAN_CALM ->
      MehrThemeStyle(
        heroFrame = HeroFrame.NONE,
        episodeCardStyle = EpisodeCardStyle.STANDARD,
        navStyle = NavStyle.STANDARD,
        cardTexture = CardTexture.NONE,
        displayFont = DisplayFont.SYSTEM,
        goldLine = false,
        glowColor = Color(0xFF2EC4D8),
        episodeCardShape = RoundedCornerShape(8.dp),
        posterShape = RoundedCornerShape(8.dp),
        ticketNotch = false,
      )
    // 1.0.13: the four new sample directions. Royal uses the exact
    // sample tokens (same colours as the app's identity) with the
    // Royal-v2 structure; Neon/Glass/Manga carry their own structure.
    AppThemeMode.ROYAL_CINEMA ->
      MehrThemeStyle(
        heroFrame = HeroFrame.DOUBLE_GOLD,
        episodeCardStyle = EpisodeCardStyle.TICKET,
        navStyle = NavStyle.GOLD_LINE,
        cardTexture = CardTexture.NONE,
        displayFont = DisplayFont.LALEZAR,
        goldLine = true,
        glowColor = null,
        episodeCardShape = RoundedCornerShape(13.dp),
        posterShape = RoundedCornerShape(13.dp),
        ticketNotch = true,
      )
    AppThemeMode.NEON_TOKYO ->
      MehrThemeStyle(
        heroFrame = HeroFrame.CLIPPED,
        episodeCardStyle = EpisodeCardStyle.CLIPPED,
        navStyle = NavStyle.CLIPPED,
        cardTexture = CardTexture.SCANLINES,
        displayFont = DisplayFont.BLACK,
        goldLine = false,
        glowColor = Color(0xFF00E0FF),
        episodeCardShape = CutCornerShape(10.dp),
        posterShape = CutCornerShape(12.dp),
        ticketNotch = false,
      )
    AppThemeMode.GLASS_LIGHT ->
      MehrThemeStyle(
        heroFrame = HeroFrame.GLASS,
        episodeCardStyle = EpisodeCardStyle.GLASS,
        navStyle = NavStyle.CAPSULE,
        cardTexture = CardTexture.NONE,
        displayFont = DisplayFont.BLACK,
        goldLine = false,
        glowColor = null,
        episodeCardShape = RoundedCornerShape(20.dp),
        posterShape = RoundedCornerShape(20.dp),
        ticketNotch = false,
      )
    AppThemeMode.MANGA ->
      MehrThemeStyle(
        heroFrame = HeroFrame.THICK_WHITE,
        episodeCardStyle = EpisodeCardStyle.STICKER,
        navStyle = NavStyle.THICK,
        cardTexture = CardTexture.HALFTONE,
        displayFont = DisplayFont.LALEZAR,
        goldLine = false,
        glowColor = null,
        episodeCardShape = RoundedCornerShape(3.dp),
        posterShape = RoundedCornerShape(3.dp),
        ticketNotch = false,
      )
  }

/**
 * A shape with all four corners cut at 45 degrees (cyberpunk / clipped
 * look for Crimson and Neon). The cut is a fixed dp value, so the shape
 * is stable across densities.
 */
class CutCornerShape(private val cut: Dp) : Shape {
  override fun createOutline(
    size: Size,
    layoutDirection: LayoutDirection,
    density: Density,
  ): Outline {
    val c = with(density) { cut.toPx() }.coerceAtMost(minOf(size.width, size.height) / 2f)
    val path =
      Path().apply {
        moveTo(c, 0f)
        lineTo(size.width - c, 0f)
        lineTo(size.width, c)
        lineTo(size.width, size.height - c)
        lineTo(size.width - c, size.height)
        lineTo(c, size.height)
        lineTo(0f, size.height - c)
        lineTo(0f, c)
        close()
      }
    return Outline.Generic(path)
  }
}

/**
 * The theme's texture, drawn behind content (scanlines for Neon,
 * halftone dots for Manga). Static, very low alpha, no animation —
 * a full-screen animated texture would cost battery on every frame.
 * Call sites: bottom nav bar (Neon) and episode cards (Manga).
 */
fun Modifier.themeTexture(style: MehrThemeStyle): Modifier =
  when (style.cardTexture) {
    CardTexture.SCANLINES ->
      this.drawBehind {
        val step = 5.dp.toPx()
        var y = 0f
        while (y < size.height) {
          drawLine(
            color = Color.White.copy(alpha = 0.05f),
            start = Offset(0f, y),
            end = Offset(size.width, y),
            strokeWidth = 1f,
          )
          y += step
        }
      }
    CardTexture.HALFTONE ->
      this.drawBehind {
        val step = 9.dp.toPx()
        val r = 1.1.dp.toPx()
        var y = step / 2f
        var row = 0
        while (y < size.height) {
          var x = step / 2f + if (row % 2 == 0) 0f else step / 2f
          while (x < size.width) {
            drawCircle(
              color = Color.White.copy(alpha = 0.09f),
              radius = r,
              center = Offset(x, y),
            )
            x += step
          }
          y += step
          row++
        }
      }
    CardTexture.NONE -> this
  }
