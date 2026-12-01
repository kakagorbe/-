package com.example.ui.browse

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.remote.common.NetworkResult
import com.example.domain.model.Anime
import com.example.domain.model.AnimeStatus
import com.example.domain.repository.AnimeRepository
import com.example.ui.home.AnimeGenreOption
import com.example.ui.search.SearchFilterChip
import com.example.ui.search.SearchViewMode
import com.example.ui.search.currentSeasonAndYear
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class BrowseViewModel(
  private val animeRepository: AnimeRepository,
) : ViewModel() {

  private val _uiState = MutableStateFlow(BrowseUiState())
  val uiState: StateFlow<BrowseUiState> = _uiState.asStateFlow()

  private var rawFetchedItems: List<Anime> = emptyList()
  private var loadJob: Job? = null
  private var nextPageJob: Job? = null

  init {
    loadFirstPage(forceRefresh = false)
  }

  fun selectSort(sort: BrowseSortOption) {
    if (_uiState.value.selectedSort == sort) return
    _uiState.update { it.copy(selectedSort = sort) }
    loadFirstPage(forceRefresh = false)
  }

  fun selectFilter(filter: SearchFilterChip) {
    if (_uiState.value.selectedFilter == filter) return
    _uiState.update { it.copy(selectedFilter = filter) }
    loadFirstPage(forceRefresh = false)
  }

  /**
   * 1.0.2 — multi-select genres. Tapping a genre toggles it in the set;
   * tapping it again removes it; tapping "All" (aniListGenre == null)
   * clears the whole set. Every change reloads page 1, so the list always
   * reflects the current selection. A no-op tap (tapping "All" when
   * nothing is selected) does not reload.
   */
  fun toggleGenre(genre: AnimeGenreOption, forceRefresh: Boolean = false) {
    val current = _uiState.value.selectedGenres
    val newGenres =
      if (genre.aniListGenre == null) emptySet()
      else if (genre in current) current - genre
      else current + genre
    if (newGenres == current && !forceRefresh) return
    _uiState.update { it.copy(selectedGenres = newGenres) }
    loadFirstPage(forceRefresh = forceRefresh)
  }

  fun toggleViewMode() {
    _uiState.update {
      it.copy(
        viewMode =
          if (it.viewMode == SearchViewMode.GRID) SearchViewMode.LIST
          else SearchViewMode.GRID
      )
    }
  }

  fun retry() {
    loadFirstPage(forceRefresh = true)
  }

  private fun loadFirstPage(forceRefresh: Boolean) {
    loadJob?.cancel()
    nextPageJob?.cancel()
    loadJob =
      viewModelScope.launch {
        val state = _uiState.value
        _uiState.update { it.copy(isLoading = true, errorMessage = null, currentPage = 1) }

        val result =
          fetchPage(
            sort = state.selectedSort,
            filter = state.selectedFilter,
            genres = state.selectedGenres,
            page = 1,
            forceRefresh = forceRefresh,
          )

        when (result) {
          is NetworkResult.Success -> {
            rawFetchedItems = result.data.items.distinctBy { it.id }
            val filtered = applyClientFilter(rawFetchedItems, _uiState.value.selectedFilter)
            _uiState.update {
              it.copy(
                isLoading = false,
                items = filtered,
                currentPage = result.data.currentPage,
                hasNextPage = result.data.hasNextPage,
                errorMessage = null,
              )
            }
          }
          is NetworkResult.Error -> {
            // Keep the previous items on error: only the message is set.
            // When this was the initial load there is nothing to keep, so
            // the error state still shows.
            _uiState.update {
              it.copy(
                isLoading = false,
                errorMessage = result.failure.persianMessage,
              )
            }
          }
        }
      }
  }

  fun loadNextPage() {
    val state = _uiState.value
    if (state.isLoading || state.isLoadingMore || !state.hasNextPage) return

    val nextPage = state.currentPage + 1
    // Capture the sort/filter/genres the fetch starts with; if any changed
    // while the page was in flight, the result is stale and must be dropped.
    val capturedSort = state.selectedSort
    val capturedFilter = state.selectedFilter
    val capturedGenres = state.selectedGenres
    nextPageJob?.cancel()
    nextPageJob =
      viewModelScope.launch {
        _uiState.update { it.copy(isLoadingMore = true) }
        val result =
          fetchPage(
            sort = capturedSort,
            filter = capturedFilter,
            genres = capturedGenres,
            page = nextPage,
            forceRefresh = false,
          )

        val current = _uiState.value
        val stillCurrent =
          current.selectedSort == capturedSort &&
            current.selectedFilter == capturedFilter &&
            current.selectedGenres == capturedGenres
        if (!stillCurrent) {
          _uiState.update { it.copy(isLoadingMore = false) }
          return@launch
        }

        when (result) {
          is NetworkResult.Success -> {
            rawFetchedItems = (rawFetchedItems + result.data.items).distinctBy { it.id }
            val filtered = applyClientFilter(rawFetchedItems, _uiState.value.selectedFilter)
            _uiState.update {
              it.copy(
                isLoadingMore = false,
                items = filtered,
                currentPage = result.data.currentPage,
                hasNextPage = result.data.hasNextPage,
              )
            }
          }
          is NetworkResult.Error -> {
            _uiState.update { it.copy(isLoadingMore = false) }
          }
        }
      }
  }

  private suspend fun fetchPage(
    sort: BrowseSortOption,
    filter: SearchFilterChip,
    genres: Set<AnimeGenreOption>,
    page: Int,
    forceRefresh: Boolean,
  ): NetworkResult<com.example.domain.model.PagedAnimeResult> {
    // "Current season" is a real season, not a status: pass the season and
    // year computed from the device date. AIRING stays status-only.
    val (currentSeason, currentYear) =
      if (filter == SearchFilterChip.CURRENT_SEASON) currentSeasonAndYear()
      else null to null
    val sortList =
      if (sort == BrowseSortOption.POPULARITY_DESC) listOf(sort.aniListSort)
      else listOf(sort.aniListSort, "POPULARITY_DESC")
    val status =
      when (filter) {
        SearchFilterChip.CURRENT_SEASON,
        SearchFilterChip.AIRING -> "RELEASING"
        SearchFilterChip.COMPLETED -> "FINISHED"
        else -> null
      }
    val genreNames = genres.mapNotNull { it.aniListGenre }.distinct()

    // 1.0.2: one server call with `genres` — AniList `genre_in` applies a
    // real AND across the whole result set, so no client-side intersection
    // is needed any more. 0 genres = no genre filter (genres = null),
    // 1 genre = the same single-genre call as before.
    return animeRepository.browseAnime(
      sort = sortList,
      status = status,
      season = currentSeason,
      seasonYear = currentYear,
      genres = genreNames.takeIf { it.isNotEmpty() },
      page = page,
      forceRefresh = forceRefresh,
    )
  }

  private fun applyClientFilter(items: List<Anime>, filter: SearchFilterChip): List<Anime> =
    when (filter) {
      SearchFilterChip.ALL -> items
      SearchFilterChip.CURRENT_SEASON,
      SearchFilterChip.AIRING -> items.filter { it.status == AnimeStatus.RELEASING }
      SearchFilterChip.COMPLETED -> items.filter { it.status == AnimeStatus.FINISHED }
    }

  class Factory(
    private val animeRepository: AnimeRepository,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      if (modelClass.isAssignableFrom(BrowseViewModel::class.java)) {
        return BrowseViewModel(animeRepository) as T
      }
      throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
  }
}
