@file:OptIn(androidx.compose.animation.ExperimentalSharedTransitionApi::class)

package com.example.ui.home

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.model.Anime
import com.example.domain.model.ContinueWatchingProgress
import com.example.ui.components.MehrLottieEmptyState
import com.example.ui.components.MehrLottieLoadingBadge
import com.example.ui.home.components.AmbientHomeTopBar
import com.example.ui.home.components.ContinueWatchingSection
import com.example.ui.home.components.GenreChipsShimmerSkeleton
import com.example.ui.home.components.GyroscopeParallaxHero
import com.example.ui.home.components.HeroShimmerSkeleton
import com.example.ui.home.components.HomeGenreChipsRow
import com.example.ui.home.components.PosterCarouselShimmerSkeleton
import com.example.ui.home.components.animePosterCarouselSection
import com.example.ui.home.components.rememberGyroscopeParallaxOffset
import com.example.ui.home.components.rememberPosterDominantColor
import com.example.ui.navigation.SearchPreset
import com.example.ui.theme.LocalMehrColors

@Composable
fun HomeScreen(
  viewModel: HomeViewModel,
  onNavigateToSearch: (SearchPreset, String, String) -> Unit,
  onNavigateToHistory: () -> Unit,
  onNavigateToSettings: () -> Unit,
  onOpenAnimeDetails: (Anime, String) -> Unit,
  onPlayAnime: (Anime, String) -> Unit,
  onResumeWatching: (ContinueWatchingProgress) -> Unit = {},
  sharedTransitionScope: SharedTransitionScope? = null,
  animatedVisibilityScope: AnimatedVisibilityScope? = null,
  modifier: Modifier = Modifier,
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val trendingTitle = stringResource(R.string.section_trending)
  val latestTitle = stringResource(R.string.section_latest_episodes)
  val topRatedTitle = stringResource(R.string.section_top_rated)
  val weeklyReleaseTitle = stringResource(R.string.section_weekly_release)
  val airingTitle = stringResource(R.string.section_airing)
  val completedTitle = stringResource(R.string.section_completed)
  val genreResultsPrefix = stringResource(R.string.genre_results_prefix)
  val selectedGenreLabel = stringResource(uiState.selectedGenre.labelRes)

  val listState = rememberLazyListState()
  val scrollFraction by remember {
    derivedStateOf {
      val firstIdx = listState.firstVisibleItemIndex
      val offset = listState.firstVisibleItemScrollOffset
      when {
        firstIdx > 0 -> 1f
        else -> (offset / 320f).coerceIn(0f, 1f)
      }
    }
  }

  val activeHero = uiState.activeHeroAnime
  val paletteDominantColor =
    rememberPosterDominantColor(
      imageUrl = activeHero?.coverImageUrl ?: activeHero?.bannerImageUrl,
      fallbackHex = uiState.activeAmbientColorHex,
    )
  val parallaxOffset = rememberGyroscopeParallaxOffset()

  Column(modifier = modifier.fillMaxSize()) {
    AmbientHomeTopBar(
      ambientColorHex = uiState.activeAmbientColorHex,
      dominantColor = paletteDominantColor,
      scrollFraction = scrollFraction,
      onSearchClick = { onNavigateToSearch(SearchPreset.TRENDING, "", "") },
      onHistoryClick = onNavigateToHistory,
      onSettingsClick = onNavigateToSettings,
    )

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
      LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxWidth().widthIn(max = 760.dp).testTag("home_feed_list"),
        contentPadding = PaddingValues(top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
      ) {
        when {
          uiState.isInitialLoading && uiState.heroItems.isEmpty() -> {
            item(key = "skeleton_lottie") { MehrLottieLoadingBadge() }
            item(key = "skeleton_hero") { HeroShimmerSkeleton() }
            item(key = "skeleton_chips") { GenreChipsShimmerSkeleton() }
            item(key = "skeleton_carousel_1") { PosterCarouselShimmerSkeleton() }
            item(key = "skeleton_carousel_2") { PosterCarouselShimmerSkeleton() }
          }

          uiState.errorMessage != null && uiState.heroItems.isEmpty() -> {
            if (uiState.continueWatching.isNotEmpty()) {
              item(key = "continue_watching_offline") {
                ContinueWatchingSection(
                  items = uiState.continueWatching,
                  onContinueClick = onResumeWatching,
                  onSeeAllClick = onNavigateToHistory,
                  parallaxOffset = parallaxOffset,
                )
              }
            }
            item(key = "home_error_state") {
              HomeErrorCard(
                message = uiState.errorMessage.orEmpty(),
                onRetry = { viewModel.loadHomeFeeds(forceRefresh = true) },
              )
            }
          }

          else -> {
            item(key = "hero_carousel") {
              GyroscopeParallaxHero(
                items = uiState.heroItems,
                watchlistIds = uiState.watchlistIds,
                onActivePageChanged = viewModel::onHeroPageChanged,
                onAnimeClick = onOpenAnimeDetails,
                onPlayClick = onPlayAnime,
                onToggleWatchlist = viewModel::toggleWatchlist,
                sharedTransitionScope = sharedTransitionScope,
                animatedVisibilityScope = animatedVisibilityScope,
              )
            }

            item(key = "genre_chips") {
              HomeGenreChipsRow(
                genres = AnimeGenreOption.defaultGenres,
                selectedGenre = uiState.selectedGenre,
                onSelectGenre = viewModel::selectGenre,
              )
            }

            if (uiState.continueWatching.isNotEmpty()) {
              item(key = "continue_watching") {
                ContinueWatchingSection(
                  items = uiState.continueWatching,
                  onContinueClick = onResumeWatching,
                  onSeeAllClick = onNavigateToHistory,
                  parallaxOffset = parallaxOffset,
                )
              }
            }

            if (uiState.selectedGenre.aniListGenre != null) {
              when {
                uiState.isGenreLoading -> {
                  item(key = "genre_lottie") { MehrLottieLoadingBadge() }
                  item(key = "genre_loading_shimmer") { PosterCarouselShimmerSkeleton() }
                }

                uiState.errorMessage != null && uiState.genreFilteredItems.isEmpty() -> {
                  item(key = "genre_error") {
                    HomeErrorCard(
                      message = uiState.errorMessage.orEmpty(),
                      onRetry = { viewModel.selectGenre(uiState.selectedGenre) },
                    )
                  }
                }

                uiState.genreFilteredItems.isEmpty() -> {
                  item(key = "genre_empty") {
                    MehrLottieEmptyState(
                      title = stringResource(R.string.home_empty_title),
                      subtitle = stringResource(R.string.home_empty_message),
                      ctaLabel = stringResource(R.string.genre_all),
                      onCtaClick = { viewModel.selectGenre(AnimeGenreOption.defaultGenres.first()) },
                    )
                  }
                }

                else -> {
                  animePosterCarouselSection(
                    sectionKey = "genre_${uiState.selectedGenre.aniListGenre}",
                    title = "$genreResultsPrefix $selectedGenreLabel",
                    items = uiState.genreFilteredItems,
                    maxItems = 18,
                    showEpisodeBadge = false,
                    parallaxOffset = parallaxOffset,
                    sharedTransitionScope = sharedTransitionScope,
                    animatedVisibilityScope = animatedVisibilityScope,
                    onSeeAllClick = {
                      onNavigateToSearch(
                        SearchPreset.GENRE,
                        uiState.selectedGenre.aniListGenre.orEmpty(),
                        selectedGenreLabel,
                      )
                    },
                    onAnimeClick = onOpenAnimeDetails,
                  )
                }
              }
            } else {
              animePosterCarouselSection(
                sectionKey = "trending",
                title = trendingTitle,
                items = uiState.trendingItems,
                maxItems = 14,
                showEpisodeBadge = false,
                parallaxOffset = parallaxOffset,
                sharedTransitionScope = sharedTransitionScope,
                animatedVisibilityScope = animatedVisibilityScope,
                onSeeAllClick = { onNavigateToSearch(SearchPreset.TRENDING, "", "") },
                onAnimeClick = onOpenAnimeDetails,
              )

              animePosterCarouselSection(
                sectionKey = "latest",
                title = latestTitle,
                items = uiState.latestItems,
                maxItems = 14,
                showEpisodeBadge = true,
                parallaxOffset = parallaxOffset,
                sharedTransitionScope = sharedTransitionScope,
                animatedVisibilityScope = animatedVisibilityScope,
                onSeeAllClick = { onNavigateToSearch(SearchPreset.LATEST, "", "") },
                onAnimeClick = onOpenAnimeDetails,
              )

              animePosterCarouselSection(
                sectionKey = "top_rated",
                title = topRatedTitle,
                items = uiState.topRatedItems,
                maxItems = 14,
                showEpisodeBadge = false,
                parallaxOffset = parallaxOffset,
                sharedTransitionScope = sharedTransitionScope,
                animatedVisibilityScope = animatedVisibilityScope,
                onSeeAllClick = { onNavigateToSearch(SearchPreset.TOP_RATED, "", "") },
                onAnimeClick = onOpenAnimeDetails,
              )

              animePosterCarouselSection(
                sectionKey = "weekly_release",
                title = weeklyReleaseTitle,
                items = uiState.weeklyReleaseItems,
                maxItems = 14,
                showEpisodeBadge = true,
                parallaxOffset = parallaxOffset,
                sharedTransitionScope = sharedTransitionScope,
                animatedVisibilityScope = animatedVisibilityScope,
                onSeeAllClick = { onNavigateToSearch(SearchPreset.WEEKLY_RELEASE, "", "") },
                onAnimeClick = onOpenAnimeDetails,
              )

              animePosterCarouselSection(
                sectionKey = "airing",
                title = airingTitle,
                items = uiState.airingItems,
                maxItems = 14,
                showEpisodeBadge = true,
                parallaxOffset = parallaxOffset,
                sharedTransitionScope = sharedTransitionScope,
                animatedVisibilityScope = animatedVisibilityScope,
                onSeeAllClick = { onNavigateToSearch(SearchPreset.AIRING, "", "") },
                onAnimeClick = onOpenAnimeDetails,
              )

              animePosterCarouselSection(
                sectionKey = "completed",
                title = completedTitle,
                items = uiState.completedItems,
                maxItems = 14,
                showEpisodeBadge = false,
                parallaxOffset = parallaxOffset,
                sharedTransitionScope = sharedTransitionScope,
                animatedVisibilityScope = animatedVisibilityScope,
                onSeeAllClick = { onNavigateToSearch(SearchPreset.COMPLETED, "", "") },
                onAnimeClick = onOpenAnimeDetails,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun HomeErrorCard(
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
        modifier = Modifier.minimumInteractiveComponentSize().testTag("home_retry_button"),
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
