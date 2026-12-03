@file:OptIn(androidx.compose.animation.ExperimentalSharedTransitionApi::class)

package com.example.ui.home.components

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Provides the alpha multiplier for the 1.dp Neon Edge Glow border.
 *
 * 1.0.20 (performance): STATIC now. This used to softly pulse
 * (an always-on looping transition, 2400ms) — an always-on animation
 * recomposing every Neon glow on every frame.
 * Amin's rule is no continuous/infinite animations, so the glow is
 * now a fixed alpha: the midpoint of [minAlpha]..[maxAlpha], the
 * average of what the pulse showed. Same signature, so every call
 * site is untouched; the glow keeps its look, it just stops
 * breathing. [durationMs] is kept for call-site compatibility and
 * is now ignored.
 */
@Composable
fun rememberNeonPulseAlpha(
  minAlpha: Float = 0.42f,
  maxAlpha: Float = 0.92f,
  durationMs: Int = 2400,
): Float {
  return (minAlpha + maxAlpha) / 2f
}

/**
 * Draws a crisp 1.dp glowing neon border in the active theme accent color without heavy drop shadows.
 */
@Composable
fun Modifier.neonEdgeGlow(
  shape: Shape,
  enabled: Boolean = true,
  accentColor: Color = MaterialTheme.colorScheme.primary,
  secondaryAccent: Color = MaterialTheme.colorScheme.secondary,
  pulseAlpha: Float = rememberNeonPulseAlpha(),
  borderWidth: Dp = 1.dp,
): Modifier {
  if (!enabled) return this
  return this
    .drawBehind {
      drawRect(
        brush =
          Brush.radialGradient(
            colors = listOf(accentColor.copy(alpha = pulseAlpha * 0.14f), Color.Transparent),
          )
      )
    }
    .border(
      width = borderWidth,
      brush =
        Brush.linearGradient(
          colors =
            listOf(
              accentColor.copy(alpha = pulseAlpha),
              secondaryAccent.copy(alpha = pulseAlpha * 0.65f),
              accentColor.copy(alpha = pulseAlpha * 0.85f),
            )
        ),
      shape = shape,
    )
}

/**
 * Subtle 3D perspective tilt driven by gyroscope parallax and press interaction,
 * paired with a reactive neon edge glow when pressed/held.
 */
fun Modifier.tilt3DCard(
  shape: Shape,
  interactionSource: InteractionSource,
  parallaxOffset: ParallaxOffset = ParallaxOffset(),
  maxTiltDegrees: Float = 4.5f,
): Modifier = composed {
  val isPressed by interactionSource.collectIsPressedAsState()
  val pressScale by
    animateFloatAsState(
      targetValue = if (isPressed) 0.965f else 1f,
      animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
      label = "card_3d_scale",
    )
  val pressTiltX by
    animateFloatAsState(
      targetValue = if (isPressed) 3.5f else 0f,
      animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
      label = "card_3d_press_tilt",
    )
  val glowBorderModifier =
    if (isPressed) {
      Modifier.neonEdgeGlow(
        shape = shape,
        enabled = true,
        accentColor = MaterialTheme.colorScheme.primary,
        secondaryAccent = MaterialTheme.colorScheme.secondary,
        pulseAlpha = 0.95f,
        borderWidth = 1.5.dp,
      )
    } else {
      Modifier
    }

  this
    .graphicsLayer {
      cameraDistance = 14f * density
      scaleX = pressScale
      scaleY = pressScale
      rotationY = (parallaxOffset.x * maxTiltDegrees).coerceIn(-6f, 6f)
      rotationX = ((-parallaxOffset.y * maxTiltDegrees) + pressTiltX).coerceIn(-6f, 6f)
    }
    .then(glowBorderModifier)
}

/**
 * Liquid Morph SharedElementTransition modifier when SharedTransitionScope & AnimatedVisibilityScope
 * are available, with stable semantic tagging fallback.
 */
fun Modifier.liquidMorphPoster(
  sharedKey: String,
  sharedTransitionScope: SharedTransitionScope? = null,
  animatedVisibilityScope: AnimatedVisibilityScope? = null,
): Modifier = composed {
  val tagged = this.semantics { testTag = "poster_shared_element_$sharedKey" }
  if (sharedTransitionScope != null && animatedVisibilityScope != null) {
    with(sharedTransitionScope) {
      tagged.sharedElement(
        state = rememberSharedContentState(key = sharedKey),
        animatedVisibilityScope = animatedVisibilityScope,
      )
    }
  } else {
    tagged
  }
}

fun Modifier.liquidMorphPosterPlaceholder(animeId: Int): Modifier =
  this.semantics { testTag = "poster_shared_element_$animeId" }

/**
 * Safely parses an AniList hex color string (e.g. "#e4a150") into a Compose Color,
 * returning null if absent or malformed.
 */
fun parseHexColorOrNull(hex: String?): Color? {
  if (hex.isNullOrBlank()) return null
  return runCatching { Color(android.graphics.Color.parseColor(hex.trim())) }.getOrNull()
}
