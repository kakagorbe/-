package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.navigation.MehrTopLevelDestination
import com.example.ui.theme.CutCornerShape
import com.example.ui.theme.LocalMehrColors
import com.example.ui.theme.LocalMehrThemeStyle
import com.example.ui.theme.isNeonTheme
import com.example.ui.theme.NavStyle
import com.example.ui.theme.glassBackdropBlur
import com.example.ui.theme.themeTexture

private val PillShape = RoundedCornerShape(100.dp)

@Composable
fun MehrBottomNavBar(
  currentRoute: String?,
  onNavigate: (MehrTopLevelDestination) -> Unit,
  modifier: Modifier = Modifier,
) {
  val mehrColors = LocalMehrColors.current
  // 1.0.13 (Phase 3): the nav bar itself is per-theme now — gold line
  // (Royal / Emerald Cinema / Blend / Gold), floating capsule
  // (Glass), thick white frame + red offset shadow (Manga), cut
  // corners + glow border (Crimson / Neon). The tabs inside are
  // untouched; only the bar's framing changes.
  val themeStyle = LocalMehrThemeStyle.current
  val navShape =
    when (themeStyle.navStyle) {
      NavStyle.CAPSULE -> RoundedCornerShape(100.dp)
      NavStyle.THICK -> RoundedCornerShape(3.dp)
      NavStyle.CLIPPED -> CutCornerShape(12.dp)
      else -> RoundedCornerShape(28.dp)
    }
  val navColor =
    when (themeStyle.navStyle) {
      // Translucent: the floating capsule floats over content.
      NavStyle.CAPSULE -> MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.55f)
      else -> MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.96f)
    }
  val navBorderWidth =
    when (themeStyle.navStyle) {
      // 1.0.20 (Manga): the sample's navbar top border is 2.5px solid
      // #f2f2f2 — the app's bar carries the thick white frame all
      // round, so the whole frame is 2.5dp (was 2dp in 1.0.13).
      NavStyle.THICK -> 2.5.dp
      else -> 1.dp
    }
  val navBorderColor =
    when (themeStyle.navStyle) {
      NavStyle.GOLD_LINE -> mehrColors.goldAccent.copy(alpha = 0.7f)
      NavStyle.THICK -> Color.White
      NavStyle.CLIPPED ->
        (themeStyle.glowColor ?: MaterialTheme.colorScheme.primary).copy(alpha = 0.8f)
      // 1.0.20 (Glass): the sample's pill border is the full white-20%
      // line token (glassBorder), not the 45% alpha used elsewhere.
      NavStyle.CAPSULE -> mehrColors.glassBorder
      else -> mehrColors.glassBorder.copy(alpha = 0.45f)
    }

  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .windowInsetsPadding(WindowInsets.navigationBars)
        .padding(horizontal = 12.dp, vertical = 10.dp),
    contentAlignment = Alignment.Center,
  ) {
    Surface(
      modifier =
        Modifier.fillMaxWidth()
          .widthIn(max = 620.dp)
          .themeTexture(themeStyle)
          // Manga sticker shadow: a red-tinted shadow under the bar.
          .then(
            if (themeStyle.navStyle == NavStyle.THICK) {
              Modifier.shadow(
                elevation = 8.dp,
                shape = navShape,
                spotColor = Color(0xFFE62E2E),
                ambientColor = Color(0xFFE62E2E),
              )
            } else {
              Modifier
            }
          )
          .border(width = navBorderWidth, color = navBorderColor, shape = navShape)
          // 1.0.20 (Glass): real 14dp backdrop blur over the content
          // scrolling beneath the floating pill. No-op in other themes
          // (only Glass uses CAPSULE, and the helper checks the theme).
          .glassBackdropBlur(blurRadius = 14.dp, shape = navShape),
      shape = navShape,
      color = navColor,
      tonalElevation = 8.dp,
      shadowElevation = 12.dp,
    ) {
      Column(modifier = Modifier.fillMaxWidth()) {
        if (themeStyle.goldLine) {
          Box(
            modifier =
              Modifier.fillMaxWidth()
                .height(2.dp)
                .background(
                  androidx.compose.ui.graphics.Brush.horizontalGradient(
                    colors =
                      listOf(
                        Color.Transparent,
                        mehrColors.goldAccent.copy(alpha = 0.9f),
                        Color.Transparent,
                      )
                  )
                )
          )
        }
        // 1.0.20 (Neon): the sample's navbar top border,
        // rgba(255,46,126,.5) — Neon only, never Crimson (it is not
        // a sample direction). Same slot as the gold line above.
        if (isNeonTheme()) {
          Box(
            modifier =
              Modifier.fillMaxWidth()
                .height(1.dp)
                .background(
                  androidx.compose.ui.graphics.Brush.horizontalGradient(
                    colors =
                      listOf(
                        Color.Transparent,
                        MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f),
                        Color.Transparent,
                      )
                  )
                )
          )
        }
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
          horizontalArrangement = Arrangement.spacedBy(4.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
        MehrTopLevelDestination.rtlOrderedTabs.forEach { destination ->
          val baseRoute = destination.route.substringBefore("?")
          val selected =
            currentRoute == destination.route ||
              (currentRoute?.substringBefore("?") == baseRoute)
          MehrBottomNavItem(
            destination = destination,
            selected = selected,
            onClick = { onNavigate(destination) },
            modifier = Modifier.weight(1f),
          )
        }
        }
      }
    }
  }
}

@Composable
private fun MehrBottomNavItem(
  destination: MehrTopLevelDestination,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val accentColor = MaterialTheme.colorScheme.primary
  val inactiveColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.68f)

  val pillBackground by
    animateColorAsState(
      targetValue = if (selected) accentColor.copy(alpha = 0.20f) else Color.Transparent,
      animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
      label = "nav_pill_bg",
    )

  val contentColor by
    animateColorAsState(
      targetValue = if (selected) accentColor else inactiveColor,
      animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
      label = "nav_content_color",
    )

  val label = stringResource(destination.labelRes)
  val interactionSource = remember { MutableInteractionSource() }

  Column(
    modifier =
      modifier
        .minimumInteractiveComponentSize()
        .height(58.dp)
        .clip(PillShape)
        .background(color = pillBackground, shape = PillShape)
        .clickable(
          interactionSource = interactionSource,
          indication = ripple(bounded = true, color = accentColor),
          onClick = onClick,
        )
        .padding(horizontal = 4.dp, vertical = 6.dp)
        .testTag("nav_tab_${destination.route}"),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
  ) {
    Icon(
      imageVector = if (selected) destination.selectedIcon else destination.unselectedIcon,
      contentDescription = label,
      tint = contentColor,
      modifier = Modifier.size(22.dp),
    )
    Text(
      text = label,
      style =
        MaterialTheme.typography.labelSmall.copy(
          fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
        ),
      color = contentColor,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}
