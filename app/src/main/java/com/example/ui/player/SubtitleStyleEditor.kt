package com.example.ui.player

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.home.components.toPersianDigitsString
import kotlin.math.roundToInt

/**
 * 1.0.60: the ONE subtitle style editor, shared by the player sheet
 * (live-apply: every change calls [onStyleChanged] immediately) and the
 * Settings popup (draft: the caller holds the draft and saves on
 * confirm). Both read/write the same shared settings store, so the two
 * UIs can never drift apart. Moved here from PlayerScreen, plus the
 * max-line-duration control (overlap fix).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SubtitleStyleEditor(
  style: PlayerSubtitleStyle,
  onStyleChanged: (PlayerSubtitleStyle) -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier,
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    // Live Subtitle Preview Box
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .clip(RoundedCornerShape(16.dp))
          .background(Color.Black.copy(alpha = 0.8f))
          .padding(vertical = 16.dp, horizontal = 12.dp),
      contentAlignment = Alignment.Center,
    ) {
      Surface(
        shape = RoundedCornerShape(8.dp),
        color = Color(style.background.androidColor),
      ) {
        Text(
          text = stringResource(R.string.badge_persian_sub),
          fontSize = style.fontSizeSp.sp,
          fontFamily = style.fontFamily.composeFontFamily,
          fontWeight =
            if (style.bold) FontWeight.Bold else FontWeight.Normal,
          color = style.textColor.composeColor,
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
      }
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
      Text(
        text =
          "${stringResource(R.string.player_subtitle_size)}: ${toPersianDigitsString(style.fontSizeSp.toInt().toString())}",
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Slider(
        value = style.fontSizeSp,
        onValueChange = { newSize ->
          onStyleChanged(style.copy(fontSizeSp = newSize))
        },
        valueRange = 14f..28f,
        modifier = Modifier.fillMaxWidth().testTag("subtitle_size_slider"),
      )
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Text(
        text = stringResource(R.string.player_subtitle_color),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        SubtitleTextColorOption.entries.forEach { option ->
          SelectableSheetPill(
            label = stringResource(option.labelRes),
            selected = style.textColor == option,
            leadingDotColor = option.composeColor,
            onClick = { onStyleChanged(style.copy(textColor = option)) },
            testTag = "subtitle_color_${option.name}",
          )
        }
      }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Text(
        text = stringResource(R.string.player_subtitle_bg),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        SubtitleBackgroundOption.entries.forEach { option ->
          SelectableSheetPill(
            label = stringResource(option.labelRes),
            selected = style.background == option,
            onClick = { onStyleChanged(style.copy(background = option)) },
            testTag = "subtitle_bg_${option.name}",
          )
        }
      }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Text(
        text = stringResource(R.string.player_subtitle_font_family),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        val fontLabels =
          listOf(
            SubtitleFontFamilyOption.DEFAULT to
              stringResource(R.string.player_subtitle_font_default),
            SubtitleFontFamilyOption.SANS_SERIF to
              stringResource(R.string.player_subtitle_font_sans),
            SubtitleFontFamilyOption.SERIF to
              stringResource(R.string.player_subtitle_font_serif),
            SubtitleFontFamilyOption.MONOSPACE to
              stringResource(R.string.player_subtitle_font_mono),
          )
        fontLabels.forEach { (option, label) ->
          SelectableSheetPill(
            label = label,
            selected = style.fontFamily == option,
            onClick = {
              onStyleChanged(style.copy(fontFamily = option))
            },
            testTag = "subtitle_font_${option.name}",
          )
        }
      }
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = stringResource(R.string.player_subtitle_bold),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Switch(
        checked = style.bold,
        onCheckedChange = { bold ->
          onStyleChanged(style.copy(bold = bold))
        },
        colors =
          SwitchDefaults.colors(
            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
            checkedTrackColor = MaterialTheme.colorScheme.primary,
          ),
        modifier = Modifier.testTag("subtitle_bold_toggle"),
      )
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Text(
        text = stringResource(R.string.player_subtitle_position),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        val positionLabels =
          listOf(
            SubtitleVerticalPositionOption.LOW to
              stringResource(R.string.player_subtitle_position_bottom),
            SubtitleVerticalPositionOption.DEFAULT to
              stringResource(R.string.player_subtitle_position_normal),
            SubtitleVerticalPositionOption.RAISED to
              stringResource(R.string.player_subtitle_position_top),
          )
        positionLabels.forEach { (option, label) ->
          SelectableSheetPill(
            label = label,
            selected = style.verticalPosition == option,
            onClick = {
              onStyleChanged(
                style.copy(verticalPosition = option)
              )
            },
            testTag = "subtitle_position_${option.name}",
          )
        }
      }
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
      Text(
        text = stringResource(R.string.player_subtitle_sync),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        text =
          stringResource(
            R.string.player_subtitle_sync_offset_seconds,
            formatSubtitleOffsetText(style.subtitleOffsetMs),
          ),
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onSurface,
      )
      // -10..+10 s in 0.5 s steps (40 intervals).
      Slider(
        value = style.subtitleOffsetMs / 1000f,
        onValueChange = { newSeconds ->
          val steppedMs =
            ((newSeconds * 2f).roundToInt() * 500L).coerceIn(-10_000L, 10_000L)
          if (steppedMs != style.subtitleOffsetMs) {
            onStyleChanged(
              style.copy(subtitleOffsetMs = steppedMs)
            )
          }
        },
        valueRange = -10f..10f,
        steps = 39,
        modifier = Modifier.fillMaxWidth().testTag("subtitle_sync_slider"),
      )
      Text(
        text = stringResource(R.string.player_subtitle_sync_hint),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }

    // 1.0.60: longest one cue stays on screen (overlap fix).
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
      Text(
        text = stringResource(R.string.player_subtitle_max_line),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        text =
          stringResource(
            R.string.player_subtitle_sync_offset_seconds,
            toPersianDigitsString((style.maxLineDurationMs / 1000L).toString()),
          ),
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onSurface,
      )
      // 2..8 s in 1 s steps (6 intervals).
      Slider(
        value = style.maxLineDurationMs / 1000f,
        onValueChange = { newSeconds ->
          val steppedMs = (newSeconds.roundToInt() * 1000L).coerceIn(2_000L, 8_000L)
          if (steppedMs != style.maxLineDurationMs) {
            onStyleChanged(style.copy(maxLineDurationMs = steppedMs))
          }
        },
        valueRange = 2f..8f,
        steps = 5,
        modifier = Modifier.fillMaxWidth().testTag("subtitle_max_line_slider"),
      )
      Text(
        text = stringResource(R.string.player_subtitle_max_line_hint),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
internal fun SelectableSheetPill(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  testTag: String,
  leadingDotColor: Color? = null,
) {
  val shape = RoundedCornerShape(100.dp)
  Surface(
    modifier =
      Modifier.minimumInteractiveComponentSize()
        .clip(shape)
        .clickable(onClick = onClick)
        .testTag(testTag),
    shape = shape,
    color =
      if (selected) MaterialTheme.colorScheme.primary
      else MaterialTheme.colorScheme.surfaceContainerHigh,
    border =
      if (selected) null
      else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      if (leadingDotColor != null) {
        Box(
          modifier =
            Modifier.size(10.dp)
              .clip(CircleShape)
              .background(leadingDotColor)
        )
      }
      Text(
        text = label,
        style =
          MaterialTheme.typography.labelLarge.copy(
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
          ),
        color =
          if (selected) MaterialTheme.colorScheme.onPrimary
          else MaterialTheme.colorScheme.onSurface,
      )
    }
  }
}


/** Signed offset amount ("+۲٫۵" / "−۳" / "۰") for the sync offset slider;
 * the "seconds" unit comes from R.string.player_subtitle_sync_offset_seconds
 * at the call site, so no user-visible Persian stays in code. */
internal fun formatSubtitleOffsetText(offsetMs: Long): String {
  if (offsetMs == 0L) return toPersianDigitsString("0")
  val sign = if (offsetMs > 0) "+" else "−"
  val absMs = kotlin.math.abs(offsetMs)
  val wholeSeconds = absMs / 1000L
  val half = if (absMs % 1000L == 500L) "٫۵" else ""
  return toPersianDigitsString("$sign$wholeSeconds$half")
}
