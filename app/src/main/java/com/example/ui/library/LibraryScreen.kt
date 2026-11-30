@file:OptIn(androidx.compose.animation.ExperimentalSharedTransitionApi::class)

package com.example.ui.library

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.domain.model.Anime
import com.example.domain.model.ContinueWatchingProgress
import com.example.domain.model.WatchlistAnime
import com.example.ui.components.MehrLottieEmptyState
import com.example.ui.home.components.AnimePosterGridCard
import com.example.ui.home.components.HomeSectionHeader
import com.example.ui.home.components.PosterGridShimmerSkeleton
import com.example.ui.home.components.rememberPosterPlaceholderPainter
import com.example.ui.home.components.toPersianNumber
import com.example.ui.navigation.LibraryTab
import com.example.ui.theme.LocalMehrColors

@Composable
fun LibraryScreen(
  viewModel: LibraryViewModel,
  initialTab: LibraryTab = LibraryTab.WATCHLIST,
  onOpenAnimeDetails: (Int, String) -> Unit,
  onDiscoverAnimeClick: () -> Unit = {},
  sharedTransitionScope: SharedTransitionScope? = null,
  animatedVisibilityScope: AnimatedVisibilityScope? = null,
  modifier: Modifier = Modifier,
) {
  val watchlist by viewModel.watchlist.collectAsStateWithLifecycle()
  val historyItems by viewModel.continueWatching.collectAsStateWithLifecycle()
  val sortMode by viewModel.sortMode.collectAsStateWithLifecycle()
  // Both survive rotation: the tab (enum is saveable) and the pending removal,
  // which is keyed by anime id and resolved against the current list.
  var selectedTab by rememberSaveable(initialTab) { mutableStateOf(initialTab) }
  var pendingRemovalId by rememberSaveable { mutableStateOf<Int?>(null) }
  val pendingRemoval = watchlist?.firstOrNull { it.animeId == pendingRemovalId }

  LaunchedEffect(initialTab) {
    selectedTab = initialTab
  }

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    Column(
      modifier = Modifier.fillMaxSize().widthIn(max = 760.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      LibraryHeaderAndTabs(
        selectedTab = selectedTab,
        watchlistCount = watchlist?.size ?: 0,
        historyCount = historyItems?.size ?: 0,
        onSelectTab = { selectedTab = it },
      )

      LibrarySortRow(
        selectedMode = sortMode,
        onSelectMode = viewModel::setSortMode,
      )

      when (selectedTab) {
        LibraryTab.WATCHLIST -> {
          val list = watchlist
          if (list == null) {
            // First load: shimmer, not a false empty state.
            Box(
              modifier = Modifier.weight(1f).fillMaxWidth().padding(vertical = 24.dp),
              contentAlignment = Alignment.TopCenter,
            ) {
              PosterGridShimmerSkeleton(rows = 3)
            }
          } else if (list.isEmpty()) {
            Box(
              modifier = Modifier.weight(1f).fillMaxWidth().padding(vertical = 24.dp),
              contentAlignment = Alignment.Center,
            ) {
              MehrLottieEmptyState(
                title = stringResource(R.string.library_empty_title),
                subtitle = stringResource(R.string.empty_state_discover_message),
                ctaLabel = stringResource(R.string.empty_state_discover_cta),
                onCtaClick = onDiscoverAnimeClick,
                modifier = Modifier.fillMaxWidth().widthIn(max = 520.dp).testTag("library_empty_state"),
              )
            }
          } else {
            val chunkedRows = list.chunked(3)
            LazyColumn(
              modifier = Modifier.weight(1f).fillMaxWidth().testTag("library_grid"),
              contentPadding = PaddingValues(top = 4.dp, bottom = 28.dp),
              verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
              item(key = "library_hint") {
                Text(
                  text = stringResource(R.string.library_hint_long_press),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.padding(horizontal = 16.dp),
                )
              }

              items(
                items = chunkedRows,
                key = { row -> "lib_row_${row.first().animeId}_${row.sumOf { it.animeId }}" },
              ) { rowItems ->
                Row(
                  modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  rowItems.forEach { item ->
                    val sharedKey = "library_poster_${item.animeId}"
                    val anime = item.toAnimeCardModel()
                    AnimePosterGridCard(
                      anime = anime,
                      showEpisodeBadge = false,
                      sharedKey = sharedKey,
                      sharedTransitionScope = sharedTransitionScope,
                      animatedVisibilityScope = animatedVisibilityScope,
                      onClick = { onOpenAnimeDetails(item.animeId, sharedKey) },
                      onLongClick = { pendingRemovalId = item.animeId },
                      onRemoveClick = { pendingRemovalId = item.animeId },
                      modifier = Modifier.weight(1f),
                    )
                  }
                  repeat(3 - rowItems.size) {
                    Spacer(modifier = Modifier.weight(1f))
                  }
                }
              }
            }
          }
        }

        LibraryTab.HISTORY -> {
          val history = historyItems
          if (history == null) {
            // First load: shimmer, not a false empty state.
            Box(
              modifier = Modifier.weight(1f).fillMaxWidth().padding(vertical = 24.dp),
              contentAlignment = Alignment.TopCenter,
            ) {
              PosterGridShimmerSkeleton(rows = 3)
            }
          } else if (history.isEmpty()) {
            Box(
              modifier = Modifier.weight(1f).fillMaxWidth().padding(vertical = 24.dp),
              contentAlignment = Alignment.Center,
            ) {
              MehrLottieEmptyState(
                title = stringResource(R.string.library_history_empty_title),
                subtitle = stringResource(R.string.empty_state_discover_message),
                ctaLabel = stringResource(R.string.empty_state_discover_cta),
                onCtaClick = onDiscoverAnimeClick,
                modifier =
                  Modifier.fillMaxWidth().widthIn(max = 520.dp).testTag("library_history_empty_state"),
              )
            }
          } else {
            LazyColumn(
              modifier = Modifier.weight(1f).fillMaxWidth().testTag("library_history_list"),
              contentPadding = PaddingValues(top = 4.dp, bottom = 28.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              item(key = "history_actions_row") {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                  horizontalArrangement = Arrangement.End,
                ) {
                  TextButton(
                    onClick = viewModel::clearWatchHistory,
                    modifier =
                      Modifier.minimumInteractiveComponentSize().testTag("library_clear_history"),
                  ) {
                    Text(
                      text = stringResource(R.string.library_history_clear_all),
                      color = MaterialTheme.colorScheme.error,
                      style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    )
                  }
                }
              }

              items(items = history, key = { "hist_${it.animeId}" }) { progress ->
                val sharedKey = "history_poster_${progress.animeId}"
                LibraryHistoryCard(
                  progress = progress,
                  onClick = { onOpenAnimeDetails(progress.animeId, sharedKey) },
                  onRemove = { viewModel.removeFromHistory(progress.animeId) },
                )
              }
            }
          }
        }
      }
    }

    val removalTarget = pendingRemoval
    if (removalTarget != null) {
      AlertDialog(
        onDismissRequest = { pendingRemovalId = null },
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        title = {
          Text(
            text = stringResource(R.string.library_remove_dialog_title),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          )
        },
        text = {
          Text(
            text = stringResource(R.string.library_remove_dialog_msg, removalTarget.title),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        },
        confirmButton = {
          Button(
            onClick = {
              viewModel.removeFromWatchlist(removalTarget.animeId)
              pendingRemovalId = null
            },
            shape = RoundedCornerShape(100.dp),
            colors =
              ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.error,
                contentColor = MaterialTheme.colorScheme.onError,
              ),
            modifier = Modifier.minimumInteractiveComponentSize().testTag("library_confirm_remove"),
          ) {
            Text(text = stringResource(R.string.library_action_remove))
          }
        },
        dismissButton = {
          TextButton(
            onClick = { pendingRemovalId = null },
            modifier = Modifier.minimumInteractiveComponentSize().testTag("library_cancel_remove"),
          ) {
            Text(text = stringResource(R.string.action_cancel))
          }
        },
      )
    }
  }
}

