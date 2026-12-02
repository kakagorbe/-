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
import com.example.ui.search.SearchFormatFilter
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
    _uiState.update {
      it.copy(
        selectedGenres = newGenres,
        // 1.0.5 (group F): a genre cannot be both included and excluded —
        // including it drops it from the exclusion set.
        excludedGenres =
          if (genre.aniListGenre != null && genre !in current) it.excludedGenres - genre
          else it.excludedGenres,
      )
    }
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

  // 1.0.5 (group F): full browse filters. Every change reloads page 1,
  // like the genre toggles above. Format / season / year go to the server
  // (AniList feed query); excluded genres are applied BOTH server-side
  // (FEED_QUERY $genreNotIn — see fetchPage) AND client-side in
  // applyClientFilter, as a safety net next to the status chip's own
  // client-side filter.
  fun selectFormat(format: SearchFormatFilter) {
    if (_uiState.value.selectedFormat == format) return
    _uiState.update { it.copy(selectedFormat = format) }
    loadFirstPage(forceRefresh = false)
  }

  fun selectSeason(season: BrowseSeasonOption) {
    if (_uiState.value.selectedSeason == season) return
    _uiState.update { it.copy(selectedSeason = season) }
    loadFirstPage(forceRefresh = false)
  }

  fun selectYear(year: Int?) {
    if (_uiState.value.selectedYear == year) return
    _uiState.update { it.copy(selectedYear = year) }
    loadFirstPage(forceRefresh = false)
  }

  fun toggleExcludedGenre(genre: AnimeGenreOption, forceRefresh: Boolean = false) {
    // The "All" chip clears the exclusion set; a genre toggles in/out.
    // A genre cannot be both included and excluded: excluding it also
    // drops it from the included set, and vice versa (see toggleGenre).
    if (genre.aniListGenre == null) {
      if (_uiState.value.excludedGenres.isEmpty() && !forceRefresh) return
      _uiState.update { it.copy(excludedGenres = emptySet()) }
    } else {
      val current = _uiState.value.excludedGenres
      val newExcluded = if (genre in current) current - genre else current + genre
      if (newExcluded == current && !forceRefresh) return
      _uiState.update {
        it.copy(
          excludedGenres = newExcluded,
          selectedGenres = it.selectedGenres - genre,
        )
      }
    }
    loadFirstPage(forceRefresh = forceRefresh)
  }

  fun toggleFiltersExpanded() {
    _uiState.update { it.copy(isFiltersExpanded = !it.isFiltersExpanded) }
  }

  /**
   * 1.0.6: a real reset — every browse filter goes back to its default in
   * one state update, then a single page-1 load. Genres, the status chip
   * and the sort used to survive a "reset" (only format / season / year /
   * exclusions were cleared), so the button's label ("بازنشانی فیلترها")
   * promised more than it did.
   */
  fun resetBrowseFilters() {
    nextPageJob?.cancel()
    _uiState.update {
      it.copy(
        selectedGenres = emptySet(),
        selectedFilter = SearchFilterChip.ALL,
        selectedSort = BrowseSortOption.POPULARITY_DESC,
        selectedFormat = SearchFormatFilter.ALL,
        selectedSeason = BrowseSeasonOption.ALL,
        selectedYear = null,
        excludedGenres = emptySet(),
      )
    }
    loadFirstPage(forceRefresh = false)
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
            excludedGenres = state.excludedGenres,
            format = state.selectedFormat,
            season = state.selectedSeason,
            seasonYear = state.selectedYear,
            page = 1,
            forceRefresh = forceRefresh,
          )

        when (result) {
          is NetworkResult.Success -> {
            rawFetchedItems = result.data.items.distinctBy { it.id }
            val filtered =
              applyClientFilter(
                rawFetchedItems,
                _uiState.value.selectedFilter,
                _uiState.value.excludedGenres,
              )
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
    val capturedExcludedGenres = state.excludedGenres
    val capturedFormat = state.selectedFormat
    val capturedSeason = state.selectedSeason
    val capturedYear = state.selectedYear
    nextPageJob?.cancel()
    nextPageJob =
      viewModelScope.launch {
        _uiState.update { it.copy(isLoadingMore = true) }
        val result =
          fetchPage(
            sort = capturedSort,
            filter = capturedFilter,
            genres = capturedGenres,
            excludedGenres = capturedExcludedGenres,
            format = capturedFormat,
            season = capturedSeason,
            seasonYear = capturedYear,
            page = nextPage,
            forceRefresh = false,
          )

        val current = _uiState.value
        val stillCurrent =
          current.selectedSort == capturedSort &&
            current.selectedFilter == capturedFilter &&
            current.selectedGenres == capturedGenres &&
            current.excludedGenres == capturedExcludedGenres &&
            current.selectedFormat == capturedFormat &&
            current.selectedSeason == capturedSeason &&
            current.selectedYear == capturedYear
        if (!stillCurrent) {
          _uiState.update { it.copy(isLoadingMore = false) }
          return@launch
        }

        when (result) {
          is NetworkResult.Success -> {
            rawFetchedItems = (rawFetchedItems + result.data.items).distinctBy { it.id }
            val filtered =
              applyClientFilter(
                rawFetchedItems,
                _uiState.value.selectedFilter,
                _uiState.value.excludedGenres,
              )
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
    excludedGenres: Set<AnimeGenreOption> = emptySet(),
    format: SearchFormatFilter,
    season: BrowseSeasonOption,
    seasonYear: Int?,
    page: Int,
    forceRefresh: Boolean,
  ): NetworkResult<com.example.domain.model.PagedAnimeResult> {
    // 1.0.5 (group F): an explicit season/year wins over the chip. "Current
    // season" is still a real season, not a status: when no explicit
    // season/year is picked it passes the season and year computed from
    // the device date. AIRING stays status-only. An explicit year without
    // a season is passed on its own (seasonYear without season is valid).
    val (chipSeason, chipYear) =
      if (filter == SearchFilterChip.CURRENT_SEASON) currentSeasonAndYear()
      else null to null
    val effectiveSeason = season.aniListSeason ?: chipSeason
    val effectiveYear = seasonYear ?: chipYear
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
    // 1.0.5: `excludedGenres` go to the server too (FEED_QUERY
    // $genreNotIn); the client-side filter in applyClientFilter stays
    // as a safety net for anything the server still returns.
    return animeRepository.browseAnime(
      sort = sortList,
      status = status,
      format = format.aniListFormat,
      season = effectiveSeason,
      seasonYear = effectiveYear,
      genres = genreNames.takeIf { it.isNotEmpty() },
      // 1.0.5 (coordinator glue): excluded genres go to the server too
      // (FEED_QUERY $genreNotIn); the client-side filter in
      // applyClientFilter stays as a safety net.
      genreNotIn = excludedGenres.mapNotNull { it.aniListGenre }.takeIf { it.isNotEmpty() },
      page = page,
      forceRefresh = forceRefresh,
    )
  }

  private fun applyClientFilter(
    items: List<Anime>,
    filter: SearchFilterChip,
    excludedGenres: Set<AnimeGenreOption> = emptySet(),
  ): List<Anime> {
    // 1.0.5 (group F): excluded genres drop an item when ANY of its
    // AniList genres is excluded. Runs before the status filter, on the
    // same fetched page — a page can come back shorter than the server's
    // 20 when exclusions bite; hasNextPage still pages on, so nothing is
    // lost, just spread over more pages.
    val excludedNames =
      excludedGenres.mapNotNull { it.aniListGenre }.toSet()
    val withoutExcluded =
      if (excludedNames.isEmpty()) items
      else items.filter { anime -> anime.genres.none { it in excludedNames } }
    return when (filter) {
      SearchFilterChip.ALL -> withoutExcluded
      SearchFilterChip.CURRENT_SEASON,
      SearchFilterChip.AIRING -> withoutExcluded.filter { it.status == AnimeStatus.RELEASING }
      SearchFilterChip.COMPLETED -> withoutExcluded.filter { it.status == AnimeStatus.FINISHED }
    }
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
