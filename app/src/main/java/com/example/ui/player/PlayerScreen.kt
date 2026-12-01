package com.example.ui.player

import android.util.TypedValue
import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.example.R
import com.example.data.remote.streaming.StreamAudioType
import com.example.ui.components.localizeQualityLabel
import com.example.ui.home.components.toPersianDigitsString
import com.example.ui.home.components.toPersianNumber
import com.example.ui.theme.CrimsonRed
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.LocalMehrColors
import kotlinx.coroutines.delay

private enum class PlayerSheetType {
  SPEED,
  SUBTITLE,
  QUALITY,
  AUDIO,
}

@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PlayerScreen(
  player: ExoPlayer,
  animeTitle: String,
  episodeTitle: String,
  sourceName: String,
  audioLabel: String,
  isPlaying: Boolean,
  isBuffering: Boolean,
  errorMessage: String?,
  currentPositionMs: Long,
  durationMs: Long,
  playbackSpeed: Float,
  isFullscreen: Boolean,
  subtitlesEnabled: Boolean = true,
  subtitleStyle: PlayerSubtitleStyle,
  qualityOptions: List<PlayerQualityOption>,
  selectedQualityIndex: Int,
  audioType: StreamAudioType,
  isSwitchingAudio: Boolean = false,
  upNextState: PlayerUpNextState? = null,
  onPlayNextNow: () -> Unit = {},
  onCancelUpNext: () -> Unit = {},
  onBackClick: () -> Unit,
  onPlayPauseToggle: () -> Unit,
  onSeekTo: (Long) -> Unit,
  onSeekBy: (Long) -> Unit,
  onSpeedSelected: (Float) -> Unit,
  onSubtitlesEnabledChanged: (Boolean) -> Unit = {},
  onSubtitleStyleChanged: (PlayerSubtitleStyle) -> Unit,
  onQualitySelected: (Int) -> Unit,
  onAudioSelected: (StreamAudioType) -> Unit = {},
  onToggleFullscreen: () -> Unit,
  onRetry: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val mehrColors = LocalMehrColors.current
  val neonGlassBorderBrush =
    remember(mehrColors) {
      Brush.linearGradient(
        colors =
          listOf(
            EmeraldGreen.copy(alpha = 0.78f),
            mehrColors.glassBorder.copy(alpha = 0.65f),
            CrimsonRed.copy(alpha = 0.72f),
          )
      )
    }
  val seekGradientBrush =
    remember { Brush.horizontalGradient(colors = listOf(EmeraldGreen, CrimsonRed)) }
  var controlsVisible by remember { mutableStateOf(true) }
  var activeSheet by remember { mutableStateOf<PlayerSheetType?>(null) }
  var isScrubbing by remember { mutableStateOf(false) }
  var scrubPositionMs by remember { mutableFloatStateOf(0f) }
  // The audio sheet stays open with a spinner while the switch resolves, and
  // closes itself when the switch finishes (success or failure toast).
  var audioSwitchInFlight by remember { mutableStateOf(false) }
  LaunchedEffect(isSwitchingAudio) {
    if (isSwitchingAudio) {
      audioSwitchInFlight = true
    } else if (audioSwitchInFlight) {
      audioSwitchInFlight = false
      if (activeSheet == PlayerSheetType.AUDIO) activeSheet = null
    }
  }

  LaunchedEffect(controlsVisible, isPlaying, activeSheet, isScrubbing) {
    if (controlsVisible && isPlaying && activeSheet == null && !isScrubbing) {
      delay(3_500L)
      controlsVisible = false
    }
  }

  val edgeTintColor = MaterialTheme.colorScheme.scrim
  val subtitleEdgeColor = Color.Black.toArgb()

  Box(
    modifier =
      modifier
        .fillMaxSize()
        .background(Color.Black)
        .clickable(
          interactionSource = remember { MutableInteractionSource() },
          indication = null,
        ) {
          controlsVisible = !controlsVisible
        }
  ) {
    AndroidView(
      modifier = Modifier.fillMaxSize().testTag("player_video_surface"),
      factory = { ctx ->
        PlayerView(ctx).apply {
          layoutParams =
            ViewGroup.LayoutParams(
              ViewGroup.LayoutParams.MATCH_PARENT,
              ViewGroup.LayoutParams.MATCH_PARENT,
            )
          useController = false
          resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
          keepScreenOn = true
          this.player = player
        }
      },
      update = { playerView ->
        if (playerView.player !== player) {
          playerView.player = player
        }
        playerView.subtitleView?.visibility =
          if (subtitlesEnabled) android.view.View.VISIBLE else android.view.View.GONE
        playerView.subtitleView?.apply {
          setApplyEmbeddedStyles(false)
          setApplyEmbeddedFontSizes(false)
          setFixedTextSize(TypedValue.COMPLEX_UNIT_SP, subtitleStyle.fontSizeSp)
          setStyle(
            CaptionStyleCompat(
              subtitleStyle.textColor.androidColor,
              subtitleStyle.background.androidColor,
              CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW,
              subtitleEdgeColor,
              CaptionStyleCompat.EDGE_TYPE_OUTLINE,
              null,
            )
          )
        }
      },
    )

    // Buffering indicator
    if (isBuffering && errorMessage == null) {
      Surface(
        modifier = Modifier.align(Alignment.Center).testTag("player_buffering_indicator"),
        shape = RoundedCornerShape(20.dp),
        color = mehrColors.glassSurface.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, mehrColors.glassBorder.copy(alpha = 0.5f)),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          CircularProgressIndicator(
            modifier = Modifier.size(22.dp),
            strokeWidth = 2.5.dp,
            color = MaterialTheme.colorScheme.primary,
          )
          Text(
            text = stringResource(R.string.player_buffering),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
        }
      }
    }

    // Error state overlay
    if (errorMessage != null) {
      Surface(
        modifier =
          Modifier.align(Alignment.Center)
            .padding(24.dp)
            .widthIn(max = 420.dp)
            .testTag("player_error_card"),
        shape = RoundedCornerShape(24.dp),
        color = mehrColors.glassSurface.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
      ) {
        Column(
          modifier = Modifier.padding(22.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Text(
            text = stringResource(R.string.player_error_retry),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.error,
            textAlign = TextAlign.Center,
          )
          Text(
            text = errorMessage,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
          )
          Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
              onClick = onRetry,
              shape = RoundedCornerShape(100.dp),
              modifier = Modifier.minimumInteractiveComponentSize().testTag("player_retry_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(text = stringResource(R.string.action_retry))
            }
            Button(
              onClick = onBackClick,
              shape = RoundedCornerShape(100.dp),
              colors =
                ButtonDefaults.buttonColors(
                  containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                  contentColor = MaterialTheme.colorScheme.onSurface,
                ),
              modifier = Modifier.minimumInteractiveComponentSize().testTag("player_error_back"),
            ) {
              Text(text = stringResource(R.string.cd_back))
            }
          }
        }
      }
    }

    // Up Next Episode Overlay Card
    AnimatedVisibility(
      visible = upNextState != null && errorMessage == null,
      enter = fadeIn(),
      exit = fadeOut(),
      modifier =
        Modifier.align(Alignment.BottomEnd)
          .navigationBarsPadding()
          .padding(horizontal = 20.dp, vertical = 88.dp),
    ) {
      upNextState?.let { nextState ->
        Surface(
          modifier = Modifier.widthIn(max = 360.dp).testTag("player_up_next_card"),
          shape = RoundedCornerShape(22.dp),
          color = mehrColors.glassSurface.copy(alpha = 0.94f),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)),
          shadowElevation = 10.dp,
        ) {
          Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Row(
              horizontalArrangement = Arrangement.spacedBy(12.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Surface(
                modifier = Modifier.width(56.dp).aspectRatio(2f / 3f),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
              ) {
                AsyncImage(
                  model = nextState.coverImageUrl,
                  contentDescription = nextState.nextEpisodeTitle,
                  contentScale = ContentScale.Crop,
                  modifier = Modifier.fillMaxSize(),
                )
              }

              Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Surface(
                  shape = RoundedCornerShape(100.dp),
                  color = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
                ) {
                  Text(
                    text = stringResource(R.string.player_up_next_badge),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                  )
                }

                Text(
                  text = nextState.nextEpisodeTitle,
                  style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                  color = Color.White,
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis,
                )

                val statusText =
                  when {
                    nextState.errorMessage != null -> nextState.errorMessage
                    nextState.isLoading -> stringResource(R.string.player_up_next_loading)
                    nextState.autoPlayEnabled ->
                      stringResource(
                        R.string.player_up_next_countdown,
                        toPersianNumber(nextState.countdownSeconds.coerceAtLeast(0)),
                      )
                    else -> stringResource(R.string.player_up_next_ready)
                  }
                Text(
                  text = statusText,
                  style = MaterialTheme.typography.bodySmall,
                  color =
                    if (nextState.errorMessage != null) MaterialTheme.colorScheme.error
                    else Color.White.copy(alpha = 0.8f),
                )
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Button(
                onClick = onPlayNextNow,
                enabled = !nextState.isLoading,
                shape = RoundedCornerShape(100.dp),
                modifier =
                  Modifier.weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("player_up_next_play_button"),
              ) {
                if (nextState.isLoading) {
                  CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary,
                  )
                } else {
                  Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                  )
                  Spacer(modifier = Modifier.width(4.dp))
                  Text(
                    text = stringResource(R.string.player_up_next_play_now),
                    maxLines = 1,
                  )
                }
              }

              Button(
                onClick = onCancelUpNext,
                shape = RoundedCornerShape(100.dp),
                colors =
                  ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                  ),
                modifier =
                  Modifier.minimumInteractiveComponentSize()
                    .testTag("player_up_next_cancel_button"),
              ) {
                Text(text = stringResource(R.string.action_cancel), maxLines = 1)
              }
            }
          }
        }
      }
    }

    // Overlay Controls
    AnimatedVisibility(
      visible = controlsVisible && errorMessage == null,
      enter = fadeIn(),
      exit = fadeOut(),
      modifier = Modifier.fillMaxSize(),
    ) {
      Box(
        modifier =
          Modifier.fillMaxSize()
            .background(
              Brush.verticalGradient(
                colors =
                  listOf(
                    edgeTintColor.copy(alpha = 0.78f),
                    edgeTintColor.copy(alpha = 0.18f),
                    edgeTintColor.copy(alpha = 0.86f),
                  )
              )
            )
      ) {
        // Top Glassmorphic Control Bar (RTL)
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .align(Alignment.TopCenter)
              .statusBarsPadding()
              .padding(horizontal = 16.dp, vertical = 12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Surface(
            shape = CircleShape,
            color = mehrColors.glassSurface.copy(alpha = 0.76f),
            border = BorderStroke(1.dp, neonGlassBorderBrush),
          ) {
            IconButton(
              onClick = onBackClick,
              modifier = Modifier.minimumInteractiveComponentSize().testTag("player_back_button"),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = stringResource(R.string.cd_back),
                tint = Color.White,
              )
            }
          }

          Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              text = animeTitle,
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              color = Color.White,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Row(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = episodeTitle,
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.85f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Surface(
                shape = RoundedCornerShape(100.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.24f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)),
              ) {
                Text(
                  text = "$sourceName • $audioLabel",
                  style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                  color = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                  maxLines = 1,
                )
              }
            }
          }

          Surface(
            shape = CircleShape,
            color = mehrColors.glassSurface.copy(alpha = 0.76f),
            border = BorderStroke(1.dp, neonGlassBorderBrush),
          ) {
            IconButton(
              onClick = onToggleFullscreen,
              modifier =
                Modifier.minimumInteractiveComponentSize().testTag("player_fullscreen_button"),
            ) {
              Icon(
                imageVector =
                  if (isFullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                contentDescription = stringResource(R.string.cd_fullscreen),
                tint = Color.White,
              )
            }
          }
        }

        // Center Transport Controls (Rewind 10s, Play/Pause, Forward 10s in intuitive LTR order)
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
          Row(
            modifier = Modifier.align(Alignment.Center),
            horizontalArrangement = Arrangement.spacedBy(28.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Surface(
              shape = CircleShape,
              color = mehrColors.glassSurface.copy(alpha = 0.76f),
              border = BorderStroke(1.dp, neonGlassBorderBrush),
            ) {
              IconButton(
                onClick = { onSeekBy(-10_000L) },
                modifier =
                  Modifier.size(52.dp)
                    .minimumInteractiveComponentSize()
                    .testTag("player_rewind_button"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Replay10,
                  contentDescription = stringResource(R.string.cd_seek_backward),
                  tint = Color.White,
                  modifier = Modifier.size(28.dp),
                )
              }
            }

            Surface(
              shape = CircleShape,
              color = MaterialTheme.colorScheme.primary.copy(alpha = 0.92f),
              border = BorderStroke(1.5.dp, neonGlassBorderBrush),
              shadowElevation = 8.dp,
            ) {
              IconButton(
                onClick = onPlayPauseToggle,
                modifier =
                  Modifier.size(64.dp)
                    .minimumInteractiveComponentSize()
                    .testTag("player_play_pause_button"),
              ) {
                Icon(
                  imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                  contentDescription = stringResource(R.string.cd_play_pause),
                  tint = MaterialTheme.colorScheme.onPrimary,
                  modifier = Modifier.size(36.dp),
                )
              }
            }

            Surface(
              shape = CircleShape,
              color = mehrColors.glassSurface.copy(alpha = 0.76f),
              border = BorderStroke(1.dp, neonGlassBorderBrush),
            ) {
              IconButton(
                onClick = { onSeekBy(10_000L) },
                modifier =
                  Modifier.size(52.dp)
                    .minimumInteractiveComponentSize()
                    .testTag("player_forward_button"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Forward10,
                  contentDescription = stringResource(R.string.cd_seek_forward),
                  tint = Color.White,
                  modifier = Modifier.size(28.dp),
                )
              }
            }
          }
        }

        // Bottom Bar: Gradient Seek Slider + Glass Action Pills
        Surface(
          modifier =
            Modifier.fillMaxWidth()
              .align(Alignment.BottomCenter)
              .navigationBarsPadding()
              .padding(horizontal = 16.dp, vertical = 14.dp),
          shape = RoundedCornerShape(24.dp),
          color = mehrColors.glassSurface.copy(alpha = 0.80f),
          border = BorderStroke(1.2.dp, neonGlassBorderBrush),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            val safeDuration = durationMs.coerceAtLeast(1L)
            val displayedPosition =
              if (isScrubbing) scrubPositionMs.toLong() else currentPositionMs.coerceIn(0L, safeDuration)

            // Keep timeline LTR so scrubbing right advances forward
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Text(
                  text = formatPlaybackTime(displayedPosition),
                  style = MaterialTheme.typography.labelMedium,
                  color = Color.White,
                )

                Slider(
                  value = displayedPosition.toFloat(),
                  onValueChange = { newVal ->
                    isScrubbing = true
                    scrubPositionMs = newVal
                  },
                  onValueChangeFinished = {
                    isScrubbing = false
                    onSeekTo(scrubPositionMs.toLong())
                  },
                  valueRange = 0f..safeDuration.toFloat(),
                  modifier = Modifier.weight(1f).testTag("player_seek_slider"),
                  colors =
                    SliderDefaults.colors(
                      thumbColor = EmeraldGreen,
                      activeTrackColor = EmeraldGreen,
                      inactiveTrackColor = Color.White.copy(alpha = 0.25f),
                    ),
                  thumb = {
                    Box(
                      modifier =
                        Modifier.size(16.dp)
                          .clip(CircleShape)
                          .background(seekGradientBrush)
                          .border(2.dp, Color.White, CircleShape)
                    )
                  },
                  track = { sliderState ->
                    val range =
                      (sliderState.valueRange.endInclusive - sliderState.valueRange.start)
                        .coerceAtLeast(1f)
                    val fraction =
                      ((sliderState.value - sliderState.valueRange.start) / range).coerceIn(0f, 1f)
                    Box(
                      modifier =
                        Modifier.fillMaxWidth()
                          .height(6.dp)
                          .clip(CircleShape)
                          .background(Color.White.copy(alpha = 0.22f))
                    ) {
                      Box(
                        modifier =
                          Modifier.fillMaxWidth(fraction)
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(seekGradientBrush)
                      )
                    }
                  },
                )

                Text(
                  text = formatPlaybackTime(durationMs.coerceAtLeast(0L)),
                  style = MaterialTheme.typography.labelMedium,
                  color = Color.White.copy(alpha = 0.8f),
                )
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              val speedDigits = toPersianDigitsString(playbackSpeed.toString().replace('.', '٫'))
              PlayerControlPill(
                icon = Icons.Rounded.Speed,
                label = stringResource(R.string.player_speed_value, speedDigits),
                borderBrush = neonGlassBorderBrush,
                onClick = { activeSheet = PlayerSheetType.SPEED },
                testTag = "player_speed_chip",
              )

              PlayerControlPill(
                icon = Icons.Rounded.ClosedCaption,
                label = stringResource(R.string.player_subtitle_style),
                borderBrush = neonGlassBorderBrush,
                onClick = { activeSheet = PlayerSheetType.SUBTITLE },
                testTag = "player_subtitle_chip",
              )

              PlayerControlPill(
                icon = Icons.Rounded.RecordVoiceOver,
                label = audioLabel,
                borderBrush = neonGlassBorderBrush,
                onClick = { activeSheet = PlayerSheetType.AUDIO },
                testTag = "player_audio_chip",
              )

              if (qualityOptions.isNotEmpty()) {
                val activeQuality =
                  qualityOptions.getOrNull(selectedQualityIndex)?.qualityLabel?.let {
                    localizeQualityLabel(it)
                  } ?: stringResource(R.string.player_quality_label)
                PlayerControlPill(
                  icon = Icons.Rounded.HighQuality,
                  label = activeQuality,
                  borderBrush = neonGlassBorderBrush,
                  onClick = { activeSheet = PlayerSheetType.QUALITY },
                  testTag = "player_quality_chip",
                )
              }
            }
          }
        }
      }
    }

    // Bottom Sheets for Speed, Subtitle Styling & Quality
    when (activeSheet) {
      PlayerSheetType.SPEED -> {
        ModalBottomSheet(
          onDismissRequest = { activeSheet = null },
          containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ) {
          Column(
            modifier =
              Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            Text(
              text = stringResource(R.string.player_speed_label),
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onSurface,
            )
            val speeds = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              speeds.forEach { speed ->
                val selected = speed == playbackSpeed
                val speedDigits = toPersianDigitsString(speed.toString().replace('.', '٫'))
                SelectableSheetPill(
                  label = stringResource(R.string.player_speed_value, speedDigits),
                  selected = selected,
                  onClick = {
                    onSpeedSelected(speed)
                    activeSheet = null
                  },
                  testTag = "speed_option_$speed",
                )
              }
            }
            Spacer(modifier = Modifier.height(12.dp))
          }
        }
      }

      PlayerSheetType.SUBTITLE -> {
        ModalBottomSheet(
          onDismissRequest = { activeSheet = null },
          containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ) {
          Column(
            modifier =
              Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = stringResource(R.string.player_subtitles_enabled),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
              )
              Switch(
                checked = subtitlesEnabled,
                onCheckedChange = onSubtitlesEnabledChanged,
                colors =
                  SwitchDefaults.colors(
                    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                  ),
                modifier = Modifier.testTag("player_subtitles_toggle"),
              )
            }

            Text(
              text = stringResource(R.string.player_subtitle_style),
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onSurface,
            )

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
                color = Color(subtitleStyle.background.androidColor),
              ) {
                Text(
                  text = stringResource(R.string.badge_persian_sub),
                  fontSize = subtitleStyle.fontSizeSp.sp,
                  color = subtitleStyle.textColor.composeColor,
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
              }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Text(
                text =
                  "${stringResource(R.string.player_subtitle_size)}: ${toPersianDigitsString(subtitleStyle.fontSizeSp.toInt().toString())}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Slider(
                value = subtitleStyle.fontSizeSp,
                onValueChange = { newSize ->
                  onSubtitleStyleChanged(subtitleStyle.copy(fontSizeSp = newSize))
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
                    selected = subtitleStyle.textColor == option,
                    leadingDotColor = option.composeColor,
                    onClick = { onSubtitleStyleChanged(subtitleStyle.copy(textColor = option)) },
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
                    selected = subtitleStyle.background == option,
                    onClick = { onSubtitleStyleChanged(subtitleStyle.copy(background = option)) },
                    testTag = "subtitle_bg_${option.name}",
                  )
                }
              }
            }

            Spacer(modifier = Modifier.height(12.dp))
          }
        }
      }

      PlayerSheetType.QUALITY -> {
        ModalBottomSheet(
          onDismissRequest = { activeSheet = null },
          containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ) {
          Column(
            modifier =
              Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Text(
              text = stringResource(R.string.player_quality_label),
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onSurface,
            )
            qualityOptions.forEachIndexed { index, option ->
              val selected = index == selectedQualityIndex
              Surface(
                modifier =
                  Modifier.fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable {
                      onQualitySelected(index)
                      activeSheet = null
                    }
                    .testTag("quality_option_$index"),
                shape = RoundedCornerShape(16.dp),
                color =
                  if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                  else MaterialTheme.colorScheme.surfaceContainerHigh,
                border =
                  BorderStroke(
                    width = 1.dp,
                    color =
                      if (selected) MaterialTheme.colorScheme.primary
                      else MaterialTheme.colorScheme.outlineVariant,
                  ),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(
                    text = localizeQualityLabel(option.qualityLabel),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color =
                      if (selected) MaterialTheme.colorScheme.primary
                      else MaterialTheme.colorScheme.onSurface,
                  )
                  if (selected) {
                    Icon(
                      imageVector = Icons.Rounded.Check,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.primary,
                    )
                  }
                }
              }
            }
            Spacer(modifier = Modifier.height(12.dp))
          }
        }
      }

      PlayerSheetType.AUDIO -> {
        ModalBottomSheet(
          onDismissRequest = { activeSheet = null },
          containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ) {
          Column(
            modifier =
              Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            Text(
              text = stringResource(R.string.player_audio_label),
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onSurface,
            )
            // Mid-playback audio switch: re-resolves the same episode with the
            // other audio type and resumes from the current position. The
            // other option is always offered — if no link exists for it, the
            // activity keeps the current audio and toasts.
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              listOf(StreamAudioType.PERSIAN_SUB, StreamAudioType.PERSIAN_DUB).forEach { option ->
                SelectableSheetPill(
                  label = stringResource(option.labelRes),
                  selected = audioType == option,
                  onClick = {
                    if (option == audioType) {
                      activeSheet = null
                    } else if (!isSwitchingAudio) {
                      onAudioSelected(option)
                    }
                  },
                  testTag = "audio_option_${option.name}",
                )
              }
            }
            if (isSwitchingAudio) {
              Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                CircularProgressIndicator(
                  modifier = Modifier.size(20.dp),
                  strokeWidth = 2.dp,
                  color = MaterialTheme.colorScheme.primary,
                )
                Text(
                  text = stringResource(R.string.resolving_stream_title),
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
            Spacer(modifier = Modifier.height(12.dp))
          }
        }
      }

      null -> Unit
    }
  }
}

@Composable
private fun PlayerControlPill(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  label: String,
  borderBrush: Brush,
  onClick: () -> Unit,
  testTag: String,
) {
  val mehrColors = LocalMehrColors.current
  val shape = RoundedCornerShape(100.dp)
  Surface(
    modifier =
      Modifier.minimumInteractiveComponentSize()
        .clip(shape)
        .clickable(onClick = onClick)
        .testTag(testTag),
    shape = shape,
    color = mehrColors.glassSurface.copy(alpha = 0.82f),
    border = BorderStroke(1.dp, borderBrush),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(16.dp),
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
        color = Color.White,
        maxLines = 1,
      )
    }
  }
}

@Composable
private fun SelectableSheetPill(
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

private fun formatPlaybackTime(ms: Long): String {
  val totalSeconds = (ms / 1_000L).coerceAtLeast(0L)
  val hours = totalSeconds / 3600L
  val minutes = (totalSeconds % 3600L) / 60L
  val seconds = totalSeconds % 60L
  val formatted =
    if (hours > 0) {
      String.format(java.util.Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
      String.format(java.util.Locale.US, "%02d:%02d", minutes, seconds)
    }
  return toPersianDigitsString(formatted)
}
