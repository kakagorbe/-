package com.example.ui.details.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.rounded.BookmarkRemove
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.domain.model.AnimeCharacter
import com.example.domain.model.AnimeTrailer
import com.example.domain.model.ContinueWatchingProgress
import com.example.domain.model.DownloadItem
import com.example.domain.model.DownloadStatus
import com.example.domain.model.Episode
import com.example.domain.model.NextAiringInfo
import com.example.domain.model.RelatedAnime
import com.example.domain.model.WatchlistStatus
import com.example.domain.repository.EpisodeProgress
import com.example.ui.components.MehrLottieLoadingBadge
import com.example.ui.details.SeasonTabOption
import com.example.ui.home.components.HomeSectionHeader
import com.example.ui.home.components.diagonalGlassShimmer
import com.example.ui.home.components.neonEdgeGlow
import com.example.ui.home.components.rememberPosterPlaceholderPainter
import com.example.ui.home.components.rememberNeonPulseAlpha
import com.example.ui.home.components.tilt3DCard
import com.example.ui.home.components.toPersianNumber
import com.example.ui.theme.LocalMehrColors
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@Composable
fun DetailsActionSection(
  isInWatchlist: Boolean,
  continueProgress: ContinueWatchingProgress?,
  onPlayClick: () -> Unit,
  onToggleWatchlist: () -> Unit,
  onShareClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val mehrColors = LocalMehrColors.current

  Column(
    modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Button(
        onClick = onPlayClick,
        shape = RoundedCornerShape(100.dp),
        modifier =
          Modifier.weight(1.25f)
            .minimumInteractiveComponentSize()
            .heightIn(min = 50.dp)
            .testTag("details_play_button"),
        colors =
          ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
          ),
      ) {
        Icon(
          imageVector = Icons.Rounded.PlayArrow,
          contentDescription = null,
          modifier = Modifier.size(22.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text =
            if (continueProgress != null) {
              stringResource(
                R.string.details_resume_episode,
                toPersianNumber(continueProgress.episodeNumber),
              )
            } else {
              stringResource(R.string.details_play)
            },
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
          maxLines = 1,
        )
      }

      OutlinedButton(
        onClick = onToggleWatchlist,
        shape = RoundedCornerShape(100.dp),
        border =
          BorderStroke(
            width = 1.dp,
            color =
              if (isInWatchlist) MaterialTheme.colorScheme.primary
              else MaterialTheme.colorScheme.outline,
          ),
        modifier =
          Modifier.weight(1f)
            .minimumInteractiveComponentSize()
            .heightIn(min = 50.dp)
            .testTag("details_watchlist_button"),
      ) {
        Icon(
          imageVector =
            if (isInWatchlist) Icons.Rounded.BookmarkRemove else Icons.Outlined.BookmarkAdd,
          contentDescription = null,
          tint =
            if (isInWatchlist) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text =
            if (isInWatchlist) stringResource(R.string.details_remove_watchlist)
            else stringResource(R.string.details_add_watchlist),
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
          color =
            if (isInWatchlist) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      Surface(
        shape = CircleShape,
        color = mehrColors.glassSurface,
        border = BorderStroke(1.dp, mehrColors.glassBorder.copy(alpha = 0.55f)),
        modifier = Modifier.size(50.dp),
      ) {
        IconButton(
          onClick = onShareClick,
          modifier = Modifier.minimumInteractiveComponentSize().testTag("details_share_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Share,
            contentDescription = stringResource(R.string.cd_share_anime),
            tint = MaterialTheme.colorScheme.primary,
          )
        }
      }
    }
  }
}

@Composable
fun DetailsSynopsisCard(
  description: String?,
  modifier: Modifier = Modifier,
) {
  val mehrColors = LocalMehrColors.current
  var isExpanded by remember { mutableStateOf(false) }
  var hasOverflow by remember { mutableStateOf(false) }
  val displayText = description?.takeIf { it.isNotBlank() } ?: stringResource(R.string.details_synopsis_empty)

  Surface(
    modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp),
    shape = RoundedCornerShape(20.dp),
    color = mehrColors.glassSurface,
    border = BorderStroke(1.dp, mehrColors.glassBorder.copy(alpha = 0.4f)),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(16.dp).animateContentSize(),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Text(
        text = stringResource(R.string.details_synopsis_title),
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onSurface,
      )

      Text(
        text = displayText,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = if (isExpanded) Int.MAX_VALUE else 3,
        overflow = TextOverflow.Ellipsis,
        onTextLayout = { result ->
          if (!isExpanded) {
            hasOverflow = result.hasVisualOverflow
          }
        },
      )

      if (hasOverflow || isExpanded) {
        TextButton(
          onClick = { isExpanded = !isExpanded },
          contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
          modifier = Modifier.align(Alignment.End).minimumInteractiveComponentSize().testTag("details_synopsis_toggle"),
        ) {
          Text(
            text =
              if (isExpanded) stringResource(R.string.details_read_less)
              else stringResource(R.string.details_read_more),
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.primary,
          )
        }
      }
    }
  }
}

