package com.example.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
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
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

class HomeViewModel(
  private val animeRepository: AnimeRepository,
  private val libraryRepository: LibraryRepository,
) : ViewModel() {

  private val _uiState = MutableStateFlow(HomeUiState())
  val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

  private var feedsJob: Job? = null
  // 1.0.3: when the home feeds were last loaded (see refreshOnReturn).
  private var lastFeedsLoadedAtMs = 0L
  private var genreJob: Job? = null

  // 1.0.2 — playability probing (see probePlayability): ids already probed
  // or currently being probed, so a probe is never started twice for the
  // same anime while the home list is on screen. The answers themselves
  // live in HomeUiState.playability.
  private val probedPlayabilityIds = mutableSetOf<Int>()
  private val inFlightPlayabilityIds = mutableSetOf<Int>()
  // A probe is up to 4 network calls; never run more than 3 at once, so a
  // screen full of newly visible posters cannot fire dozens of requests.
  private val playabilitySemaphore = Semaphore(permits = 3)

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
          continueList to watchlist.map { it.animeId }.toSet()
        }
        .collect { (continueList, watchlistIds) ->
          _uiState.update {
            it.copy(
              continueWatching = continueList,
              watchlistIds = watchlistIds,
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

          _uiState.update { state ->
            val trending =
              (trendingResult as? NetworkResult.Success)?.data?.items?.distinctBy { it.id }
                ?: state.trendingItems
            val latest =
              (latestResult as? NetworkResult.Success)?.data?.items?.distinctBy { it.id }
                ?: state.latestItems
            val topRated =
              (topRatedResult as? NetworkResult.Success)?.data?.items?.distinctBy { it.id }
                ?: state.topRatedItems
            val weekly =
              (weeklyResult as? NetworkResult.Success)?.data?.items?.distinctBy { it.id }
                ?: state.weeklyReleaseItems
            val airing =
              (airingResult as? NetworkResult.Success)?.data?.items?.distinctBy { it.id }
                ?: state.airingItems
            val completed =
              (completedResult as? NetworkResult.Success)?.data?.items?.distinctBy { it.id }
                ?: state.completedItems

            val hasAnyContent =
              trending.isNotEmpty() ||
                latest.isNotEmpty() ||
                topRated.isNotEmpty() ||
                weekly.isNotEmpty() ||
                airing.isNotEmpty() ||
                completed.isNotEmpty()

            val newHeroItems = trending.take(6)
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
              failedSections = failedSections,
              feedErrorMessage = if (!hasAnyContent) firstError else null,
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

  /**
   * 1.0.2 — lazy playability probe for one home item. The UI calls this
   * only when the item is actually composed (visible in a carousel or the
   * hero pager), never for a whole list up front and never while scrolling
   * past uncomposed items. Rules:
   * - One probe per anime id while the list is on screen (deduped here,
   *   and cached 6h inside the repository).
   * - At most 3 probes in flight (semaphore): a probe is up to 4 network
   *   calls, so an unbounded burst would hammer the sources.
   * - A probe that throws keeps the item visible (`true`): a network
   *   failure must never hide an anime that might play. Only an explicit
   *   `false` from the repository removes the item from the list.
   * - Results are kept in [HomeUiState.playability] until the ViewModel
   *   is cleared, so returning to an already-probed list does not re-probe.
   */
  fun probePlayability(anime: Anime) {
    val id = anime.id
    if (id in probedPlayabilityIds || id in inFlightPlayabilityIds) return
    inFlightPlayabilityIds += id
    viewModelScope.launch {
      val playable =
        playabilitySemaphore.withPermit {
          runCatching { animeRepository.isPlayableInSources(anime) }.getOrDefault(true)
        }
      inFlightPlayabilityIds -= id
      probedPlayabilityIds += id
      _uiState.update { it.copy(playability = it.playability + (id to playable)) }
    }
  }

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
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      if (modelClass.isAssignableFrom(HomeViewModel::class.java)) {
        return HomeViewModel(animeRepository, libraryRepository) as T
      }
      throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
  }
}
