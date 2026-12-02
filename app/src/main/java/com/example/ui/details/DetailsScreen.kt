@file:OptIn(androidx.compose.animation.ExperimentalSharedTransitionApi::class)

package com.example.ui.details

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.MovieFilter
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.remote.streaming.JsoupStreamingScraper
import com.example.data.remote.streaming.StreamAudioType
import com.example.data.remote.streaming.StreamingSource
import com.example.domain.model.Anime
import com.example.domain.model.Episode
import com.example.domain.model.WatchlistStatus
import com.example.ui.components.MehrToastHost
import com.example.ui.components.rememberMehrToastState
import com.example.ui.details.components.DetailsActionSection
import com.example.ui.details.components.DetailsCharactersRow
import com.example.ui.details.components.DetailsCountdownCard
import com.example.ui.details.components.DetailsEpisodeCard
import com.example.ui.details.components.DetailsHeroHeader
import com.example.ui.details.components.DetailsLoadingShimmer
import com.example.ui.details.components.DetailsRelatedAnimeRow
import com.example.ui.details.components.DetailsSeasonTabsRow
import com.example.ui.details.components.DetailsStudioRow
import com.example.ui.details.components.DetailsSynopsisCard
import com.example.ui.details.components.DetailsTrailerCard
import com.example.ui.details.components.DetailsWatchlistStatusRow
import com.example.ui.home.components.HomeSectionHeader
import com.example.ui.home.components.toPersianNumber
import com.example.ui.player.PlayerActivity
import com.example.ui.player.PlayerQualityOption
import com.example.ui.theme.LocalMehrColors
import com.example.ui.webview.WebViewPlayerActivity

