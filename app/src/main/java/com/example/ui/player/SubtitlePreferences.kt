package com.example.ui.player

import android.graphics.Color as AndroidColor
import androidx.annotation.StringRes
import androidx.compose.ui.graphics.Color
import com.example.R

enum class SubtitleTextColorOption(
  @StringRes val labelRes: Int,
  val androidColor: Int,
  val composeColor: Color,
) {
  WHITE(R.string.player_color_white, AndroidColor.WHITE, Color.White),
  YELLOW(R.string.player_color_yellow, AndroidColor.YELLOW, Color(0xFFFFEB3B)),
  EMERALD(R.string.player_color_emerald, AndroidColor.parseColor("#50C878"), Color(0xFF50C878)),
  CRIMSON(R.string.player_color_crimson, AndroidColor.parseColor("#FF4D6D"), Color(0xFFFF4D6D)),
}

enum class SubtitleBackgroundOption(
  @StringRes val labelRes: Int,
  val androidColor: Int,
) {
  TRANSPARENT(R.string.player_bg_transparent, AndroidColor.TRANSPARENT),
  TRANSLUCENT(R.string.player_bg_translucent, AndroidColor.argb(150, 0, 0, 0)),
  SOLID(R.string.player_bg_solid, AndroidColor.BLACK),
}

data class PlayerSubtitleStyle(
  val fontSizeSp: Float = 18f,
  val textColor: SubtitleTextColorOption = SubtitleTextColorOption.WHITE,
  val background: SubtitleBackgroundOption = SubtitleBackgroundOption.TRANSLUCENT,
)

data class PlayerQualityOption(
  val url: String,
  val qualityLabel: String,
  val referer: String,
  val userAgent: String,
)

data class PlayerUpNextState(
  val nextEpisodeNumber: Int,
  val nextEpisodeTitle: String,
  val coverImageUrl: String?,
  val countdownSeconds: Int,
  val autoPlayEnabled: Boolean,
  val isLoading: Boolean = false,
  val errorMessage: String? = null,
)
