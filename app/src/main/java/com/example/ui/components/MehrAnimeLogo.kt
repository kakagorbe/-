package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.LocalMehrColors
import com.example.ui.theme.VazirmatnFontFamily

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
  val mehrColors = LocalMehrColors.current
  val primaryColor = MaterialTheme.colorScheme.primary
  val secondaryColor = MaterialTheme.colorScheme.secondary

  Row(
    modifier = modifier.testTag("mehr_anime_logo_${size.name.lowercase()}"),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(if (size == MehrAnimeLogoSize.SMALL) 8.dp else 14.dp),
  ) {
    Box(
      modifier =
        Modifier.drawBehind {
          drawCircle(
            brush =
              Brush.radialGradient(
                colors =
                  listOf(
                    primaryColor.copy(alpha = if (size == MehrAnimeLogoSize.LARGE) 0.42f else 0.28f),
                    secondaryColor.copy(alpha = 0.12f),
                    Color.Transparent,
                  )
              ),
            radius = this.size.maxDimension * if (size == MehrAnimeLogoSize.LARGE) 0.95f else 0.78f,
          )
        },
      contentAlignment = Alignment.Center,
    ) {
      Surface(
        modifier = Modifier.size(size.iconContainerSize),
        shape = RoundedCornerShape(size.cornerRadius),
        color = mehrColors.glassSurface,
        border = BorderStroke(1.2.dp, primaryColor.copy(alpha = 0.78f)),
        shadowElevation = if (size == MehrAnimeLogoSize.SMALL) 4.dp else 10.dp,
      ) {
        Box(
          modifier =
            Modifier.clip(RoundedCornerShape(size.cornerRadius))
              .background(
                Brush.linearGradient(
                  colors =
                    listOf(
                      primaryColor.copy(alpha = 0.30f),
                      secondaryColor.copy(alpha = 0.16f),
                      Color.Transparent,
                    )
                )
              ),
          contentAlignment = Alignment.Center,
        ) {
          Canvas(modifier = Modifier.size(size.iconContainerSize * 0.62f)) {
            val w = this.size.width
            val h = this.size.height

            // Outer cinema frame
            drawRoundRect(
              brush = Brush.linearGradient(listOf(primaryColor, secondaryColor)),
              topLeft = Offset(w * 0.08f, h * 0.14f),
              size = androidx.compose.ui.geometry.Size(w * 0.84f, h * 0.72f),
              cornerRadius = CornerRadius(w * 0.18f, w * 0.18f),
              style = Stroke(width = w * 0.085f, cap = StrokeCap.Round),
            )

            // Central Play Crest
            val playPath =
              Path().apply {
                moveTo(w * 0.40f, h * 0.34f)
                lineTo(w * 0.68f, h * 0.50f)
                lineTo(w * 0.40f, h * 0.66f)
                close()
              }
            drawPath(
              path = playPath,
              brush = Brush.linearGradient(listOf(primaryColor, Color.White)),
            )
          }
        }
      }
    }

    if (showWordmark) {
      val wordmarkFontSize =
        when (size) {
          MehrAnimeLogoSize.SMALL -> 16.sp
          MehrAnimeLogoSize.MEDIUM -> 20.sp
          MehrAnimeLogoSize.LARGE -> 26.sp
        }
      val wordmarkLineHeight =
        when (size) {
          MehrAnimeLogoSize.SMALL -> 24.sp
          MehrAnimeLogoSize.MEDIUM -> 30.sp
          MehrAnimeLogoSize.LARGE -> 38.sp
        }

      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = stringResource(R.string.app_name),
          style =
            TextStyle(
              fontFamily = VazirmatnFontFamily,
              fontWeight = FontWeight.ExtraBold,
              fontSize = wordmarkFontSize,
              lineHeight = wordmarkLineHeight,
              shadow =
                Shadow(
                  color = primaryColor.copy(alpha = 0.65f),
                  offset = Offset.Zero,
                  blurRadius = if (size == MehrAnimeLogoSize.LARGE) 20f else 12f,
                ),
            ),
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          softWrap = false,
          overflow = TextOverflow.Visible,
          modifier = Modifier.padding(vertical = 1.dp),
        )
        if (size != MehrAnimeLogoSize.SMALL) {
          Text(
            text = stringResource(R.string.app_tagline),
            style =
              TextStyle(
                fontFamily = VazirmatnFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 12.sp,
                lineHeight = 19.sp,
              ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
  }
}
