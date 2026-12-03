package com.example.ui.home.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.HeroFrame
import com.example.ui.theme.LocalMehrColors
import com.example.ui.theme.LocalMehrThemeStyle
import com.example.ui.theme.withNeonSectionGlow

@Composable
fun HomeSectionHeader(
  title: String,
  modifier: Modifier = Modifier,
  showSeeAll: Boolean = true,
  seeAllTestTag: String? = null,
  onSeeAllClick: (() -> Unit)? = null,
) {
  // 1.0.13 (Phase 3): the header is per-theme now — a gold accent
  // bar + gold double rule under the header (Royal / Emerald
  // Cinema / Blend / Gold), a glow bar (Neon / Crimson), a red bar
  // (Manga). The title itself already uses the theme's display
  // face (Lalezar for Royal / Manga) via the typography.
  val themeStyle = LocalMehrThemeStyle.current
  val mehrColors = LocalMehrColors.current
  val accentBarColor =
    when {
      themeStyle.goldLine -> mehrColors.goldAccent
      themeStyle.glowColor != null -> themeStyle.glowColor
      themeStyle.heroFrame == HeroFrame.THICK_WHITE -> Color(0xFFE62E2E)
      else -> MaterialTheme.colorScheme.primary
    }
  val accentBarWidth = if (themeStyle.goldLine) 4.dp else 3.dp

  Column(modifier = modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
    // Right side in RTL: 4.dp vertical accent bar + section title
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Box(
        modifier =
          Modifier.width(accentBarWidth)
            .height(20.dp)
            .clip(RoundedCornerShape(100.dp))
            .background(accentBarColor)
      )
      Text(
        text = title,
        // 1.0.20 (Neon): section titles glow 0 0 8px rgba(255,46,126,.5).
        // The Lalezar face for Manga/Royal already comes from the
        // typography (titleLarge uses the display family) — verified,
        // not changed. No-op outside Neon.
        style =
          MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            .withNeonSectionGlow(),
        color = MaterialTheme.colorScheme.onBackground,
      )
    }

    // Left side in RTL: "مشاهده همه <" (muted 14sp)
    if (showSeeAll && onSeeAllClick != null) {
      Row(
        modifier =
          Modifier.minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(100.dp))
            .clickable(onClick = onSeeAllClick)
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .then(if (seeAllTestTag != null) Modifier.testTag(seeAllTestTag) else Modifier),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        Text(
          text = stringResource(R.string.action_see_all),
          style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        // AutoMirrored KeyboardArrowRight automatically points left (<) in RTL
        Icon(
          imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(18.dp),
        )
      }
    }
    // Gold double rule under the header (gold-line themes).
    if (themeStyle.goldLine) {
      Box(
        modifier =
          Modifier.fillMaxWidth()
            .padding(top = 8.dp, start = 16.dp, end = 16.dp)
            .height(1.dp)
            .background(mehrColors.goldAccent.copy(alpha = 0.5f))
      )
      Box(
        modifier =
          Modifier.fillMaxWidth()
            .padding(top = 2.dp, start = 16.dp, end = 16.dp)
            .height(1.dp)
            .background(mehrColors.goldAccent.copy(alpha = 0.25f))
      )
    }
  }
  }
}
