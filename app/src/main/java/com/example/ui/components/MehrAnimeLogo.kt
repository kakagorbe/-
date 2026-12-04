package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalMehrColors
import com.example.ui.theme.LocalMehrThemeStyle

enum class MehrAnimeLogoSize(
  val wordmarkFontSize: TextUnit,
) {
  SMALL(22.sp),
  MEDIUM(28.sp),
  LARGE(40.sp),
}

@Composable
fun MehrAnimeLogo(
  size: MehrAnimeLogoSize = MehrAnimeLogoSize.MEDIUM,
  showWordmark: Boolean = true,
  modifier: Modifier = Modifier,
) {
  // 1.0.54: the logo is a TEXT wordmark now, not a baked image, so it
  // follows the active theme: the two words take the theme's primary
  // and secondary colours, and the theme's display face (Lalezar for
  // Royal / Emerald Cinema / Manga, ExtraBold for Crimson / Neon /
  // Glass, the user's picked font otherwise) — all read from the
  // MaterialTheme typography + colour scheme, so switching the theme
  // in Settings repaints the logo with no restart, like every other
  // themed component. In Blend (the user's favourite theme) the
  // colours are exactly the old ones — primary is EmeraldGreen and
  // secondary is CrimsonRed — so the Blend logo looks the same as
  // before. Gold-line themes (Blend / Gold / Emerald Cinema / Royal)
  // get the same gold rule the section headers use
  // (LocalMehrColors.goldAccent). The baked logo_header/logo_splash
  // images are no longer used; their base64 decode in
  // app/build.gradle.kts is left untouched.
  // showWordmark is kept for API compatibility: the wordmark IS the
  // logo now, so the flag no longer changes the output.
  val themeStyle = LocalMehrThemeStyle.current
  val mehrColors = LocalMehrColors.current
  val colorScheme = MaterialTheme.colorScheme
  val wordStyle =
    MaterialTheme.typography.displayMedium.copy(
      fontSize = size.wordmarkFontSize,
      lineHeight = (size.wordmarkFontSize.value * 1.15f).sp,
    )

  Column(
    modifier = modifier.testTag("mehr_anime_logo_${size.name.lowercase()}"),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      // RTL: the first child sits on the right — green "Mehr" on the
      // right, red "Anime" on the left, exactly like the old image.
      Text(
        text = "مهر",
        style = wordStyle,
        color = colorScheme.primary,
      )
      Text(
        text = "انیمه",
        style = wordStyle,
        color = colorScheme.secondary,
      )
    }
    if (themeStyle.goldLine) {
      Box(
        modifier =
          Modifier
            .fillMaxWidth()
            .padding(top = 3.dp)
            .height(2.dp)
            .clip(RoundedCornerShape(100.dp))
            .background(mehrColors.goldAccent),
      )
    }
  }
}
