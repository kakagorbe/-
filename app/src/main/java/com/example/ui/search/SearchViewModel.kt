package com.example.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.remote.common.NetworkResult
import com.example.domain.model.Anime
import com.example.domain.model.AnimeStatus
import com.example.domain.repository.AnimeRepository
import com.example.domain.repository.LibraryRepository
import com.example.ui.navigation.SearchPreset
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class SearchViewModel(
  private val animeRepository: AnimeRepository,
  private val libraryRepository: LibraryRepository,
  private val initialPreset: SearchPreset = SearchPreset.TRENDING,
  private val initialGenre: String = "",
  private val initialGenreLabel: String = "",
) : ViewModel() {

  private val _uiState =
    MutableStateFlow(
      SearchUiState(
        activePreset = initialPreset,
        activeGenre = initialGenre,
        activeGenreLabel = initialGenreLabel,
      )
    )
  val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

  private data class FilterCriteria(
    val chip: SearchFilterChip = SearchFilterChip.ALL,
    val format: SearchFormatFilter = SearchFormatFilter.ALL,
    val status: SearchStatusFilter = SearchStatusFilter.ALL,
    val year: Int? = null,
  )

  private val searchQueryFlow = MutableStateFlow("")
  private val criteriaFlow = MutableStateFlow(FilterCriteria())
  private val retryTriggerFlow = MutableStateFlow(0)

  private var rawFetchedItems: List<Anime> = emptyList()
  private var nextPageJob: Job? = null

  init {
    observeDebouncedSearch()
  }

  private fun observeDebouncedSearch() {
    viewModelScope.launch {
      combine(
          searchQueryFlow.debounce(300L).distinctUntilChanged(),
          criteriaFlow,
          retryTriggerFlow,
        ) { query, criteria, _ ->
          query to criteria
        }
        .flatMapLatest { (rawQuery, criteria) ->
          flow {
            _uiState.update {
              it.copy(
                isLoading = true,
                errorMessage = null,
                currentPage = 1,
              )
            }

            val resolvedQuery = resolvePersianQueryIfMapped(rawQuery.trim())
            val networkResult =
              fetchPageForState(
                resolvedQuery = resolvedQuery,
                criteria = criteria,
                page = 1,
              )

            emit(criteria to networkResult)
          }
        }
        .collect { (criteria, result) ->
          when (result) {
            is NetworkResult.Success -> {
              // Page 1 replaces the list; drop duplicate ids so Lazy lists
              // can never see the same Anime.id twice.
              rawFetchedItems = result.data.items.distinctBy { it.id }
              val filtered = applyFilter(rawFetchedItems, criteria.chip)
              _uiState.update {
                it.copy(
                  isLoading = false,
                  results = filtered,
                  currentPage = result.data.currentPage,
                  hasNextPage = result.data.hasNextPage,
                  errorMessage = null,
                )
              }
            }
            is NetworkResult.Error -> {
              // Keep the previous results on error: only the message is set.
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
  }

  fun onQueryChange(newQuery: String) {
    nextPageJob?.cancel()
    _uiState.update { it.copy(query = newQuery) }
    searchQueryFlow.value = newQuery
  }

  fun clearQuery() {
    onQueryChange("")
  }

  fun selectFilter(filter: SearchFilterChip) {
    if (_uiState.value.selectedFilter == filter) return
    nextPageJob?.cancel()
    _uiState.update { it.copy(selectedFilter = filter) }
    criteriaFlow.update { it.copy(chip = filter) }
  }

  fun selectFormat(format: SearchFormatFilter) {
    if (_uiState.value.selectedFormat == format) return
    nextPageJob?.cancel()
    _uiState.update { it.copy(selectedFormat = format) }
    criteriaFlow.update { it.copy(format = format) }
  }

  fun selectStatus(status: SearchStatusFilter) {
    if (_uiState.value.selectedStatus == status) return
    nextPageJob?.cancel()
    _uiState.update { it.copy(selectedStatus = status) }
    criteriaFlow.update { it.copy(status = status) }
  }

  fun selectYear(year: Int?) {
    if (_uiState.value.selectedYear == year) return
    nextPageJob?.cancel()
    _uiState.update { it.copy(selectedYear = year) }
    criteriaFlow.update { it.copy(year = year) }
  }

  fun toggleAdvancedFilters() {
    _uiState.update { it.copy(isAdvancedFiltersExpanded = !it.isAdvancedFiltersExpanded) }
  }

  fun resetAdvancedFilters() {
    nextPageJob?.cancel()
    _uiState.update {
      it.copy(
        selectedFormat = SearchFormatFilter.ALL,
        selectedStatus = SearchStatusFilter.ALL,
        selectedYear = null,
      )
    }
    criteriaFlow.update {
      it.copy(
        format = SearchFormatFilter.ALL,
        status = SearchStatusFilter.ALL,
        year = null,
      )
    }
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
    nextPageJob?.cancel()
    retryTriggerFlow.update { it + 1 }
  }

  fun loadNextPage() {
    val state = _uiState.value
    if (state.isLoading || state.isLoadingMore || !state.hasNextPage) return

    val nextPage = state.currentPage + 1
    // Capture the query + criteria the fetch starts with; if either changed
    // while the page was in flight, the result is stale and must be dropped.
    val capturedQuery = state.query
    val capturedCriteria =
      FilterCriteria(
        chip = state.selectedFilter,
        format = state.selectedFormat,
        status = state.selectedStatus,
        year = state.selectedYear,
      )
    nextPageJob?.cancel()
    nextPageJob =
      viewModelScope.launch {
        _uiState.update { it.copy(isLoadingMore = true) }
        val resolvedQuery = resolvePersianQueryIfMapped(capturedQuery.trim())
        val result =
          fetchPageForState(
            resolvedQuery = resolvedQuery,
            criteria = capturedCriteria,
            page = nextPage,
          )

        // Drop the result if the query or any criterion changed meanwhile.
        val current = _uiState.value
        val stillCurrent =
          current.query == capturedQuery &&
            current.selectedFilter == capturedCriteria.chip &&
            current.selectedFormat == capturedCriteria.format &&
            current.selectedStatus == capturedCriteria.status &&
            current.selectedYear == capturedCriteria.year
        if (!stillCurrent) {
          _uiState.update { it.copy(isLoadingMore = false) }
          return@launch
        }

        when (result) {
          is NetworkResult.Success -> {
            rawFetchedItems = (rawFetchedItems + result.data.items).distinctBy { it.id }
            val filtered = applyFilter(rawFetchedItems, _uiState.value.selectedFilter)
            _uiState.update {
              it.copy(
                isLoadingMore = false,
                results = filtered,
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

  private suspend fun resolvePersianQueryIfMapped(query: String): String {
    if (query.isBlank()) return ""
    val hasPersianChars = query.any { ch -> ch in '\u0600'..'\u06FF' }
    if (!hasPersianChars) return query

    val mapping =
      libraryRepository.searchMappingsByPersianTitle(query).firstOrNull()?.firstOrNull()
    return mapping?.englishTitle?.takeIf { it.isNotBlank() }
      ?: mapping?.romajiTitle?.takeIf { it.isNotBlank() }
      ?: query
  }

  private fun applyFilter(items: List<Anime>, filter: SearchFilterChip): List<Anime> =
    when (filter) {
      SearchFilterChip.ALL -> items
      SearchFilterChip.CURRENT_SEASON,
      SearchFilterChip.AIRING ->
        items.filter { it.status == AnimeStatus.RELEASING }
      SearchFilterChip.COMPLETED ->
        items.filter { it.status == AnimeStatus.FINISHED }
    }

  private suspend fun fetchPageForState(
    resolvedQuery: String,
    criteria: FilterCriteria,
    page: Int,
  ): NetworkResult<com.example.domain.model.PagedAnimeResult> {
    val genreFilter = initialGenre.takeIf { initialPreset == SearchPreset.GENRE && it.isNotBlank() }
    val chipStatus =
      when (criteria.chip) {
        SearchFilterChip.CURRENT_SEASON,
        SearchFilterChip.AIRING -> "RELEASING"
        SearchFilterChip.COMPLETED -> "FINISHED"
        else -> null
      }
    val effectiveStatus = criteria.status.aniListStatus ?: chipStatus
    val effectiveFormat = criteria.format.aniListFormat
    val effectiveYear = criteria.year
    val hasServerFilters =
      effectiveStatus != null || effectiveFormat != null || effectiveYear != null

    return when {
      resolvedQuery.isNotBlank() ->
        animeRepository.searchAnime(
          query = resolvedQuery,
          genre = genreFilter,
          format = effectiveFormat,
          status = effectiveStatus,
          seasonYear = effectiveYear,
          page = page,
        )
      hasServerFilters -> {
        val sort =
          when {
            criteria.chip == SearchFilterChip.CURRENT_SEASON -> listOf("UPDATED_AT_DESC")
            initialPreset == SearchPreset.TOP_RATED -> listOf("SCORE_DESC", "POPULARITY_DESC")
            initialPreset == SearchPreset.LATEST -> listOf("UPDATED_AT_DESC")
            else -> listOf("POPULARITY_DESC")
          }
        // "Current season" is a real season, not a status: pass the season
        // and year computed from the device date. AIRING stays status-only.
        // NOTE: the `season` parameter is added by the data worker (contract);
        // it does not exist on browseAnime in this base commit yet.
        val (currentSeason, currentYear) =
          if (criteria.chip == SearchFilterChip.CURRENT_SEASON) currentSeasonAndYear()
          else null to null
        animeRepository.browseAnime(
          sort = sort,
          status = effectiveStatus,
          format = effectiveFormat,
          season = currentSeason,
          seasonYear = currentYear ?: effectiveYear,
          genre = genreFilter,
          page = page,
        )
      }
      initialPreset == SearchPreset.GENRE && initialGenre.isNotBlank() ->
        animeRepository.getAnimeByGenre(genre = initialGenre, page = page)
      initialPreset == SearchPreset.LATEST ->
        animeRepository.getLatestUpdatingAnime(page = page)
      initialPreset == SearchPreset.TOP_RATED ->
        animeRepository.getTopRatedAnime(page = page)
      initialPreset == SearchPreset.WEEKLY_RELEASE ->
        animeRepository.getWeeklyReleaseAnime(page = page)
      initialPreset == SearchPreset.AIRING ->
        animeRepository.getAiringAnime(page = page)
      initialPreset == SearchPreset.COMPLETED ->
        animeRepository.getCompletedAnime(page = page)
      else ->
        animeRepository.getTrendingAnime(page = page)
    }
  }

  class Factory(
    private val animeRepository: AnimeRepository,
    private val libraryRepository: LibraryRepository,
    private val initialPreset: SearchPreset = SearchPreset.TRENDING,
    private val initialGenre: String = "",
    private val initialGenreLabel: String = "",
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      if (modelClass.isAssignableFrom(SearchViewModel::class.java)) {
        return SearchViewModel(
          animeRepository = animeRepository,
          libraryRepository = libraryRepository,
          initialPreset = initialPreset,
          initialGenre = initialGenre,
          initialGenreLabel = initialGenreLabel,
        ) as T
      }
      throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
  }
}