@Composable
fun DetailsSeasonTabsRow(
  seasons: List<SeasonTabOption>,
  selectedSeasonAnimeId: Int,
  onSelectSeason: (Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  if (seasons.isEmpty()) return
  val pulseAlpha = rememberNeonPulseAlpha(minAlpha = 0.5f, maxAlpha = 0.9f)
  val seasonRowState = rememberLazyListState()
  val snapFlingBehavior = rememberSnapFlingBehavior(lazyListState = seasonRowState)

  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    HomeSectionHeader(
      title = stringResource(R.string.details_seasons_title),
      showSeeAll = false,
    )

    LazyRow(
      state = seasonRowState,
      flingBehavior = snapFlingBehavior,
      modifier = Modifier.fillMaxWidth().testTag("details_seasons_row"),
      contentPadding = PaddingValues(horizontal = 16.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      items(items = seasons, key = { it.animeId }) { season ->
        val selected = season.animeId == selectedSeasonAnimeId
        val pillShape = RoundedCornerShape(100.dp)
        val containerColor by
          animateColorAsState(
            targetValue =
              if (selected) MaterialTheme.colorScheme.primary
              else MaterialTheme.colorScheme.surfaceContainerLow,
            animationSpec = spring(),
            label = "season_tab_bg",
          )
        val textColor by
          animateColorAsState(
            targetValue =
              if (selected) MaterialTheme.colorScheme.onPrimary
              else MaterialTheme.colorScheme.onSurfaceVariant,
            animationSpec = spring(),
            label = "season_tab_text",
          )

        Surface(
          modifier =
            Modifier.minimumInteractiveComponentSize()
              .clip(pillShape)
              .then(
                if (selected) {
                  Modifier.neonEdgeGlow(
                    shape = pillShape,
                    enabled = true,
                    pulseAlpha = pulseAlpha,
                  )
                } else {
                  Modifier
                }
              )
              .clickable { onSelectSeason(season.animeId) }
              .testTag("season_tab_${season.animeId}"),
          shape = pillShape,
          color = containerColor,
          border =
            if (selected) null
            else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
          val seasonLabel =
            when (season.seasonIndex) {
              0 -> stringResource(R.string.details_season_first)
              1 -> stringResource(R.string.details_season_second)
              2 -> stringResource(R.string.details_season_third)
              else -> stringResource(R.string.details_season_nth, toPersianNumber(season.seasonIndex + 1))
            }
          Box(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center,
          ) {
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
              Text(
                text = seasonLabel,
                style =
                  MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                  ),
                color = textColor,
                maxLines = 1,
              )
              // M-P1: show the season's own subtitle (its title) under the label.
              season.subtitle?.takeIf { it.isNotBlank() }?.let { subtitle ->
                Text(
                  text = subtitle,
                  style = MaterialTheme.typography.labelSmall,
                  color = textColor.copy(alpha = 0.85f),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
fun DetailsEpisodeCard(
  episode: Episode,
  /** Effective season of this row, for a unique report test tag. 1.0.2. */
  rowSeasonNumber: Int? = null,
  durationMinutes: Int?,
  downloadItem: DownloadItem? = null,
  /** Per-episode progress (null = never played). 1.0.2. */
  progress: EpisodeProgress? = null,
  /** True while this episode's links are resolving — small inline spinner, no modal. 1.0.2. */
  isResolving: Boolean = false,
  /** True when this is the highest episode watched so far. 1.0.2. */
  isHighestWatched: Boolean = false,
  /** True after this episode's broken link was already reported. 1.0.2. */
  isReportDisabled: Boolean = false,
  onPlayEpisode: () -> Unit,
  onDownloadEpisode: () -> Unit,
  onReportBrokenLink: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val mehrColors = LocalMehrColors.current
  val cardShape = RoundedCornerShape(18.dp)

  Surface(
    modifier =
      modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp)
        .minimumInteractiveComponentSize()
        .clip(cardShape)
        // M-P4: un-aired episodes are not tappable at all.
        .clickable(enabled = episode.isAired && !isResolving, onClick = onPlayEpisode)
        .testTag("episode_card_${episode.episodeNumber}"),
    shape = cardShape,
    color = mehrColors.glassSurface,
    border = BorderStroke(1.dp, mehrColors.glassBorder.copy(alpha = 0.36f)),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      // Episode Number Pill
      Surface(
        modifier = Modifier.size(44.dp),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Text(
            text = toPersianNumber(episode.episodeNumber),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.primary,
          )
        }
      }

      // Episode Title + Duration + Per-episode progress
      val resolvedEpisodeTitle =
        episode.title.ifBlank {
          stringResource(R.string.episode_fallback_title, toPersianNumber(episode.episodeNumber))
        }
      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Text(
          text = resolvedEpisodeTitle,
          style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )

        // 1.0.2: "ادامه پخش + X٪" / "دیده شده" for this episode, inside
        // this anime's details screen. Completed = >= 85%
        // (EpisodeProgress.WATCHED_THRESHOLD_PERCENT, 1.0.5 — read-time
        // only, the stored position is never rewritten). The bar below
        // is the per-episode progress bar: it is always drawn when a
        // position exists, at 0% it simply draws empty.
        val progressFraction = progress?.progressFraction ?: 0f
        if (progress != null && progressFraction > 0f) {
          val percent = (progressFraction * 100f).roundToInt()
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            LinearProgressIndicator(
              progress = { progressFraction },
              modifier =
                Modifier.weight(1f)
                  .height(4.dp)
                  .clip(RoundedCornerShape(100.dp)),
              color = MaterialTheme.colorScheme.primary,
              trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            )
            Text(
              text =
                if (progress.isCompleted) {
                  stringResource(R.string.details_episode_watched)
                } else {
                  stringResource(R.string.details_continue_playback) +
                    " • " +
                    stringResource(
                      R.string.continue_watched_percent,
                      toPersianNumber(percent),
                    )
                },
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
              color = MaterialTheme.colorScheme.primary,
              maxLines = 1,
            )
          }
        }

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          // m-P4: no duration row when the anime has no duration (was: magic 24).
          if (durationMinutes != null) {
            val durationText =
              stringResource(
                R.string.details_duration_minutes,
                toPersianNumber(durationMinutes),
              )
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.Schedule,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(13.dp),
              )
              Text(
                text = durationText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }

          // 1.0.11: audio language of this episode's streams — every
          // resolved link is original audio + Persian subtitle (dub was
          // removed in 1.0.2 and is never offered), so the honest
          // pre-playback label is "زبان اصلی". The actual language
          // (ژاپنی / انگلیسی / …) is shown in the player once the file's
          // own audio tracks are known.
          Surface(
            shape = RoundedCornerShape(100.dp),
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
          ) {
            Text(
              text = stringResource(R.string.audio_language_original),
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.primary,
              modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
            )
          }

          if (!episode.isAired) {
            Surface(
              shape = RoundedCornerShape(100.dp),
              color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
              Text(
                text = stringResource(R.string.details_not_aired),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
              )
            }
          }

          // 1.0.2: marks the highest episode watched so far.
          if (isHighestWatched && episode.isAired) {
            Surface(
              shape = RoundedCornerShape(100.dp),
              color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
            ) {
              Text(
                text = stringResource(R.string.details_last_watched_episode),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
              )
            }
          }
        }
      }

      // Report + Download Status + Play Icon Actions
      Row(
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        // 1.0.2: report a broken link for episodes that will not play.
        // No source name is shown; it is only stored internally.
        IconButton(
          onClick = onReportBrokenLink,
          enabled = episode.isAired && !isReportDisabled,
          modifier =
            Modifier.minimumInteractiveComponentSize()
              .testTag("episode_report_s${rowSeasonNumber ?: episode.seasonNumber ?: 0}_ep_${episode.episodeNumber}"),
        ) {
          Icon(
            // 1.0.3: after a report the flag becomes a full-tint check, so
            // the user can see the report went through (the toast alone
            // was too easy to miss).
            imageVector =
              if (isReportDisabled) Icons.Rounded.CheckCircle else Icons.Rounded.Flag,
            contentDescription = stringResource(R.string.details_report_broken_link),
            tint =
              if (isReportDisabled) MaterialTheme.colorScheme.primary
              else MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        IconButton(
          onClick = onDownloadEpisode,
          modifier =
            Modifier.minimumInteractiveComponentSize()
              .testTag("episode_download_${episode.episodeNumber}"),
        ) {
          when (downloadItem?.status) {
            DownloadStatus.COMPLETED -> {
              Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = stringResource(R.string.cd_episode_downloaded),
                tint = MaterialTheme.colorScheme.primary,
              )
            }
            DownloadStatus.DOWNLOADING -> {
              Box(contentAlignment = Alignment.Center, modifier = Modifier.size(26.dp)) {
                CircularProgressIndicator(
                  progress = { (downloadItem.progressPercent.coerceIn(0, 100) / 100f) },
                  modifier = Modifier.size(24.dp),
                  strokeWidth = 2.5.dp,
                  color = MaterialTheme.colorScheme.primary,
                  trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                )
              }
            }
            DownloadStatus.PAUSED -> {
              Icon(
                imageVector = Icons.Rounded.PauseCircle,
                contentDescription = stringResource(R.string.cd_episode_download_paused),
                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
              )
            }
            DownloadStatus.FAILED -> {
              Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = stringResource(R.string.downloads_status_failed),
                tint = MaterialTheme.colorScheme.error,
              )
            }
            null -> {
              Icon(
                imageVector = Icons.Outlined.FileDownload,
                contentDescription = stringResource(R.string.cd_download_episode),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }

        // 1.0.2: while resolving, a small spinner replaces the play button
        // (the old full-screen "resolving" modal is gone).
        if (isResolving) {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(48.dp).testTag("episode_resolving_${episode.episodeNumber}"),
          ) {
            CircularProgressIndicator(
              modifier = Modifier.size(24.dp),
              strokeWidth = 2.5.dp,
              color = MaterialTheme.colorScheme.primary,
            )
          }
        } else {
          Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primary,
          ) {
            IconButton(
              // M-P4: the inner play button is disabled for un-aired episodes too.
              onClick = onPlayEpisode,
              enabled = episode.isAired,
              modifier =
                Modifier.minimumInteractiveComponentSize()
                  .testTag("episode_play_${episode.episodeNumber}"),
            ) {
              Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = stringResource(R.string.cd_play_episode),
                tint = MaterialTheme.colorScheme.onPrimary,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
fun DetailsRelatedAnimeRow(
  relations: List<RelatedAnime>,
  onRelationClick: (RelatedAnime) -> Unit,
  modifier: Modifier = Modifier,
) {
  if (relations.isEmpty()) return
  val mehrColors = LocalMehrColors.current
  val relatedRowState = rememberLazyListState()
  val snapFlingBehavior = rememberSnapFlingBehavior(lazyListState = relatedRowState)

  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    HomeSectionHeader(
      title = stringResource(R.string.details_related_anime_title),
      showSeeAll = false,
    )

    LazyRow(
      state = relatedRowState,
      flingBehavior = snapFlingBehavior,
      modifier = Modifier.fillMaxWidth().testTag("details_related_anime_row"),
      contentPadding = PaddingValues(horizontal = 16.dp),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      items(items = relations.distinctBy { it.id }, key = { it.id }) { related ->
        val cardShape = RoundedCornerShape(16.dp)
        val cardInteraction = remember { MutableInteractionSource() }
        Column(
          modifier =
            Modifier.width(118.dp)
              .tilt3DCard(
                shape = cardShape,
                interactionSource = cardInteraction,
              )
              .clip(cardShape)
              .clickable(
                interactionSource = cardInteraction,
                indication = null,
                onClick = { onRelationClick(related) },
              )
              .testTag("related_anime_card_${related.id}"),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Surface(
            modifier = Modifier.fillMaxWidth().aspectRatio(2f / 3f),
            shape = cardShape,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, mehrColors.glassBorder.copy(alpha = 0.35f)),
          ) {
            Box(modifier = Modifier.fillMaxWidth()) {
              AsyncImage(
                model = related.coverImageUrl,
                contentDescription = related.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
              )
              Box(
                modifier =
                  Modifier.matchParentSize()
                    .align(Alignment.BottomCenter)
                    .background(
                      Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.50f))
                      )
                    ),
              )
              Surface(
                modifier = Modifier.align(Alignment.TopEnd).padding(6.dp),
                shape = RoundedCornerShape(100.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                border =
                  BorderStroke(0.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
              ) {
                Text(
                  text = stringResource(related.relationLabelRes),
                  style =
                    MaterialTheme.typography.labelSmall.copy(
                      fontSize = 10.sp,
                      fontWeight = FontWeight.Bold,
                    ),
                  color = MaterialTheme.colorScheme.primary,
                  maxLines = 1,
                  modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                )
              }
            }
          }

          Text(
            text = related.title,
            style =
              MaterialTheme.typography.titleSmall.copy(
                fontSize = 13.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.Bold,
              ),
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )

          val subText =
            related.seasonYear?.let { toPersianNumber(it) }
              ?: stringResource(related.format.labelRes)
          Text(
            text = subText,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
  }
}

@Composable
fun DetailsLoadingShimmer(modifier: Modifier = Modifier) {
  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    Box(
      modifier = Modifier.fillMaxWidth().height(256.dp).diagonalGlassShimmer()
    ) {
      MehrLottieLoadingBadge(
        modifier = Modifier.align(Alignment.Center)
      )
    }
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
      horizontalArrangement = Arrangement.spacedBy(16.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier =
          Modifier.width(118.dp)
            .aspectRatio(2f / 3f)
            .clip(RoundedCornerShape(20.dp))
            .diagonalGlassShimmer()
      )
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(
          modifier =
            Modifier.fillMaxWidth(0.9f)
              .height(24.dp)
              .clip(RoundedCornerShape(8.dp))
              .diagonalGlassShimmer()
        )
        Box(
          modifier =
            Modifier.fillMaxWidth(0.6f)
              .height(16.dp)
              .clip(RoundedCornerShape(8.dp))
              .diagonalGlassShimmer()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          repeat(3) {
            Box(
              modifier =
                Modifier.width(56.dp)
                  .height(22.dp)
                  .clip(RoundedCornerShape(100.dp))
                  .diagonalGlassShimmer()
            )
          }
        }
      }
    }
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Box(
        modifier =
          Modifier.weight(1.2f)
            .height(50.dp)
            .clip(RoundedCornerShape(100.dp))
            .diagonalGlassShimmer()
      )
      Box(
        modifier =
          Modifier.weight(1f)
            .height(50.dp)
            .clip(RoundedCornerShape(100.dp))
            .diagonalGlassShimmer()
      )
    }
    repeat(4) {
      Box(
        modifier =
          Modifier.fillMaxWidth()
            .padding(horizontal = 16.dp)
            .height(72.dp)
            .clip(RoundedCornerShape(18.dp))
            .diagonalGlassShimmer()
      )
    }
  }
}

/**
 * 1.0.5: library-status row on the details screen — shown only while
 * the anime is in the watchlist. The pill shows the current status;
 * tapping "تغییر وضعیت" opens the status dialog (see DetailsScreen).
 * The status itself is local only and is changed from here, never
 * from the watchlist toggle next to it.
 */
@Composable
fun DetailsWatchlistStatusRow(
  currentStatus: WatchlistStatus,
  onChangeStatusClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val mehrColors = LocalMehrColors.current
  Surface(
    modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp),
    shape = RoundedCornerShape(20.dp),
    color = mehrColors.glassSurface,
    border = BorderStroke(1.dp, mehrColors.glassBorder.copy(alpha = 0.4f)),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      // The pill is the current status; the button next to it says
      // what it does, so the row needs no separate title.
      Surface(
        shape = RoundedCornerShape(100.dp),
        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
      ) {
        Text(
          text = stringResource(currentStatus.labelRes),
          style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
          color = MaterialTheme.colorScheme.primary,
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
      }
      Spacer(modifier = Modifier.weight(1f))
      TextButton(
        onClick = onChangeStatusClick,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
        modifier = Modifier.minimumInteractiveComponentSize().testTag("details_change_status_button"),
      ) {
        Text(
          text = stringResource(R.string.library_status_dialog_title),
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.primary,
        )
      }
    }
  }
}

/**
 * 1.0.5: countdown to the next episode of a currently-airing anime.
 * Shown only when [nextAiring] carries a known future airing time —
 * a null `timeUntilAiringSec` means "unknown", never "airing now", so
 * the card is hidden rather than showing a wrong countdown.
 */
@Composable
fun DetailsCountdownCard(
  nextAiring: NextAiringInfo,
  modifier: Modifier = Modifier,
) {
  val mehrColors = LocalMehrColors.current
  // 1.0.6 (#19): re-tick once a minute so the countdown moves while the
  // card stays on screen. The remaining time is recomputed from the
  // absolute airing instant, so drift never accumulates; a null
  // timeUntilAiringSec still means "unknown" and hides the card.
  if (nextAiring.timeUntilAiringSec == null) return
  var nowEpochSec by remember { mutableStateOf(System.currentTimeMillis() / 1000L) }
  LaunchedEffect(Unit) {
    while (true) {
      delay(60_000L)
      nowEpochSec = System.currentTimeMillis() / 1000L
    }
  }
  val timeUntilSec = nextAiring.airingAtEpochSec - nowEpochSec
  if (timeUntilSec <= 0L) return
  Surface(
    modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp),
    shape = RoundedCornerShape(20.dp),
    color = mehrColors.glassSurface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(
        imageVector = Icons.Rounded.Schedule,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(22.dp),
      )
      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = stringResource(R.string.details_next_airing_title),
          style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text =
            stringResource(
              R.string.details_next_airing_in,
              toPersianNumber(nextAiring.episode),
              formatCountdownDuration(timeUntilSec),
            ),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}

/**
 * 1.0.5: formats a countdown (seconds until airing) as "X روز و Y
 * ساعت" / "X ساعت و Y دقیقه" / "X دقیقه". At most the two largest
 * units are shown; under a minute it is "به‌زودی". Numbers go through
 * [toPersianNumber] so the fa/en locale handling stays in one place.
 */
@Composable
private fun formatCountdownDuration(timeUntilSec: Long): String {
  if (timeUntilSec < 60L) return stringResource(R.string.details_countdown_soon)
  val days = (timeUntilSec / 86_400L).toInt()
  val hours = ((timeUntilSec % 86_400L) / 3_600L).toInt()
  val minutes = ((timeUntilSec % 3_600L) / 60L).toInt()
  return when {
    days > 0 && hours > 0 ->
      stringResource(
        R.string.details_countdown_days_hours,
        toPersianNumber(days),
        toPersianNumber(hours),
      )
    days > 0 ->
      stringResource(R.string.details_countdown_days_only, toPersianNumber(days))
    hours > 0 && minutes > 0 ->
      stringResource(
        R.string.details_countdown_hours_minutes,
        toPersianNumber(hours),
        toPersianNumber(minutes),
      )
    hours > 0 ->
      stringResource(R.string.details_countdown_hours_only, toPersianNumber(hours))
    else ->
      stringResource(R.string.details_countdown_minutes_only, toPersianNumber(minutes))
  }
}

/**
 * 1.0.5: trailer card. Shown only when [trailer] has a watch URL —
 * [AnimeTrailer.watchUrl] is null for sites the app cannot open, and
 * the caller hides the card then. Tapping opens the video in the
 * YouTube app / browser (an external intent, never an in-app player).
 */
@Composable
fun DetailsTrailerCard(
  trailer: AnimeTrailer,
  onWatchTrailer: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val watchUrl = trailer.watchUrl ?: return
  val mehrColors = LocalMehrColors.current
  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    HomeSectionHeader(
      title = stringResource(R.string.details_trailer_title),
      showSeeAll = false,
    )
    Surface(
      modifier =
        Modifier.fillMaxWidth()
          .padding(horizontal = 16.dp)
          .clip(RoundedCornerShape(20.dp))
          .clickable { onWatchTrailer(watchUrl) }
          .testTag("details_trailer_card"),
      shape = RoundedCornerShape(20.dp),
      color = mehrColors.glassSurface,
      border = BorderStroke(1.dp, mehrColors.glassBorder.copy(alpha = 0.4f)),
    ) {
      Box(
        modifier = Modifier.fillMaxWidth().height(180.dp),
        contentAlignment = Alignment.Center,
      ) {
        val posterPlaceholder = rememberPosterPlaceholderPainter()
        AsyncImage(
          model = trailer.thumbnailUrl,
          contentDescription = stringResource(R.string.details_trailer_title),
          contentScale = ContentScale.Crop,
          placeholder = posterPlaceholder,
          error = posterPlaceholder,
          fallback = posterPlaceholder,
          modifier = Modifier.fillMaxSize(),
        )
        Surface(
          modifier = Modifier.size(56.dp),
          shape = CircleShape,
          color = MaterialTheme.colorScheme.primary.copy(alpha = 0.92f),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Rounded.PlayArrow,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onPrimary,
              modifier = Modifier.size(32.dp),
            )
          }
        }
        Surface(
          modifier = Modifier.align(Alignment.BottomStart).padding(12.dp),
          shape = RoundedCornerShape(100.dp),
          color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
        ) {
          Text(
            text = stringResource(R.string.details_trailer_watch),
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
          )
        }
      }
    }
  }
}

/**
 * 1.0.5: studio row — the animation studio the source reports for this
 * anime ([Anime.studioName], already mapped from the details query).
 * Hidden when unknown.
 */
@Composable
fun DetailsStudioRow(
  studioName: String,
  modifier: Modifier = Modifier,
) {
  if (studioName.isBlank()) return
  val mehrColors = LocalMehrColors.current
  Surface(
    modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp),
    shape = RoundedCornerShape(20.dp),
    color = mehrColors.glassSurface,
    border = BorderStroke(1.dp, mehrColors.glassBorder.copy(alpha = 0.4f)),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = stringResource(R.string.details_studio_label),
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onSurface,
      )
      Text(
        text = studioName,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

/**
 * 1.0.5: characters row — main roles first (the query sorts by role),
 * at most 10. Each card shows the portrait, the name, the role pill
 * and the Japanese voice actor when the source knows one. Hidden when
 * the list is empty.
 */
@Composable
fun DetailsCharactersRow(
  characters: List<AnimeCharacter>,
  modifier: Modifier = Modifier,
) {
  if (characters.isEmpty()) return
  val mehrColors = LocalMehrColors.current
  val rowState = rememberLazyListState()
  val snapFlingBehavior = rememberSnapFlingBehavior(lazyListState = rowState)

  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    HomeSectionHeader(
      title = stringResource(R.string.details_characters_title),
      showSeeAll = false,
    )

    LazyRow(
      state = rowState,
      flingBehavior = snapFlingBehavior,
      modifier = Modifier.fillMaxWidth().testTag("details_characters_row"),
      contentPadding = PaddingValues(horizontal = 16.dp),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      items(items = characters, key = { it.id }) { character ->
        val cardShape = RoundedCornerShape(16.dp)
        Column(
          modifier = Modifier.width(110.dp).testTag("details_character_${character.id}"),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Surface(
            modifier = Modifier.fillMaxWidth().aspectRatio(2f / 3f),
            shape = cardShape,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, mehrColors.glassBorder.copy(alpha = 0.35f)),
          ) {
            Box(modifier = Modifier.fillMaxWidth()) {
              val posterPlaceholder = rememberPosterPlaceholderPainter()
              AsyncImage(
                model = character.imageUrl,
                contentDescription = character.name,
                contentScale = ContentScale.Crop,
                placeholder = posterPlaceholder,
                error = posterPlaceholder,
                fallback = posterPlaceholder,
                modifier = Modifier.matchParentSize(),
              )
              Surface(
                modifier = Modifier.align(Alignment.TopEnd).padding(6.dp),
                shape = RoundedCornerShape(100.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                border =
                  BorderStroke(0.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
              ) {
                Text(
                  text = stringResource(characterRoleLabelRes(character.role)),
                  style =
                    MaterialTheme.typography.labelSmall.copy(
                      fontSize = 10.sp,
                      fontWeight = FontWeight.Bold,
                    ),
                  color = MaterialTheme.colorScheme.primary,
                  maxLines = 1,
                  modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                )
              }
            }
          }

          Text(
            text = character.name,
            style =
              MaterialTheme.typography.titleSmall.copy(
                fontSize = 13.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.Bold,
              ),
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )

          character.voiceActorName?.takeIf { it.isNotBlank() }?.let { voiceActor ->
            Text(
              text =
                stringResource(R.string.details_character_voice_actor, voiceActor),
              style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
    }
  }
}

private fun characterRoleLabelRes(role: String): Int =
  when (role.uppercase()) {
    "MAIN" -> R.string.details_character_main
    "SUPPORTING" -> R.string.details_character_supporting
    else -> R.string.details_character_background
  }