@Composable
fun DetailsScreen(
  viewModel: DetailsViewModel,
  sharedKey: String,
  sharedTransitionScope: SharedTransitionScope? = null,
  animatedVisibilityScope: AnimatedVisibilityScope? = null,
  preferredQualityLabel: String = "720p",
  autoPlayNextEpisode: Boolean = true,
  enableSubtitlesByDefault: Boolean = true,
  dataSaverEnabled: Boolean = false,
  onBackClick: () -> Unit,
  onOpenRelatedAnime: (Int, String) -> Unit = { _, _ -> },
  onPlayEpisode: (Anime, Episode, StreamAudioType) -> Unit = { _, _, _ -> },
  onDownloadEpisode: (Anime, Episode, StreamAudioType) -> Unit = { _, _, _ -> },
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val streamResolutionState by viewModel.streamResolutionState.collectAsStateWithLifecycle()
  var mappingDialogTarget by remember { mutableStateOf<StreamResolutionState.Failed?>(null) }
  var pendingDownloadTarget by remember { mutableStateOf<Episode?>(null) }
  // 1.0.5: library-status dialog (same AlertDialog + radio-row pattern
  // as the download quality picker below).
  var statusDialogOpen by remember { mutableStateOf(false) }
  val toastState = rememberMehrToastState()

  val notificationPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      // M-P11: only start the download when the permission was actually granted.
      if (granted) {
        pendingDownloadTarget?.let { viewModel.requestDownload(it, preferredQualityLabel) }
      } else {
        toastState.show(context.getString(R.string.downloads_permission_denied_msg), isError = true)
      }
      pendingDownloadTarget = null
    }

  fun startDownloadWithPermission(anime: Anime, episode: Episode) {
    onDownloadEpisode(anime, episode, StreamAudioType.PERSIAN_SUB)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      val granted =
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
          PackageManager.PERMISSION_GRANTED
      if (!granted) {
        pendingDownloadTarget = episode
        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        return
      }
    }
    // 1.0.2: resolves the episode's qualities first, then shows the quality
    // picker — the download itself starts from the picker.
    viewModel.requestDownload(episode, preferredQualityLabel)
  }

  LaunchedEffect(Unit) {
    viewModel.downloadFeedback.collect { event ->
      val (message, isError) =
        when (event) {
          is DownloadFeedbackEvent.Started ->
            context.getString(
              R.string.downloads_started_msg,
              toPersianNumber(event.episodeNumber),
            ) to false
          DownloadFeedbackEvent.NoDirectLink ->
            context.getString(R.string.downloads_no_direct_link_msg) to true
        }
      toastState.show(message, isError = isError)
    }
  }

  // 1.0.2: broken-link report confirmation (stored locally, no server yet).
  LaunchedEffect(Unit) {
    viewModel.reportFeedback.collect { stored ->
      toastState.show(
        context.getString(
          if (stored) R.string.details_report_broken_link_done
          else R.string.details_report_broken_link_failed
        ),
        isError = !stored,
      )
    }
  }

  // M-P10: the watchlist toast comes only from the toggle result, never
  // optimistically on tap.
  LaunchedEffect(Unit) {
    viewModel.watchlistToggled.collect { nowInWatchlist ->
      toastState.show(
        context.getString(
          if (nowInWatchlist) R.string.details_watchlist_added_toast
          else R.string.details_watchlist_removed_toast
        )
      )
    }
  }

  // 1.0.5: the status toast comes only from the stored result, never
  // optimistically on tap — same rule as the watchlist toggle above.
  LaunchedEffect(Unit) {
    viewModel.watchlistStatusChanged.collect { status ->
      toastState.show(
        context.getString(
          R.string.library_status_updated,
          context.getString(status.labelRes),
        )
      )
    }
  }

  LaunchedEffect(streamResolutionState) {
    val resolved = streamResolutionState as? StreamResolutionState.Resolved ?: return@LaunchedEffect
    val directLinks = resolved.result.links.filter { it.isDirectHlsOrVideo }
    val successState = uiState as? DetailsUiState.Success
    // Resume position: per-episode progress first, then the anime-level
    // continue-watching row as a fallback.
    val episodeProgress =
      successState?.episodeProgressByKey?.progressFor(
        resolved.episode,
        successState.currentSeasonNumber,
      )
    val initialPositionMs =
      episodeProgress?.positionMs?.takeIf { it > 0L }
        ?: if (successState?.continueProgress?.episodeNumber == resolved.episode.episodeNumber) {
          successState.continueProgress.positionMs
        } else {
          0L
        }
    val resolvedEpisodeTitle =
      resolved.episode.title.ifBlank {
        context.getString(
          R.string.episode_fallback_title,
          toPersianNumber(resolved.episode.episodeNumber),
        )
      }

    if (directLinks.isNotEmpty()) {
      val qualityOptions =
        directLinks.map { link ->
          PlayerQualityOption(
            url = link.url,
            qualityLabel = link.qualityLabel,
            // 1.0.10: the per-quality subtitle file (Filmjoo) rides
            // with the option so the player can hand it to an
            // external player; null for Animex / Bolbol / local.
            subtitleUrl = link.subtitleUrl,
            referer = link.headers["Referer"].orEmpty(),
            userAgent =
              link.headers["User-Agent"].orEmpty().ifBlank {
                JsoupStreamingScraper.DEFAULT_BROWSER_USER_AGENT
              },
          )
        }
      val animeEpisodes = resolved.anime.episodes
      context.startActivity(
        PlayerActivity.createIntent(
          context = context,
          animeId = resolved.anime.id,
          animeTitle = resolved.anime.displayTitle,
          coverImageUrl = resolved.anime.coverImageUrl,
          episodeNumber = resolved.episode.episodeNumber,
          episodeTitle = resolvedEpisodeTitle,
          // 1.0.2: the player saves per-episode progress keyed by
          // (season, episode), so the effective season goes with the intent.
          seasonNumber =
            resolved.episode.effectiveSeasonNumber(successState?.currentSeasonNumber),
          // 1.0.2: dub removed — playback is always Persian subtitle.
          audioType = StreamAudioType.PERSIAN_SUB,
          // 1.0.2: source names are never shown in the UI; the player keeps
          // the value only as an internal extra (the active source of
          // these links, so its source-level fallback can exclude it).
          sourceName = resolved.result.activeSource.persianName,
          initialPositionMs = initialPositionMs,
          qualityOptions = qualityOptions,
          preferredQualityLabel = preferredQualityLabel,
          autoPlayNextEpisode = autoPlayNextEpisode,
          enableSubtitlesByDefault = enableSubtitlesByDefault,
          dataSaverEnabled = dataSaverEnabled,
          episodeNumbers = animeEpisodes.map { it.episodeNumber }.toIntArray(),
          episodeTitles =
            ArrayList(
              animeEpisodes.map { ep ->
                ep.title.ifBlank {
                  context.getString(
                    R.string.episode_fallback_title,
                    toPersianNumber(ep.episodeNumber),
                  )
                }
              }
            ),
        )
      )
    } else {
      val embedLink = resolved.result.links.firstOrNull()
      if (embedLink != null) {
        context.startActivity(
          WebViewPlayerActivity.createIntent(
            context = context,
            url = embedLink.url,
            title = "${resolved.anime.displayTitle} - $resolvedEpisodeTitle",
            // 1.0.2: no source name in the UI (internal extra only).
            sourceName = embedLink.source.persianName,
            referer = embedLink.headers["Referer"].orEmpty(),
          )
        )
      } else {
        // C8: resolved, but zero links at all — show the failure dialog instead
        // of silently clearing the state. Do not clear here; the dialog's
        // dismiss/retry actions clear it.
        viewModel.failResolution(
          resolved,
          context.getString(R.string.stream_error_title),
        )
        return@LaunchedEffect
      }
    }
    viewModel.clearResolutionState()
  }

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    when (val state = uiState) {
      DetailsUiState.Loading -> {
        DetailsLoadingShimmer(
          modifier = Modifier.fillMaxWidth().widthIn(max = 760.dp).testTag("details_loading")
        )
      }

      is DetailsUiState.Error -> {
        DetailsErrorView(
          message = state.message,
          onBackClick = onBackClick,
          onRetry = viewModel::retry,
          modifier = Modifier.fillMaxWidth().widthIn(max = 760.dp),
        )
      }

      is DetailsUiState.Success -> {
        val anime = state.anime
        val episodesHeaderTitle = stringResource(R.string.details_episodes_title)
        // 1.0.2: resolving is shown as a small spinner on the episode row
        // itself (see DetailsEpisodeCard) — no modal overlay any more.
        val resolvingEpisodeNumber =
          (streamResolutionState as? StreamResolutionState.Resolving)?.episodeNumber
        // 1.0.2: episodes grouped by their effective season — the season the
        // episode itself reports (Episode.seasonNumber), otherwise this
        // screen's season-tab position. Null key = season unknown: one
        // plain group with no season header.
        val groupedEpisodes =
          remember(anime.episodes, state.currentSeasonNumber) {
            anime.episodes.groupBy { it.effectiveSeasonNumber(state.currentSeasonNumber) }
          }

        LazyColumn(
          modifier =
            Modifier.fillMaxWidth()
              .widthIn(max = 760.dp)
              .navigationBarsPadding()
              .testTag("details_content_list"),
          contentPadding = PaddingValues(bottom = 28.dp),
          verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
          item(key = "details_hero") {
            DetailsHeroHeader(
              anime = anime,
              sharedKey = sharedKey,
              sharedTransitionScope = sharedTransitionScope,
              animatedVisibilityScope = animatedVisibilityScope,
              onBackClick = onBackClick,
            )
          }

          item(key = "details_actions") {
            DetailsActionSection(
              isInWatchlist = state.isInWatchlist,
              continueProgress = state.continueProgress,
              onPlayClick = {
                val targetEpNumber = state.continueProgress?.episodeNumber ?: 1
                val targetEp =
                  anime.episodes.firstOrNull { it.episodeNumber == targetEpNumber }
                // m-P3: the saved episode is gone from the list — say so and do
                // not silently play episode 1 instead.
                if (targetEp == null && state.continueProgress != null &&
                  anime.episodes.isNotEmpty()
                ) {
                  toastState.show(context.getString(R.string.details_resume_episode_missing), isError = true)
                } else {
                  // m-P2: the synthetic fallback title is built here, for the
                  // episode actually being played, not hard-coded to "قسمت ۱".
                  val episodeToPlay =
                    targetEp
                      ?: Episode(
                        animeId = anime.id,
                        episodeNumber = targetEpNumber,
                        title =
                          "${context.getString(R.string.episode_prefix)} " +
                            toPersianNumber(targetEpNumber),
                      )
                  // 1.0.2: resume always plays Persian subtitle — no dialog,
                  // and old saved dub rows are never replayed as dub.
                  onPlayEpisode(anime, episodeToPlay, StreamAudioType.PERSIAN_SUB)
                  viewModel.resolveAndPlay(episodeToPlay)
                }
              },
              onToggleWatchlist = {
                // M-P10: no toast here — it comes from viewModel.watchlistToggled.
                viewModel.toggleWatchlist()
              },
              onShareClick = {
                // 1.0.10: no external catalogue link any more — source
                // anime have negative ids, so an anilist.co/anime/<id>
                // URL would be a dead link. The share is just the
                // title + app name (details_share_text is 1-arg now).
                val shareBody = context.getString(R.string.details_share_text, anime.displayTitle)
                val sendIntent =
                  Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, anime.displayTitle)
                    putExtra(Intent.EXTRA_TEXT, shareBody)
                  }
                context.startActivity(
                  Intent.createChooser(sendIntent, context.getString(R.string.details_share))
                )
              },
            )
          }

          // 1.0.5: library status — only while the anime is in the
          // watchlist. The row shows the current status; the dialog
          // (below, same pattern as the quality picker) changes it.
          if (state.isInWatchlist) {
            item(key = "details_watchlist_status") {
              DetailsWatchlistStatusRow(
                currentStatus = state.watchlistStatus ?: WatchlistStatus.PLANNING,
                onChangeStatusClick = { statusDialogOpen = true },
              )
            }
          }

          // 1.0.5: countdown to the next episode — only for a
          // currently-airing anime with a known future airing time.
          // A null timeUntilAiringSec means "unknown", never "now".
          val nextAiring = anime.nextAiringEpisode
          if (nextAiring != null &&
            nextAiring.timeUntilAiringSec != null &&
            nextAiring.timeUntilAiringSec > 0L
          ) {
            item(key = "details_next_airing") {
              DetailsCountdownCard(nextAiring = nextAiring)
            }
          }

          item(key = "details_synopsis") {
            DetailsSynopsisCard(description = anime.description)
          }

          // 1.0.5: animation studio (already in the details query +
          // mapper) and trailer (separate extras query — the card is
          // hidden until the extras land, so the screen never waits
          // on them).
          anime.studioName?.takeIf { it.isNotBlank() }?.let { studioName ->
            item(key = "details_studio") {
              DetailsStudioRow(studioName = studioName)
            }
          }

          anime.trailer?.takeIf { it.watchUrl != null }?.let { trailer ->
            item(key = "details_trailer") {
              DetailsTrailerCard(
                trailer = trailer,
                onWatchTrailer = { url ->
                  // 1.0.11: the trailer plays INSIDE the app (the
                  // existing in-app WebView player) instead of
                  // opening YouTube externally. External YouTube is
                  // only the fallback when the in-app player cannot
                  // start; the error toast is the last resort. The
                  // card itself is already hidden when there is no
                  // trailer URL, so no dead button is ever shown.
                  // 1.0.6 (#20): a failed trailer intent must not fail
                  // silently — the generic error string already exists
                  // (err_unknown, fa + en), so no new string is needed.
                  val inAppStarted =
                    runCatching {
                      context.startActivity(
                        WebViewPlayerActivity.createIntent(
                          context = context,
                          url = url,
                          title = anime.displayTitle,
                          sourceName = "",
                          referer = "",
                        )
                      )
                      true
                    }.getOrDefault(false)
                  if (!inAppStarted) {
                    runCatching {
                      context.startActivity(
                        Intent(Intent.ACTION_VIEW, Uri.parse(url))
                      )
                    }.onFailure {
                      toastState.show(context.getString(R.string.err_unknown), isError = true)
                    }
                  }
                },
              )
            }
          }

          item(key = "details_seasons") {
            DetailsSeasonTabsRow(
              seasons = state.seasonTabs,
              selectedSeasonAnimeId = state.selectedSeasonAnimeId,
              onSelectSeason = viewModel::selectSeason,
            )
          }

          item(key = "details_episodes_header") {
            HomeSectionHeader(
              title = episodesHeaderTitle,
              showSeeAll = false,
            )
          }

          // 1.0.2: up to which episode was last watched, inside this anime's
          // own screen (the home "continue watching" row is untouched).
          val highestWatched = state.highestWatchedEpisode
          if (highestWatched != null) {
            item(key = "details_highest_watched") {
              Text(
                text = highestWatchedText(highestWatched),
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
              )
            }
          }

          if (anime.episodes.isEmpty()) {
            item(key = "details_episodes_empty") { DetailsEpisodesEmptyCard() }
          } else {
            groupedEpisodes.forEach { (seasonNumber, seasonEpisodes) ->
              if (seasonNumber != null && groupedEpisodes.size > 1) {
                item(key = "details_season_header_$seasonNumber") {
                  Text(
                    text = seasonLabelText(seasonNumber),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                  )
                }
              }
              items(
                items = seasonEpisodes,
                key = { ep -> "${anime.id}_s${seasonNumber ?: 0}_ep_${ep.episodeNumber}" },
              ) { episode ->
                val progress =
                  state.episodeProgressByKey.progressFor(
                    episode,
                    state.currentSeasonNumber,
                  )
                // 1.0.2: the chip marks the row whose progress (as shown by
                // progressFor, including its season-0 fallback) IS the
                // highest-watched row — so chip and progress bar can never
                // disagree on a season-0 row.
                val isHighestWatched =
                  progress != null && highestWatched != null &&
                    progress.seasonNumber == highestWatched.seasonNumber &&
                    progress.episodeNumber == highestWatched.episodeNumber
                DetailsEpisodeCard(
                  episode = episode,
                  rowSeasonNumber = seasonNumber,
                  durationMinutes = anime.durationMinutes,
                  downloadItem = state.episodeDownloads[episode.episodeNumber],
                  progress = progress,
                  isResolving = resolvingEpisodeNumber == episode.episodeNumber,
                  isHighestWatched = isHighestWatched,
                  isReportDisabled =
                    episodeProgressKey(episode, state.currentSeasonNumber) in
                      state.reportedBrokenLinks,
                  onPlayEpisode = {
                    // 1.0.2: episode tap plays Persian subtitle directly —
                    // no dub/sub choice dialog any more.
                    viewModel.playEpisode(episode)
                  },
                  onDownloadEpisode = {
                    startDownloadWithPermission(anime, episode)
                  },
                  onReportBrokenLink = {
                    viewModel.reportBrokenLink(episode)
                  },
                )
              }
            }
          }

          // 1.0.5: characters (separate extras query — hidden until
          // the extras land). Relations below were already a row.
          if (anime.characters.isNotEmpty()) {
            item(key = "details_characters") {
              DetailsCharactersRow(characters = anime.characters)
            }
          }

          if (anime.relations.isNotEmpty()) {
            item(key = "details_related_anime") {
              DetailsRelatedAnimeRow(
                relations = anime.relations,
                onRelationClick = { related ->
                  onOpenRelatedAnime(related.id, "related_poster_${related.id}")
                },
              )
            }
          }
        }
      }
    }

    // Stream Failed Dialog with Retry, Title Mapping, and Ad-Free Browser
    // Fallback. 1.0.2: no audio switch any more (dub removed).
    val failedState = streamResolutionState as? StreamResolutionState.Failed
    if (failedState != null && mappingDialogTarget == null) {
      StreamFailedDialog(
        failed = failedState,
        onRetry = {
          viewModel.resolveAndPlay(failedState.episode)
        },
        onOpenMapping = { mappingDialogTarget = failedState },
        onOpenAdFreeBrowser = {
          val query =
            Uri.encode(
              failedState.anime.englishTitle?.takeIf { it.isNotBlank() }
                ?: failedState.anime.romajiTitle
            )
          // The site search of the first playback source, as the
          // ad-free fallback. The base URL is internal routing only;
          // no source name is shown.
          val url = "${StreamingSource.FILMJOO.baseUrl}/?s=$query"
          viewModel.clearResolutionState()
          val failedEpTitle =
            failedState.episode.title.ifBlank {
              context.getString(
                R.string.episode_fallback_title,
                toPersianNumber(failedState.episode.episodeNumber),
              )
            }
          context.startActivity(
            WebViewPlayerActivity.createIntent(
              context = context,
              url = url,
              title = "${failedState.anime.displayTitle} - $failedEpTitle",
              // 1.0.2: no source name in the UI (internal extra only;
              // this fallback URL is the first source's own site search).
              sourceName = StreamingSource.FILMJOO.persianName,
              referer = StreamingSource.FILMJOO.baseUrl,
            )
          )
        },
        onDismiss = viewModel::clearResolutionState,
      )
    }

    // 1.0.2: download quality picker (only qualities that exist for this
    // episode; pre-selected = saved playback default when available).
    val qualityDialog = (uiState as? DetailsUiState.Success)?.downloadQualityDialog
    if (qualityDialog != null) {
      DownloadQualityDialog(
        choice = qualityDialog,
        onConfirm = viewModel::confirmDownloadQuality,
        onDismiss = viewModel::dismissDownloadQualityDialog,
      )
    }

    // 1.0.5: library-status picker (same AlertDialog + radio-row
    // pattern as the quality picker above). The status is saved only
    // on confirm, and the toast comes from the ViewModel result.
    if (statusDialogOpen) {
      val successState = uiState as? DetailsUiState.Success
      WatchlistStatusDialog(
        currentStatus = successState?.watchlistStatus ?: WatchlistStatus.PLANNING,
        onConfirm = { status ->
          statusDialogOpen = false
          // 1.0.6 (#18): confirming the already-current status must not
          // re-save it or re-toast "status changed to X".
          if (status != (successState?.watchlistStatus ?: WatchlistStatus.PLANNING)) {
            viewModel.setWatchlistStatus(status)
          }
        },
        onDismiss = { statusDialogOpen = false },
      )
    }

    // Custom Title Mapping Dialog (persists to Room TitleMappingEntity & retries)
    val mappingFailed = mappingDialogTarget
    if (mappingFailed != null) {
      TitleMappingDialog(
        anime = mappingFailed.anime,
        onSave = { persianTitle, sourceQuery ->
          mappingDialogTarget = null
          viewModel.saveCustomTitleMapping(
            anime = mappingFailed.anime,
            persianTitle = persianTitle,
            sourceQuery = sourceQuery,
            retryEpisode = mappingFailed.episode,
          )
        },
        onDismiss = { mappingDialogTarget = null },
      )
    }

    MehrToastHost(
      state = toastState,
      modifier = Modifier.align(Alignment.TopCenter),
    )
  }
}

