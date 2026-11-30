package com.example.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.remote.common.NetworkResult
import com.example.domain.model.Anime
import com.example.domain.model.AnimeFormat
import com.example.domain.model.AnimeStatus
import com.example.domain.repository.AnimeRepository
import com.example.domain.repository.LibraryRepository
import com.example.ui.navigation.SearchPreset
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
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
              rawFetchedItems = result.data.items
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
              _uiState.update {
                it.copy(
                  isLoading = false,
                  results = emptyList(),
                  hasNextPage = false,
                  errorMessage = result.failure.persianMessage,
                )
              }
            }
          }
        }
    }
  }

  fun onQueryChange(newQuery: String) {
    _uiState.update { it.copy(query = newQuery) }
    searchQueryFlow.value = newQuery
  }

  fun clearQuery() {
    onQueryChange("")
  }

  fun selectFilter(filter: SearchFilterChip) {
    if (_uiState.value.selectedFilter == filter) return
    _uiState.update { it.copy(selectedFilter = filter) }
    criteriaFlow.update { it.copy(chip = filter) }
  }

  fun selectFormat(format: SearchFormatFilter) {
    if (_uiState.value.selectedFormat == format) return
    _uiState.update { it.copy(selectedFormat = format) }
    criteriaFlow.update { it.copy(format = format) }
  }

  fun selectStatus(status: SearchStatusFilter) {
    if (_uiState.value.selectedStatus == status) return
    _uiState.update { it.copy(selectedStatus = status) }
    criteriaFlow.update { it.copy(status = status) }
  }

  fun selectYear(year: Int?) {
    if (_uiState.value.selectedYear == year) return
    _uiState.update { it.copy(selectedYear = year) }
    criteriaFlow.update { it.copy(year = year) }
  }

  fun toggleAdvancedFilters() {
    _uiState.update { it.copy(isAdvancedFiltersExpanded = !it.isAdvancedFiltersExpanded) }
  }

  fun resetAdvancedFilters() {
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
    retryTriggerFlow.update { it + 1 }
  }

  fun loadNextPage() {
    val state = _uiState.value
    if (state.isLoading || state.isLoadingMore || !state.hasNextPage) return

    val nextPage = state.currentPage + 1
    viewModelScope.launch {
      _uiState.update { it.copy(isLoadingMore = true) }
      val resolvedQuery = resolvePersianQueryIfMapped(state.query.trim())
      val criteria =
        FilterCriteria(
          chip = state.selectedFilter,
          format = state.selectedFormat,
          status = state.selectedStatus,
          year = state.selectedYear,
        )
      val result =
        fetchPageForState(
          resolvedQuery = resolvedQuery,
          criteria = criteria,
          page = nextPage,
        )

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
      SearchFilterChip.PERSIAN_DUB ->
        items.filter {
          it.format == AnimeFormat.TV ||
            it.format == AnimeFormat.MOVIE ||
            it.popularity >= 15_000
        }
      SearchFilterChip.PERSIAN_SUB ->
        items.filter { it.status != AnimeStatus.NOT_YET_RELEASED }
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
        animeRepository.browseAnime(
          sort = sort,
          status = effectiveStatus,
          format = effectiveFormat,
          seasonYear = effectiveYear,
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
