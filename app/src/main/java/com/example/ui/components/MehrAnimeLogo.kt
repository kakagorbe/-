package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R

enum class MehrAnimeLogoSize(
  val iconContainerSize: Dp,
  val cornerRadius: Dp,
) {
  SMALL(34.dp, 10.dp),
  MEDIUM(60.dp, 18.dp),
  LARGE(86.dp, 24.dp),
}

@Composable
fun MehrAnimeLogo(
  size: MehrAnimeLogoSize = MehrAnimeLogoSize.MEDIUM,
  showWordmark: Boolean = true,
  modifier: Modifier = Modifier,
) {
  // The chosen "glass 3D" logo is a single baked image (the wordmark is part
  // of the image, with the correct right-to-left order: green "Mehr" on the
  // right, red "Anime" on the left). The image files are stored as base64
  // text (logo_header.webp.b64 / logo_splash.webp.b64) and decoded into
  // res/drawable by app/build.gradle.kts at configuration time.
  // showWordmark is kept for API compatibility: the image always contains
  // the wordmark, so the flag no longer changes the output.
  val headerPainter = painterResource(R.drawable.logo_header)
  val headerAspect =
    headerPainter.intrinsicSize.width / headerPainter.intrinsicSize.height
  val splashPainter = painterResource(R.drawable.logo_splash)
  val splashAspect =
    splashPainter.intrinsicSize.width / splashPainter.intrinsicSize.height
  val description = stringResource(R.string.app_name)

  when (size) {
    MehrAnimeLogoSize.SMALL -> {
      Image(
        painter = headerPainter,
        contentDescription = description,
        contentScale = ContentScale.Fit,
        modifier =
          modifier
            .height(40.dp)
            .aspectRatio(headerAspect)
            .clip(RoundedCornerShape(size.cornerRadius))
            .testTag("mehr_anime_logo_small"),
      )
    }
    MehrAnimeLogoSize.MEDIUM -> {
      Image(
        painter = headerPainter,
        contentDescription = description,
        contentScale = ContentScale.Fit,
        modifier =
          modifier
            .height(56.dp)
            .aspectRatio(headerAspect)
            .clip(RoundedCornerShape(size.cornerRadius))
            .testTag("mehr_anime_logo_medium"),
      )
    }
    MehrAnimeLogoSize.LARGE -> {
      Image(
        painter = splashPainter,
        contentDescription = description,
        contentScale = ContentScale.Fit,
        modifier =
          modifier
            .width(280.dp)
            .aspectRatio(splashAspect)
            .clip(RoundedCornerShape(size.cornerRadius))
            .testTag("mehr_anime_logo_large"),
      )
    }
  }
}