@Composable
private fun seasonLabelText(seasonNumber: Int): String =
  when (seasonNumber) {
    1 -> stringResource(R.string.details_season_first)
    2 -> stringResource(R.string.details_season_second)
    3 -> stringResource(R.string.details_season_third)
    else -> stringResource(R.string.details_season_nth, toPersianNumber(seasonNumber))
  }

/**
 * "Up to which episode was last watched" line. The season is shown only
 * when it is past season 1; both forms are single format strings
 * (details_highest_watched / details_highest_watched_season).
 */
@Composable
private fun highestWatchedText(
  highest: com.example.domain.repository.EpisodeProgress,
): String {
  return if (highest.seasonNumber > 1) {
    stringResource(
      R.string.details_highest_watched_season,
      seasonLabelText(highest.seasonNumber),
      toPersianNumber(highest.episodeNumber),
    )
  } else {
    stringResource(
      R.string.details_highest_watched,
      toPersianNumber(highest.episodeNumber),
    )
  }
}

@Composable
private fun WatchlistStatusDialog(
  currentStatus: WatchlistStatus,
  onConfirm: (WatchlistStatus) -> Unit,
  onDismiss: () -> Unit,
) {
  var selected by remember(currentStatus) { mutableStateOf(currentStatus) }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surfaceContainer,
    title = {
      Text(
        text = stringResource(R.string.library_status_dialog_title),
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        WatchlistStatus.entries.forEach { status ->
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .selectable(
                  selected = selected == status,
                  onClick = { selected = status },
                  role = Role.RadioButton,
                )
                .minimumInteractiveComponentSize()
                .testTag("watchlist_status_option_${status.name.lowercase()}"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            RadioButton(
              selected = selected == status,
              onClick = { selected = status },
            )
            Text(
              text = stringResource(status.labelRes),
              style = MaterialTheme.typography.bodyLarge,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = { onConfirm(selected) },
        shape = RoundedCornerShape(100.dp),
        modifier =
          Modifier.minimumInteractiveComponentSize().testTag("watchlist_status_confirm"),
      ) {
        Text(text = stringResource(R.string.action_save))
      }
    },
    dismissButton = {
      TextButton(
        onClick = onDismiss,
        modifier = Modifier.minimumInteractiveComponentSize().testTag("watchlist_status_cancel"),
      ) {
        Text(text = stringResource(R.string.action_cancel))
      }
    },
  )
}

@Composable
private fun DownloadQualityDialog(
  choice: DownloadQualityChoice,
  onConfirm: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  var selected by remember(choice) { mutableStateOf(choice.selectedQuality) }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surfaceContainer,
    title = {
      Text(
        text = stringResource(R.string.details_download_quality_title),
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
          text =
            choice.episode.title.ifBlank {
              stringResource(
                R.string.episode_fallback_title,
                toPersianNumber(choice.episode.episodeNumber),
              )
            },
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        choice.qualities.forEach { quality ->
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .selectable(
                  selected = selected == quality,
                  onClick = { selected = quality },
                  role = Role.RadioButton,
                )
                .minimumInteractiveComponentSize()
                .testTag("download_quality_option_$quality"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            RadioButton(
              selected = selected == quality,
              onClick = { selected = quality },
            )
            Text(
              text = quality,
              style = MaterialTheme.typography.bodyLarge,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = { onConfirm(selected) },
        shape = RoundedCornerShape(100.dp),
        modifier =
          Modifier.minimumInteractiveComponentSize().testTag("download_quality_confirm"),
      ) {
        Text(text = stringResource(R.string.action_download))
      }
    },
    dismissButton = {
      TextButton(
        onClick = onDismiss,
        modifier = Modifier.minimumInteractiveComponentSize().testTag("download_quality_cancel"),
      ) {
        Text(text = stringResource(R.string.action_cancel))
      }
    },
  )
}

@Composable
private fun StreamFailedDialog(
  failed: StreamResolutionState.Failed,
  onRetry: () -> Unit,
  onOpenMapping: () -> Unit,
  onOpenAdFreeBrowser: () -> Unit,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surfaceContainer,
    title = {
      Text(
        text = stringResource(R.string.stream_error_title),
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = failed.message,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedButton(
          onClick = onOpenMapping,
          shape = RoundedCornerShape(100.dp),
          modifier =
            Modifier.fillMaxWidth()
              .minimumInteractiveComponentSize()
              .testTag("stream_open_mapping_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Edit,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(text = stringResource(R.string.stream_add_title_mapping))
        }
        OutlinedButton(
          onClick = onOpenAdFreeBrowser,
          shape = RoundedCornerShape(100.dp),
          modifier =
            Modifier.fillMaxWidth()
              .minimumInteractiveComponentSize()
              .testTag("stream_open_browser_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Language,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(text = stringResource(R.string.stream_open_adfree_browser))
        }
      }
    },
    confirmButton = {
      Button(
        onClick = onRetry,
        shape = RoundedCornerShape(100.dp),
        modifier = Modifier.minimumInteractiveComponentSize().testTag("stream_retry_button"),
      ) {
        Icon(
          imageVector = Icons.Rounded.Refresh,
          contentDescription = null,
          modifier = Modifier.size(16.dp),
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(text = stringResource(R.string.action_retry))
      }
    },
    dismissButton = {
      TextButton(
        onClick = onDismiss,
        modifier = Modifier.minimumInteractiveComponentSize().testTag("stream_dismiss_button"),
      ) {
        Text(text = stringResource(R.string.action_cancel))
      }
    },
  )
}

@Composable
private fun TitleMappingDialog(
  anime: Anime,
  onSave: (persianTitle: String, sourceQuery: String) -> Unit,
  onDismiss: () -> Unit,
) {
  var persianTitle by remember { mutableStateOf("") }
  var sourceQuery by remember {
    mutableStateOf(anime.englishTitle?.takeIf { it.isNotBlank() } ?: anime.romajiTitle)
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surfaceContainer,
    title = {
      Text(
        text = stringResource(R.string.mapping_dialog_title),
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
          value = sourceQuery,
          onValueChange = { sourceQuery = it },
          label = { Text(text = stringResource(R.string.mapping_query_label)) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("mapping_query_input"),
        )
        OutlinedTextField(
          value = persianTitle,
          onValueChange = { persianTitle = it },
          label = { Text(text = stringResource(R.string.mapping_persian_label)) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("mapping_persian_input"),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { onSave(persianTitle, sourceQuery) },
        // m-P5: save only when BOTH fields are filled in.
        enabled = sourceQuery.isNotBlank() && persianTitle.isNotBlank(),
        shape = RoundedCornerShape(100.dp),
        modifier = Modifier.minimumInteractiveComponentSize().testTag("mapping_save_button"),
      ) {
        Text(text = stringResource(R.string.action_save))
      }
    },
    dismissButton = {
      TextButton(
        onClick = onDismiss,
        modifier = Modifier.minimumInteractiveComponentSize().testTag("mapping_cancel_button"),
      ) {
        Text(text = stringResource(R.string.action_cancel))
      }
    },
  )
}

@Composable
private fun DetailsErrorView(
  message: String,
  onBackClick: () -> Unit,
  onRetry: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val mehrColors = LocalMehrColors.current
  Column(
    modifier = modifier.fillMaxSize().padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(24.dp),
  ) {
    IconButton(
      onClick = onBackClick,
      modifier = Modifier.minimumInteractiveComponentSize().testTag("details_error_back_button"),
    ) {
      Icon(
        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
        contentDescription = stringResource(R.string.cd_back),
        tint = MaterialTheme.colorScheme.onBackground,
      )
    }

    Surface(
      modifier = Modifier.fillMaxWidth(),
      shape = RoundedCornerShape(24.dp),
      color = mehrColors.glassSurface,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Text(
          text = stringResource(R.string.home_error_title),
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.error,
        )
        Text(
          text = message,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center,
        )
        Button(
          onClick = onRetry,
          shape = RoundedCornerShape(100.dp),
          modifier = Modifier.minimumInteractiveComponentSize().testTag("details_retry_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Refresh,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.size(6.dp))
          Text(text = stringResource(R.string.action_retry))
        }
      }
    }
  }
}

@Composable
private fun DetailsEpisodesEmptyCard() {
  val mehrColors = LocalMehrColors.current
  Surface(
    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    shape = RoundedCornerShape(20.dp),
    color = mehrColors.glassSurface,
    border = BorderStroke(1.dp, mehrColors.glassBorder.copy(alpha = 0.4f)),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(24.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Icon(
        imageVector = Icons.Outlined.MovieFilter,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(34.dp),
      )
      Text(
        text = stringResource(R.string.details_episodes_empty),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )
    }
  }
}