@Composable
private fun LibraryHeaderAndTabs(
  selectedTab: LibraryTab,
  watchlistCount: Int,
  historyCount: Int,
  onSelectTab: (LibraryTab) -> Unit,
) {
  val mehrColors = LocalMehrColors.current
  val activeCount = if (selectedTab == LibraryTab.WATCHLIST) watchlistCount else historyCount

  Column(
    modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      HomeSectionHeader(
        title = stringResource(R.string.library_title),
        showSeeAll = false,
        modifier = Modifier.weight(1f),
      )
      Surface(
        shape = RoundedCornerShape(100.dp),
        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
      ) {
        Text(
          text = stringResource(R.string.library_count_label, toPersianNumber(activeCount)),
          style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.primary,
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
        )
      }
    }

    Surface(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
      shape = RoundedCornerShape(100.dp),
      color = mehrColors.glassSurface,
      border = BorderStroke(1.dp, mehrColors.glassBorder.copy(alpha = 0.42f)),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        val tabs =
          listOf(
            LibraryTab.WATCHLIST to stringResource(R.string.library_tab_watchlist),
            LibraryTab.HISTORY to stringResource(R.string.library_tab_history),
          )
        tabs.forEach { (tab, label) ->
          val selected = tab == selectedTab
          val bgColor by
            animateColorAsState(
              targetValue =
                if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.surface.copy(alpha = 0f),
              label = "lib_tab_bg_${tab.name}",
            )
          val textColor by
            animateColorAsState(
              targetValue =
                if (selected) MaterialTheme.colorScheme.onPrimary
                else MaterialTheme.colorScheme.onSurfaceVariant,
              label = "lib_tab_text_${tab.name}",
            )
          Box(
            modifier =
              Modifier.weight(1f)
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(100.dp))
                .background(bgColor)
                .clickable { onSelectTab(tab) }
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .testTag("library_tab_${tab.name.lowercase()}"),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = label,
              style =
                MaterialTheme.typography.labelLarge.copy(
                  fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
              color = textColor,
              maxLines = 1,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun LibrarySortRow(
  selectedMode: LibrarySortMode,
  onSelectMode: (LibrarySortMode) -> Unit,
  modifier: Modifier = Modifier,
) {
  val options =
    listOf(
      LibrarySortMode.RECENTLY_ADDED to stringResource(R.string.library_sort_recent),
      LibrarySortMode.TITLE to stringResource(R.string.library_sort_title),
    )
  Row(
    modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    options.forEach { (mode, label) ->
      val selected = mode == selectedMode
      Surface(
        modifier =
          Modifier.minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(100.dp))
            .clickable { onSelectMode(mode) }
            .testTag("library_sort_${mode.name.lowercase()}"),
        shape = RoundedCornerShape(100.dp),
        color =
          if (selected) MaterialTheme.colorScheme.primary
          else MaterialTheme.colorScheme.surfaceContainerLow,
        border =
          if (selected) null
          else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      ) {
        Box(
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = label,
            style =
              MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
              ),
            color =
              if (selected) MaterialTheme.colorScheme.onPrimary
              else MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
  }
}

@Composable
private fun LibraryHistoryCard(
  progress: ContinueWatchingProgress,
  onClick: () -> Unit,
  onRemove: () -> Unit,
) {
  val mehrColors = LocalMehrColors.current
  val cardShape = RoundedCornerShape(20.dp)
  val percent = (progress.progressFraction * 100).toInt().coerceIn(0, 100)

  Surface(
    modifier =
      Modifier.fillMaxWidth()
        .padding(horizontal = 16.dp)
        .clip(cardShape)
        .clickable(onClick = onClick)
        .testTag("history_card_${progress.animeId}"),
    shape = cardShape,
    color = mehrColors.glassSurface,
    border = BorderStroke(1.dp, mehrColors.glassBorder.copy(alpha = 0.42f)),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(12.dp),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier = Modifier.width(64.dp).aspectRatio(2f / 3f).clip(RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center,
      ) {
        val posterPlaceholder = rememberPosterPlaceholderPainter()
        AsyncImage(
          model = progress.coverImageUrl,
          contentDescription = progress.animeTitle,
          contentScale = ContentScale.Crop,
          placeholder = posterPlaceholder,
          error = posterPlaceholder,
          fallback = posterPlaceholder,
          modifier = Modifier.fillMaxSize(),
        )
        Surface(
          modifier = Modifier.size(30.dp),
          shape = CircleShape,
          color = MaterialTheme.colorScheme.primary.copy(alpha = 0.92f),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Rounded.PlayArrow,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onPrimary,
              modifier = Modifier.size(18.dp),
            )
          }
        }
      }

      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Text(
          text = progress.animeTitle,
          style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text =
            progress.episodeTitle.ifBlank {
              stringResource(
                R.string.continue_episode_label,
                toPersianNumber(progress.episodeNumber),
              )
            },
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.primary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        // 0% draws as 0% — a minimum width is only applied when there is
        // real progress to show.
        Box(
          modifier =
            Modifier.fillMaxWidth()
              .height(5.dp)
              .clip(RoundedCornerShape(100.dp))
              .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        ) {
          val progressFraction = progress.progressFraction.coerceIn(0f, 1f)
          val barModifier =
            if (progressFraction > 0f) {
              Modifier.fillMaxWidth(progressFraction).widthIn(min = 6.dp)
            } else {
              Modifier.fillMaxWidth(0f)
            }
          Box(
            modifier =
              barModifier
                .fillMaxHeight()
                .clip(RoundedCornerShape(100.dp))
                .background(MaterialTheme.colorScheme.primary)
          )
        }
        Text(
          text = stringResource(R.string.continue_watched_percent, toPersianNumber(percent)),
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      IconButton(
        onClick = onRemove,
        modifier =
          Modifier.minimumInteractiveComponentSize().testTag("history_remove_${progress.animeId}"),
      ) {
        Icon(
          imageVector = Icons.Outlined.Delete,
          contentDescription = stringResource(R.string.library_action_remove),
          tint = MaterialTheme.colorScheme.error,
        )
      }
    }
  }
}

// NOTE (m-H4, not fully fixable here): WatchlistAnime does not store
// seasonYear, season, nextAiringEpisode or accentColorHex, so library cards
// cannot carry them — they are only saved by the data layer when an anime is
// added to the watchlist. Until those fields are added to WatchlistAnime (and
// saved at toggle time), this mapping copies everything that exists.
private fun WatchlistAnime.toAnimeCardModel(): Anime =
  Anime(
    id = animeId,
    romajiTitle = romajiTitle,
    englishTitle = englishTitle,
    displayTitle = title,
    format = format,
    status = status,
    episodesCount = episodesCount,
    averageScore = averageScore,
    genres = genres,
    coverImageUrl = coverImageUrl,
    bannerImageUrl = bannerImageUrl,
  )
