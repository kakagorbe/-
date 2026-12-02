package com.example.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.remote.common.NetworkFailure
import com.example.data.remote.common.NetworkResult
import com.example.domain.model.Anime
import com.example.domain.repository.AnimeRepository
import com.example.domain.repository.LibraryRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class HomeViewModel(
  private val animeRepository: AnimeRepository,
  private val libraryRepository: LibraryRepository,
  // 1.0.9: true when the device itself is online (MainShell wires the
  // real check). Only used to phrase the empty-home error honestly:
  // "no internet" is shown only when the device really is offline.
  private val isDeviceOnline: () -> Boolean = { true },
) : ViewModel() {

  private val _uiState = MutableStateFlow(HomeUiState())
  val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

  private var feedsJob: Job? = null
  // 1.0.3: when the home feeds were last loaded (see refreshOnReturn).
  private var lastFeedsLoadedAtMs = 0L
  private var genreJob: Job? = null
  // 1.0.5: total episode counts by anime id, merged from the watchlist
  // (which stores them) and the feed items. Drives the "next up" row:
  // a next episode past the total means the series is fully watched.
  // Unknown totals stay absent (null) — never guessed.
  private var episodesCountByAnimeId: Map<Int, Int?> = emptyMap()

  init {
    observeLibraryData()
    loadHomeFeeds(forceRefresh = false)
  }

  private fun observeLibraryData() {
    viewModelScope.launch {
      combine(
          libraryRepository.observeContinueWatching(limit = 12),
          libraryRepository.observeWatchlist(),
        ) { continueList, watchlist ->
          continueList to watchlist
        }
        .collect { (continueList, watchlist) ->
          // 1.0.5: watchlist rows carry the stored episode counts.
          // Only known counts are merged — a null count must never
          // erase a count learned from the feeds.
          episodesCountByAnimeId =
            episodesCountByAnimeId +
              watchlist
                .filter { it.episodesCount != null }
                .associate { it.animeId to it.episodesCount }
          _uiState.update {
            it.copy(
              continueWatching = continueList,
              watchlistIds = watchlist.map { item -> item.animeId }.toSet(),
              nextUpItems = buildNextUpItems(continueList, episodesCountByAnimeId),
            )
          }
        }
    }
  }

  fun loadHomeFeeds(forceRefresh: Boolean = false) {
    feedsJob?.cancel()
    feedsJob =
      viewModelScope.launch {
        _uiState.update { it.copy(isInitialLoading = true, feedErrorMessage = null) }

        coroutineScope {
          val trendingDeferred =
            async { animeRepository.getTrendingAnime(page = 1, forceRefresh = forceRefresh) }
          val latestDeferred =
            async { animeRepository.getLatestUpdatingAnime(page = 1, forceRefresh = forceRefresh) }
          val topRatedDeferred =
            async { animeRepository.getTopRatedAnime(page = 1, forceRefresh = forceRefresh) }
          val weeklyDeferred =
            async { animeRepository.getWeeklyReleaseAnime(page = 1, forceRefresh = forceRefresh) }
          val airingDeferred =
            async { animeRepository.getAiringAnime(page = 1, forceRefresh = forceRefresh) }
          val completedDeferred =
            async { animeRepository.getCompletedAnime(page = 1, forceRefresh = forceRefresh) }

          val trendingResult = trendingDeferred.await()
          val latestResult = latestDeferred.await()
          val topRatedResult = topRatedDeferred.await()
          val weeklyResult = weeklyDeferred.await()
          val airingResult = airingDeferred.await()
          val completedResult = completedDeferred.await()

          // A failed section keeps the previously loaded items (if any) and is
          // recorded in failedSections so the UI can offer a per-section retry
          // instead of silently dropping the section.
          val failedSections =
            buildSet {
              if (trendingResult is NetworkResult.Error) add("trending")
              if (latestResult is NetworkResult.Error) add("latest")
              if (topRatedResult is NetworkResult.Error) add("top_rated")
              if (weeklyResult is NetworkResult.Error) add("weekly_release")
              if (airingResult is NetworkResult.Error) add("airing")
              if (completedResult is NetworkResult.Error) add("completed")
            }

          val firstError =
            listOf(
                trendingResult,
                latestResult,
                topRatedResult,
                weeklyResult,
                airingResult,
                completedResult,
              )
              .filterIsInstance<NetworkResult.Error>()
              .firstOrNull()
              ?.failure
              ?.persianMessage

          // Section lists, keeping the previously loaded items on failure.
          // Read once here (feed lists are only written by this loader, so
          // this matches what the update below would have seen as `state`).
          val previous = _uiState.value
          var trending =
            (trendingResult as? NetworkResult.Success)?.data?.items?.distinctBy { it.id }
              ?: previous.trendingItems
          var latest =
            (latestResult as? NetworkResult.Success)?.data?.items?.distinctBy { it.id }
              ?: previous.latestItems
          var topRated =
            (topRatedResult as? NetworkResult.Success)?.data?.items?.distinctBy { it.id }
              ?: previous.topRatedItems
          val weekly =
            (weeklyResult as? NetworkResult.Success)?.data?.items?.distinctBy { it.id }
              ?: previous.weeklyReleaseItems
          val airing =
            (airingResult as? NetworkResult.Success)?.data?.items?.distinctBy { it.id }
              ?: previous.airingItems
          val completed =
            (completedResult as? NetworkResult.Success)?.data?.items?.distinctBy { it.id }
              ?: previous.completedItems

          var feedErrorMessage: String? = null
          var effectiveFailedSections = failedSections
          val hasAnyContent =
            trending.isNotEmpty() ||
              latest.isNotEmpty() ||
              topRated.isNotEmpty() ||
              weekly.isNotEmpty() ||
              airing.isNotEmpty() ||
              completed.isNotEmpty()
          if (!hasAnyContent) {
            // 1.0.9: AniList gave us nothing at all — rebuild the home
            // lists from the streaming sources instead of showing
            // "no internet" on a phone that is online. Only the three
            // sections the source feed has are filled; the rest keep
            // their per-section retry.
            when (val fallback = animeRepository.getSourceHomeFeeds()) {
              is NetworkResult.Success -> {
                trending = fallback.data.trending
                latest = fallback.data.latest
                topRated = fallback.data.topRated
                effectiveFailedSections =
                  failedSections - setOf("trending", "latest", "top_rated")
              }
              is NetworkResult.Error -> {
                // Both AniList and the sources failed: the device is
                // probably offline — but say so only when it really is.
                // When the device is online, the info server is the
                // problem, not the user's connection.
                feedErrorMessage =
                  if (isDeviceOnline()) {
                    NetworkFailure.InfoServerUnreachable().persianMessage
                  } else {
                    firstError
                  }
              }
            }
          }

          _uiState.update { state ->
            val newHeroItems = trending.take(6)
            // 1.0.5: feed items carry episode counts too — merge them
            // into the "next up" source of truth, then rebuild the row
            // (the continue list itself did not change here).
            val feedCounts =
              (trending + latest + topRated + weekly + airing + completed)
                .filter { it.episodesCount != null }
                .associate { it.id to it.episodesCount }
            episodesCountByAnimeId = episodesCountByAnimeId + feedCounts
            state.copy(
              isInitialLoading = false,
              heroItems = newHeroItems,
              // Do not reset the hero pager on a silent refresh: keep the
              // active index unless it is now out of range of the new list.
              activeHeroIndex =
                if (newHeroItems.isEmpty()) 0
                else state.activeHeroIndex.coerceIn(0, newHeroItems.lastIndex),
              trendingItems = trending,
              latestItems = latest,
              topRatedItems = topRated,
              weeklyReleaseItems = weekly,
              airingItems = airing,
              completedItems = completed,
              failedSections = effectiveFailedSections,
              feedErrorMessage = feedErrorMessage,
              nextUpItems = buildNextUpItems(state.continueWatching, episodesCountByAnimeId),
            )
          }
          // 1.0.3: mark the load time (see refreshOnReturn).
          lastFeedsLoadedAtMs = System.currentTimeMillis()
        }
      }
  }

  /**
   * 1.0.2 — freshness on returning home. Called from HomeScreen on every
   * ON_RESUME: the data layer re-fetches every home feed (including the
   * weekly schedule) whenever [loadHomeFeeds] is called, so a refetch only
   * happens if this is called — the ViewModel surviving a navigation does
   * not refresh by itself. The guard only skips the very first resume,
   * which fires while the `init` load is still running; every later return
   * to home refetches with `forceRefresh = true` unless the feeds were
   * loaded less than 60s ago (1.0.3: a return used to re-fetch all six
   * feeds every time, even seconds after the last load).
   */
  fun refreshOnReturn() {
    if (_uiState.value.isInitialLoading) return
    // 1.0.3: no refetch within 60s of the last load — the lists on screen
    // are fresh enough, and every return used to fire 6 network requests.
    // Pull-to-refresh and section retry still force a fresh load.
    if (System.currentTimeMillis() - lastFeedsLoadedAtMs < 60_000L) return
    loadHomeFeeds(forceRefresh = true)
  }

  // 1.0.4: no playability probing on home any more. The home lists show
  // metadata exactly as AniList returns it; whether an anime plays is
  // decided only when the user opens it (resolve at tap time). Probing
  // every visible card fired a full source resolve per card and hid
  // anime whose probe failed for network reasons, which no reference
  // app does.

  fun onHeroPageChanged(index: Int) {
    _uiState.update { it.copy(activeHeroIndex = index.coerceAtLeast(0)) }
  }

  fun selectGenre(genre: AnimeGenreOption, forceRefresh: Boolean = false) {
    if (genre == _uiState.value.selectedGenre && !forceRefresh) return
    _uiState.update { it.copy(selectedGenre = genre, genreErrorMessage = null) }

    genreJob?.cancel()
    val aniListGenre = genre.aniListGenre
    if (aniListGenre == null) {
      _uiState.update { it.copy(isGenreLoading = false, genreFilteredItems = emptyList()) }
      return
    }

    genreJob =
      viewModelScope.launch {
        _uiState.update { it.copy(isGenreLoading = true) }
        when (val result = animeRepository.getAnimeByGenre(genre = aniListGenre, page = 1)) {
          is NetworkResult.Success -> {
            _uiState.update {
              it.copy(
                isGenreLoading = false,
                genreFilteredItems = result.data.items.distinctBy { item -> item.id },
                genreErrorMessage = null,
              )
            }
          }
          is NetworkResult.Error -> {
            // Keep the previously loaded genre items: only the error is set.
            _uiState.update {
              it.copy(
                isGenreLoading = false,
                genreErrorMessage = result.failure.persianMessage,
              )
            }
          }
        }
      }
  }

  fun toggleWatchlist(anime: Anime) {
    viewModelScope.launch { libraryRepository.toggleWatchlist(anime) }
  }

  class Factory(
    private val animeRepository: AnimeRepository,
    private val libraryRepository: LibraryRepository,
    private val isDeviceOnline: () -> Boolean = { true },
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      if (modelClass.isAssignableFrom(HomeViewModel::class.java)) {
        return HomeViewModel(animeRepository, libraryRepository, isDeviceOnline) as T
      }
      throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
  }
}
