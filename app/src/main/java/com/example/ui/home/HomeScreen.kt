@file:OptIn(
  androidx.compose.animation.ExperimentalSharedTransitionApi::class,
  androidx.compose.material3.ExperimentalMaterial3Api::class,
)

package com.example.ui.home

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
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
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

  // 1.0.2 — freshness: the ViewModel only loads in init / pull-to-refresh,
  // so returning to home (e.g. back from details) would otherwise keep a
  // stale list. Every ON_RESUME refetches the feeds (the data layer always
  // re-fetches home feeds, including the weekly schedule, on load); the
  // ViewModel skips the first resume, which fires while the init load runs.
  val lifecycleOwner = LocalLifecycleOwner.current
  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) viewModel.refreshOnReturn()
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  // 1.0.2 — lists exactly per sources: an item is hidden only when its
  // playability probe explicitly answered `false`. Items whose probe has
  // not run yet (or failed) stay visible, so the feed never blanks while
  // probes are in flight. Probes themselves are started lazily, when an
  // item is composed (see animePosterCarouselSection / GyroscopeParallaxHero).
  val playability = uiState.playability
  fun List<Anime>.onlyPlayable(): List<Anime> = filter { playability[it.id] != false }
  val heroItems = uiState.heroItems.onlyPlayable()
  val trendingItems = uiState.trendingItems.onlyPlayable()
  val latestItems = uiState.latestItems.onlyPlayable()
  val topRatedItems = uiState.topRatedItems.onlyPlayable()
  val weeklyReleaseItems = uiState.weeklyReleaseItems.onlyPlayable()
  val airingItems = uiState.airingItems.onlyPlayable()
  val completedItems = uiState.completedItems.onlyPlayable()
  val genreFilteredItems = uiState.genreFilteredItems.onlyPlayable()

  val listState = rememberLazyListState()
  val density = LocalDensity.current
  // Measured hero height: the top bar fades out over exactly one hero height
  // instead of a hardcoded pixel constant (the hero card itself is 238dp).
  var heroHeightPx by remember { mutableIntStateOf(0) }
  val heroHeightFallbackPx = with(density) { 238.dp.toPx() }
  val scrollFraction by remember {
    derivedStateOf {
      val firstIdx = listState.firstVisibleItemIndex
      val offset = listState.firstVisibleItemScrollOffset
      val heroHeight = heroHeightPx.takeIf { it > 0 }?.toFloat() ?: heroHeightFallbackPx
      when {
        firstIdx > 0 -> 1f
        else -> (offset / heroHeight).coerceIn(0f, 1f)
      }
    }
  }

  // The ambient colour follows the hero actually shown (after playability
  // filtering), with the active index clamped to the filtered list.
  val activeHero =
    heroItems.getOrNull(uiState.activeHeroIndex.coerceIn(0, (heroItems.size - 1).coerceAtLeast(0)))
      ?: heroItems.firstOrNull()
  val paletteDominantColor =
    rememberPosterDominantColor(
      // The hero shows the banner image as its backdrop, so the ambient colour
      // is extracted from the same URL (banner when present, else cover).
      imageUrl = activeHero?.bannerImageUrl ?: activeHero?.coverImageUrl,
      fallbackHex = activeHero?.accentColorHex,
    )
  val parallaxOffset = rememberGyroscopeParallaxOffset()

  Column(modifier = modifier.fillMaxSize()) {
    AmbientHomeTopBar(
      ambientColorHex = activeHero?.accentColorHex,
      dominantColor = paletteDominantColor,
      scrollFraction = scrollFraction,
      onSearchClick = { onNavigateToSearch(SearchPreset.TRENDING, "", "") },
      onSettingsClick = onNavigateToSettings,
    )

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
      PullToRefreshBox(
        isRefreshing = uiState.isInitialLoading && heroItems.isNotEmpty(),
        onRefresh = { viewModel.loadHomeFeeds(forceRefresh = true) },
        modifier = Modifier.fillMaxSize(),
      ) {
        LazyColumn(
          state = listState,
          modifier = Modifier.fillMaxWidth().widthIn(max = 760.dp).testTag("home_feed_list"),
          contentPadding = PaddingValues(top = 8.dp, bottom = 28.dp),
          verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
          when {
            uiState.isInitialLoading && heroItems.isEmpty() -> {
              item(key = "skeleton_lottie") { MehrLottieLoadingBadge() }
              item(key = "skeleton_hero") { HeroShimmerSkeleton() }
              item(key = "skeleton_chips") { GenreChipsShimmerSkeleton() }
              item(key = "skeleton_carousel_1") { PosterCarouselShimmerSkeleton() }
              item(key = "skeleton_carousel_2") { PosterCarouselShimmerSkeleton() }
            }

            uiState.feedErrorMessage != null && heroItems.isEmpty() -> {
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
                  message = uiState.feedErrorMessage.orEmpty(),
                  onRetry = { viewModel.loadHomeFeeds(forceRefresh = true) },
                )
              }
            }

            else -> {
              item(key = "hero_carousel") {
                GyroscopeParallaxHero(
                  items = heroItems,
                  watchlistIds = uiState.watchlistIds,
                  onActivePageChanged = viewModel::onHeroPageChanged,
                  onAnimeClick = onOpenAnimeDetails,
                  onPlayClick = onPlayAnime,
                  onToggleWatchlist = viewModel::toggleWatchlist,
                  onItemVisible = viewModel::probePlayability,
                  sharedTransitionScope = sharedTransitionScope,
                  animatedVisibilityScope = animatedVisibilityScope,
                  parallaxOffset = parallaxOffset,
                  modifier = Modifier.onSizeChanged { heroHeightPx = it.height },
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

                  uiState.genreErrorMessage != null && genreFilteredItems.isEmpty() -> {
                    item(key = "genre_error") {
                      HomeErrorCard(
                        message = uiState.genreErrorMessage.orEmpty(),
                        onRetry = {
                          viewModel.selectGenre(uiState.selectedGenre, forceRefresh = true)
                        },
                      )
                    }
                  }

                  genreFilteredItems.isEmpty() -> {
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
                      items = genreFilteredItems,
                      maxItems = 18,
                      showEpisodeBadge = false,
                      parallaxOffset = parallaxOffset,
                      sharedTransitionScope = sharedTransitionScope,
                      animatedVisibilityScope = animatedVisibilityScope,
                      onItemVisible = viewModel::probePlayability,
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
                  items = trendingItems,
                  maxItems = 14,
                  showEpisodeBadge = false,
                  parallaxOffset = parallaxOffset,
                  sharedTransitionScope = sharedTransitionScope,
                  animatedVisibilityScope = animatedVisibilityScope,
                  onItemVisible = viewModel::probePlayability,
                  onSeeAllClick = { onNavigateToSearch(SearchPreset.TRENDING, "", "") },
                  onAnimeClick = onOpenAnimeDetails,
                )

                if ("trending" in uiState.failedSections && trendingItems.isEmpty()) {
                  item(key = "trending_retry") {
                    HomeSectionRetryRow(
                      title = trendingTitle,
                      onRetry = { viewModel.loadHomeFeeds(forceRefresh = true) },
                    )
                  }
                }

                animePosterCarouselSection(
                  sectionKey = "latest",
                  title = latestTitle,
                  items = latestItems,
                  maxItems = 14,
                  showEpisodeBadge = true,
                  parallaxOffset = parallaxOffset,
                  sharedTransitionScope = sharedTransitionScope,
                  animatedVisibilityScope = animatedVisibilityScope,
                  onItemVisible = viewModel::probePlayability,
                  onSeeAllClick = { onNavigateToSearch(SearchPreset.LATEST, "", "") },
                  onAnimeClick = onOpenAnimeDetails,
                )

                if ("latest" in uiState.failedSections && latestItems.isEmpty()) {
                  item(key = "latest_retry") {
                    HomeSectionRetryRow(
                      title = latestTitle,
                      onRetry = { viewModel.loadHomeFeeds(forceRefresh = true) },
                    )
                  }
                }

                animePosterCarouselSection(
                  sectionKey = "top_rated",
                  title = topRatedTitle,
                  items = topRatedItems,
                  maxItems = 14,
                  showEpisodeBadge = false,
                  parallaxOffset = parallaxOffset,
                  sharedTransitionScope = sharedTransitionScope,
                  animatedVisibilityScope = animatedVisibilityScope,
                  onItemVisible = viewModel::probePlayability,
                  onSeeAllClick = { onNavigateToSearch(SearchPreset.TOP_RATED, "", "") },
                  onAnimeClick = onOpenAnimeDetails,
                )

                if ("top_rated" in uiState.failedSections && topRatedItems.isEmpty()) {
                  item(key = "top_rated_retry") {
                    HomeSectionRetryRow(
                      title = topRatedTitle,
                      onRetry = { viewModel.loadHomeFeeds(forceRefresh = true) },
                    )
                  }
                }

                animePosterCarouselSection(
                  sectionKey = "weekly_release",
                  title = weeklyReleaseTitle,
                  items = weeklyReleaseItems,
                  maxItems = 14,
                  showEpisodeBadge = true,
                  parallaxOffset = parallaxOffset,
                  sharedTransitionScope = sharedTransitionScope,
                  animatedVisibilityScope = animatedVisibilityScope,
                  onItemVisible = viewModel::probePlayability,
                  onSeeAllClick = { onNavigateToSearch(SearchPreset.WEEKLY_RELEASE, "", "") },
                  onAnimeClick = onOpenAnimeDetails,
                )

                if ("weekly_release" in uiState.failedSections && weeklyReleaseItems.isEmpty()) {
                  item(key = "weekly_release_retry") {
                    HomeSectionRetryRow(
                      title = weeklyReleaseTitle,
                      onRetry = { viewModel.loadHomeFeeds(forceRefresh = true) },
                    )
                  }
                }

                animePosterCarouselSection(
                  sectionKey = "airing",
                  title = airingTitle,
                  items = airingItems,
                  maxItems = 14,
                  showEpisodeBadge = true,
                  parallaxOffset = parallaxOffset,
                  sharedTransitionScope = sharedTransitionScope,
                  animatedVisibilityScope = animatedVisibilityScope,
                  onItemVisible = viewModel::probePlayability,
                  onSeeAllClick = { onNavigateToSearch(SearchPreset.AIRING, "", "") },
                  onAnimeClick = onOpenAnimeDetails,
                )

                if ("airing" in uiState.failedSections && airingItems.isEmpty()) {
                  item(key = "airing_retry") {
                    HomeSectionRetryRow(
                      title = airingTitle,
                      onRetry = { viewModel.loadHomeFeeds(forceRefresh = true) },
                    )
                  }
                }

                animePosterCarouselSection(
                  sectionKey = "completed",
                  title = completedTitle,
                  items = completedItems,
                  maxItems = 14,
                  showEpisodeBadge = false,
                  parallaxOffset = parallaxOffset,
                  sharedTransitionScope = sharedTransitionScope,
                  animatedVisibilityScope = animatedVisibilityScope,
                  onItemVisible = viewModel::probePlayability,
                  onSeeAllClick = { onNavigateToSearch(SearchPreset.COMPLETED, "", "") },
                  onAnimeClick = onOpenAnimeDetails,
                )

                if ("completed" in uiState.failedSections && completedItems.isEmpty()) {
                  item(key = "completed_retry") {
                    HomeSectionRetryRow(
                      title = completedTitle,
                      onRetry = { viewModel.loadHomeFeeds(forceRefresh = true) },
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

/**
 * Compact retry row for one home section whose feed failed while other
 * sections loaded: the section stays visible instead of silently vanishing.
 */
@Composable
private fun HomeSectionRetryRow(
  title: String,
  onRetry: () -> Unit,
) {
  val mehrColors = LocalMehrColors.current
  Surface(
    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    shape = RoundedCornerShape(20.dp),
    color = mehrColors.glassSurface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.weight(1f),
      )
      Button(
        onClick = onRetry,
        shape = RoundedCornerShape(100.dp),
        modifier = Modifier.minimumInteractiveComponentSize().testTag("home_section_retry_button"),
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
