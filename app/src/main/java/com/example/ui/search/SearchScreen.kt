@file:OptIn(
  androidx.compose.animation.ExperimentalSharedTransitionApi::class,
  androidx.compose.material3.ExperimentalMaterial3Api::class,
)

package com.example.ui.search

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.domain.model.Anime
import com.example.ui.components.MehrLottieEmptyState
import com.example.ui.components.MehrLottieLoadingBadge
import com.example.ui.home.components.AnimePosterGridCard
import com.example.ui.home.components.HomeSectionHeader
import com.example.ui.home.components.PosterGridShimmerSkeleton
import com.example.ui.home.components.diagonalGlassShimmer
import com.example.ui.home.components.formatScorePersian
import com.example.ui.home.components.liquidMorphPoster
import com.example.ui.home.components.rememberGyroscopeParallaxOffset
import com.example.ui.home.components.rememberPosterPlaceholderPainter
import com.example.ui.home.components.toPersianNumber
import com.example.ui.search.components.GlassSearchTopBar
import com.example.ui.search.components.SearchAdvancedFiltersPanel
import com.example.ui.search.components.SearchFilterChipsRow
import com.example.ui.theme.LocalMehrColors
import kotlinx.coroutines.flow.distinctUntilChanged

@Composable
fun SearchScreen(
  viewModel: SearchViewModel,
  onBackClick: () -> Unit,
  onOpenAnimeDetails: (Anime, String) -> Unit,
  sharedTransitionScope: SharedTransitionScope? = null,
  animatedVisibilityScope: AnimatedVisibilityScope? = null,
  modifier: Modifier = Modifier,
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()

  Column(modifier = modifier.fillMaxSize()) {
    GlassSearchTopBar(
      query = uiState.query,
      viewMode = uiState.viewMode,
      onQueryChange = viewModel::onQueryChange,
      onClearClick = viewModel::clearQuery,
      onBackClick = onBackClick,
      onToggleViewMode = viewModel::toggleViewMode,
      activeFilterCount = uiState.activeAdvancedFilterCount,
      isFiltersExpanded = uiState.isAdvancedFiltersExpanded,
      onToggleFilters = viewModel::toggleAdvancedFilters,
    )

    SearchFilterChipsRow(
      selectedFilter = uiState.selectedFilter,
      onSelectFilter = viewModel::selectFilter,
      modifier = Modifier.padding(bottom = 8.dp),
    )

    SearchAdvancedFiltersPanel(
      visible = uiState.isAdvancedFiltersExpanded,
      selectedFormat = uiState.selectedFormat,
      selectedStatus = uiState.selectedStatus,
      selectedYear = uiState.selectedYear,
      onSelectFormat = viewModel::selectFormat,
      onSelectStatus = viewModel::selectStatus,
      onSelectYear = viewModel::selectYear,
      onResetFilters = viewModel::resetAdvancedFilters,
      modifier = Modifier.padding(bottom = 8.dp),
    )

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
      val headerTitle =
        if (uiState.query.isBlank()) {
          when (uiState.activePreset) {
            com.example.ui.navigation.SearchPreset.LATEST ->
              stringResource(R.string.search_preset_latest)
            com.example.ui.navigation.SearchPreset.TOP_RATED ->
              stringResource(R.string.search_preset_top_rated)
            com.example.ui.navigation.SearchPreset.WEEKLY_RELEASE ->
              stringResource(R.string.search_preset_weekly)
            com.example.ui.navigation.SearchPreset.AIRING ->
              stringResource(R.string.search_preset_airing)
            com.example.ui.navigation.SearchPreset.COMPLETED ->
              stringResource(R.string.search_preset_completed)
            com.example.ui.navigation.SearchPreset.GENRE ->
              stringResource(
                R.string.search_preset_genre,
                uiState.activeGenreLabel.ifBlank { uiState.activeGenre },
              )
            com.example.ui.navigation.SearchPreset.TRENDING ->
              stringResource(R.string.search_trending_suggestion_title)
          }
        } else {
          stringResource(R.string.search_results_count, toPersianNumber(uiState.results.size))
        }

      val listState = rememberLazyListState()
      val parallaxOffset = rememberGyroscopeParallaxOffset()

      // The scroll watcher is keyed only on listState: keying it on result
      // size / paging flags restarted it on every page load. Live state is
      // read from the ViewModel inside the collector instead of a stale
      // composition capture.
      LaunchedEffect(listState) {
        snapshotFlow {
          val layoutInfo = listState.layoutInfo
          val totalItems = layoutInfo.totalItemsCount
          val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
          lastVisible to totalItems
        }
          .distinctUntilChanged()
          .collect { (lastVisible, totalItems) ->
            val state = viewModel.uiState.value
            if (
              totalItems > 0 &&
                lastVisible >= totalItems - 3 &&
                state.hasNextPage &&
                !state.isLoading &&
                !state.isLoadingMore
            ) {
              viewModel.loadNextPage()
            }
          }
      }

      // Scroll back to the top when the user commits a filter/preset change.
      LaunchedEffect(
        uiState.selectedFilter,
        uiState.selectedFormat,
        uiState.selectedStatus,
        uiState.selectedYear,
        uiState.activePreset,
      ) {
        listState.scrollToItem(0)
      }

      PullToRefreshBox(
        isRefreshing = uiState.isLoading && uiState.results.isNotEmpty(),
        onRefresh = viewModel::retry,
        modifier = Modifier.fillMaxSize(),
      ) {
        LazyColumn(
          state = listState,
          modifier = Modifier.fillMaxWidth().widthIn(max = 760.dp).testTag("search_results_list"),
          contentPadding = PaddingValues(top = 4.dp, bottom = 28.dp),
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          when {
            uiState.isLoading && uiState.results.isEmpty() -> {
              item(key = "search_lottie_loading") { MehrLottieLoadingBadge() }
              item(key = "search_shimmer_1") { PosterGridShimmerSkeleton(rows = 3) }
            }

            uiState.errorMessage != null && uiState.results.isEmpty() -> {
              item(key = "search_error") {
                SearchErrorCard(
                  message = uiState.errorMessage.orEmpty(),
                  onRetry = viewModel::retry,
                )
              }
            }

            uiState.results.isEmpty() -> {
              item(key = "search_empty") {
                // The preset itself (e.g. a genre) cannot be cleared from here:
                // resetting the chips would still show the same empty preset,
                // so for a genre preset the honest action is to go back.
                val isGenrePreset =
                  uiState.activePreset == com.example.ui.navigation.SearchPreset.GENRE
                MehrLottieEmptyState(
                  title = stringResource(R.string.search_empty_title),
                  subtitle = stringResource(R.string.search_empty_subtitle),
                  ctaLabel =
                    stringResource(
                      if (isGenrePreset) R.string.cd_back
                      else R.string.search_filter_reset
                    ),
                  onCtaClick = {
                    if (isGenrePreset) {
                      onBackClick()
                    } else {
                      viewModel.clearQuery()
                      viewModel.selectFilter(SearchFilterChip.ALL)
                      viewModel.resetAdvancedFilters()
                    }
                  },
                )
              }
            }

            else -> {
              // A failed refresh keeps the previous results: surface the error
              // as a compact inline row instead of wiping the list.
              if (uiState.errorMessage != null) {
                item(key = "search_inline_error") {
                  SearchInlineErrorRow(
                    message = uiState.errorMessage.orEmpty(),
                    onRetry = viewModel::retry,
                  )
                }
              }
              item(key = "search_results_header") {
                HomeSectionHeader(
                  title = headerTitle,
                  showSeeAll = false,
                )
              }

              if (uiState.viewMode == SearchViewMode.GRID) {
                val rows = uiState.results.chunked(3)
                itemsIndexed(
                  items = rows,
                  key = { _, row -> "search_grid_${row.first().id}_${row.sumOf { it.id }}" },
                ) { _, rowItems ->
                  Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                  ) {
                    rowItems.forEach { anime ->
                      val sharedKey = "search_grid_poster_${anime.id}"
                      AnimePosterGridCard(
                        anime = anime,
                        showEpisodeBadge = false,
                        sharedKey = sharedKey,
                        sharedTransitionScope = sharedTransitionScope,
                        animatedVisibilityScope = animatedVisibilityScope,
                        parallaxOffset = parallaxOffset,
                        onClick = { onOpenAnimeDetails(anime, sharedKey) },
                        modifier = Modifier.weight(1f),
                      )
                    }
                    repeat(3 - rowItems.size) {
                      Spacer(modifier = Modifier.weight(1f))
                    }
                  }
                }
              } else {
                itemsIndexed(
                  items = uiState.results,
                  key = { index, anime -> "search_list_${index}_${anime.id}" },
                ) { _, anime ->
                  val sharedKey = "search_list_poster_${anime.id}"
                  SearchAnimeListCard(
                    anime = anime,
                    sharedKey = sharedKey,
                    sharedTransitionScope = sharedTransitionScope,
                    animatedVisibilityScope = animatedVisibilityScope,
                    onClick = { onOpenAnimeDetails(anime, sharedKey) },
                  )
                }
              }

              if (uiState.isLoadingMore) {
                item(key = "search_loading_more") {
                  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    MehrLottieLoadingBadge()
                    Box(
                      modifier =
                        Modifier.fillMaxWidth()
                          .padding(horizontal = 16.dp)
                          .height(72.dp)
                          .clip(RoundedCornerShape(16.dp))
                          .diagonalGlassShimmer()
                    )
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun SearchInlineErrorRow(
  message: String,
  onRetry: () -> Unit,
) {
  val mehrColors = LocalMehrColors.current
  Surface(
    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    shape = RoundedCornerShape(16.dp),
    color = mehrColors.glassSurface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = message,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f).padding(end = 8.dp),
      )
      TextButton(
        onClick = onRetry,
        modifier = Modifier.minimumInteractiveComponentSize().testTag("search_inline_retry"),
      ) {
        Text(
          text = stringResource(R.string.action_retry),
          style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.error,
        )
      }
    }
  }
}

@Composable
private fun SearchAnimeListCard(
  anime: Anime,
  sharedKey: String,
  sharedTransitionScope: SharedTransitionScope?,
  animatedVisibilityScope: AnimatedVisibilityScope?,
  onClick: () -> Unit,
) {
  val mehrColors = LocalMehrColors.current
  val cardShape = RoundedCornerShape(20.dp)
  val posterPlaceholder = rememberPosterPlaceholderPainter()

  Surface(
    modifier =
      Modifier.fillMaxWidth()
        .padding(horizontal = 16.dp)
        .height(132.dp)
        .minimumInteractiveComponentSize()
        .clip(cardShape)
        .clickable(onClick = onClick)
        .testTag("search_list_card_${anime.id}"),
    shape = cardShape,
    color = mehrColors.glassSurface,
    border = BorderStroke(1.dp, mehrColors.glassBorder.copy(alpha = 0.4f)),
  ) {
    Row(
      modifier = Modifier.fillMaxSize().padding(10.dp),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      AsyncImage(
        model = anime.coverImageUrl,
        contentDescription = anime.displayTitle,
        contentScale = ContentScale.Crop,
        placeholder = posterPlaceholder,
        error = posterPlaceholder,
        fallback = posterPlaceholder,
        modifier =
          Modifier.fillMaxHeight()
            .aspectRatio(2f / 3f, matchHeightConstraintsFirst = true)
            .liquidMorphPoster(
              sharedKey = sharedKey,
              sharedTransitionScope = sharedTransitionScope,
              animatedVisibilityScope = animatedVisibilityScope,
            )
            .clip(RoundedCornerShape(14.dp)),
      )

      Column(
        modifier = Modifier.weight(1f).fillMaxHeight(),
        verticalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text(
            text = anime.displayTitle,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
          val episodeUnit = stringResource(R.string.episode_prefix)
          val formatLabel = stringResource(anime.format.labelRes)
          val meta =
            buildList {
              add(formatLabel)
              anime.seasonYear?.let { add(toPersianNumber(it)) }
              anime.episodesCount?.let { add("${toPersianNumber(it)} $episodeUnit") }
            }.joinToString(" • ")
          Text(
            text = meta,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = anime.genres.take(2).joinToString("، "),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
          )

          anime.averageScore?.let { score ->
            Surface(
              shape = RoundedCornerShape(100.dp),
              color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Star,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(12.dp),
                )
                Text(
                  text = formatScorePersian(score),
                  style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                  color = MaterialTheme.colorScheme.primary,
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
private fun SearchErrorCard(
  message: String,
  onRetry: () -> Unit,
) {
  val mehrColors = LocalMehrColors.current
  Surface(
    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    shape = RoundedCornerShape(24.dp),
    color = mehrColors.glassSurface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(22.dp),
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
        modifier = Modifier.minimumInteractiveComponentSize().testTag("search_retry_button"),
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
