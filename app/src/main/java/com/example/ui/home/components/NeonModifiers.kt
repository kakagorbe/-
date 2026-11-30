@file:OptIn(androidx.compose.animation.ExperimentalSharedTransitionApi::class)

package com.example.ui.home.components

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
 * Provides a softly pulsing alpha multiplier for the 1.dp Neon Edge Glow border.
 */
@Composable
fun rememberNeonPulseAlpha(
  minAlpha: Float = 0.42f,
  maxAlpha: Float = 0.92f,
  durationMs: Int = 2400,
): Float {
  val transition = rememberInfiniteTransition(label = "neon_edge_pulse")
  val alpha by
    transition.animateFloat(
      initialValue = minAlpha,
      targetValue = maxAlpha,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = durationMs, easing = LinearEasing),
          repeatMode = RepeatMode.Reverse,
        ),
      label = "neon_pulse_alpha",
    )
  return alpha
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
