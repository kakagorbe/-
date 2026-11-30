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

class HomeViewModel(
  private val animeRepository: AnimeRepository,
  private val libraryRepository: LibraryRepository,
) : ViewModel() {

  private val _uiState = MutableStateFlow(HomeUiState())
  val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

  private var feedsJob: Job? = null
  private var genreJob: Job? = null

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
        _uiState.update { it.copy(isInitialLoading = true, errorMessage = null) }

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

          val trending = (trendingResult as? NetworkResult.Success)?.data?.items.orEmpty()
          val latest = (latestResult as? NetworkResult.Success)?.data?.items.orEmpty()
          val topRated = (topRatedResult as? NetworkResult.Success)?.data?.items.orEmpty()
          val weekly = (weeklyResult as? NetworkResult.Success)?.data?.items.orEmpty()
          val airing = (airingResult as? NetworkResult.Success)?.data?.items.orEmpty()
          val completed = (completedResult as? NetworkResult.Success)?.data?.items.orEmpty()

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

          val hasAnyContent =
            trending.isNotEmpty() ||
              latest.isNotEmpty() ||
              topRated.isNotEmpty() ||
              weekly.isNotEmpty() ||
              airing.isNotEmpty() ||
              completed.isNotEmpty()

          _uiState.update { state ->
            state.copy(
              isInitialLoading = false,
              heroItems = trending.take(6),
              activeHeroIndex = 0,
              trendingItems = trending,
              latestItems = latest,
              topRatedItems = topRated,
              weeklyReleaseItems = weekly,
              airingItems = airing,
              completedItems = completed,
              errorMessage = if (!hasAnyContent) firstError else null,
            )
          }
        }
      }
  }

  fun onHeroPageChanged(index: Int) {
    _uiState.update { it.copy(activeHeroIndex = index.coerceAtLeast(0)) }
  }

  fun selectGenre(genre: AnimeGenreOption) {
    if (genre == _uiState.value.selectedGenre) return
    _uiState.update { it.copy(selectedGenre = genre, errorMessage = null) }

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
                genreFilteredItems = result.data.items,
              )
            }
          }
          is NetworkResult.Error -> {
            _uiState.update {
              it.copy(
                isGenreLoading = false,
                genreFilteredItems = emptyList(),
                errorMessage = result.failure.persianMessage,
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
