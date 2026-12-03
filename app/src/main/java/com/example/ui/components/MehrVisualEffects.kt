package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.animateLottieCompositionAsState
import com.airbnb.lottie.compose.rememberLottieComposition
import com.example.R
import com.example.ui.home.components.toPersianDigitsString
import com.example.ui.theme.LocalMehrColors
import com.example.ui.theme.glassBackdropBlur

@Composable
fun MehrLottieEmptyState(
  title: String,
  subtitle: String = stringResource(R.string.empty_state_discover_message),
  ctaLabel: String? = stringResource(R.string.empty_state_discover_cta),
  onCtaClick: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  val mehrColors = LocalMehrColors.current
  val composition by rememberLottieComposition(LottieCompositionSpec.RawRes(R.raw.lottie_empty_anime))
  val progress by
    animateLottieCompositionAsState(
      composition = composition,
      iterations = LottieConstants.IterateForever,
    )

  Surface(
    modifier =
      modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp)
        // 1.0.20 (Glass): real 10dp backdrop blur. No-op in other themes.
        .glassBackdropBlur(shape = RoundedCornerShape(24.dp)),
    shape = RoundedCornerShape(24.dp),
    color = mehrColors.glassSurface,
    border = BorderStroke(1.dp, mehrColors.glassBorder.copy(alpha = 0.45f)),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 26.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      LottieAnimation(
        composition = composition,
        progress = { progress },
        modifier = Modifier.size(124.dp).testTag("lottie_empty_animation"),
      )

      Text(
        text = title,
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center,
      )

      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )

      if (ctaLabel != null && onCtaClick != null) {
        Button(
          onClick = onCtaClick,
          shape = RoundedCornerShape(100.dp),
          contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
          colors =
            ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.primary,
              contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
          modifier =
            Modifier.padding(top = 4.dp)
              .minimumInteractiveComponentSize()
              .testTag("empty_state_discover_cta"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Explore,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = ctaLabel,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
          )
        }
      }
    }
  }
}

@Composable
fun MehrLottieLoadingBadge(
  label: String = stringResource(R.string.loading_lottie_label),
  modifier: Modifier = Modifier,
) {
  val mehrColors = LocalMehrColors.current
  val composition by rememberLottieComposition(LottieCompositionSpec.RawRes(R.raw.lottie_loading_pulse))
  val progress by
    animateLottieCompositionAsState(
      composition = composition,
      iterations = LottieConstants.IterateForever,
    )

  Surface(
    modifier =
      modifier
        .padding(horizontal = 16.dp)
        .testTag("lottie_loading_badge")
        // 1.0.20 (Glass): real 10dp backdrop blur. No-op in other themes.
        .glassBackdropBlur(shape = RoundedCornerShape(100.dp)),
    shape = RoundedCornerShape(100.dp),
    color = mehrColors.glassSurface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.42f)),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      LottieAnimation(
        composition = composition,
        progress = { progress },
        modifier = Modifier.size(28.dp),
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.primary,
      )
    }
  }
}

@Composable
fun localizeQualityLabel(raw: String): String {
  val trimmed = raw.trim()
  return when {
    trimmed.equals("4K", ignoreCase = true) || trimmed.contains("2160") ->
      stringResource(R.string.quality_4k_uhd)
    trimmed.equals("auto", ignoreCase = true) || trimmed.contains("HLS", ignoreCase = true) ->
      stringResource(R.string.quality_auto_hls)
    trimmed.equals("standard", ignoreCase = true) || trimmed.isBlank() ->
      stringResource(R.string.player_quality_standard)
    else -> {
      val numMatch = Regex("""^(\d{3,4})p?$""", RegexOption.IGNORE_CASE).find(trimmed)
      if (numMatch != null) {
        stringResource(R.string.quality_unit_p, toPersianDigitsString(numMatch.groupValues[1]))
      } else {
        toPersianDigitsString(trimmed).ifBlank { stringResource(R.string.player_quality_standard) }
      }
    }
  }
}
