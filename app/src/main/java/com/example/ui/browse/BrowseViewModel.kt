package com.example.ui.browse

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.remote.common.NetworkResult
import com.example.domain.model.Anime
import com.example.domain.model.AnimeFormat
import com.example.domain.model.AnimeStatus
import com.example.domain.repository.AnimeRepository
import com.example.ui.home.AnimeGenreOption
import com.example.ui.search.SearchFilterChip
import com.example.ui.search.SearchViewMode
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

  fun selectGenre(genre: AnimeGenreOption) {
    if (_uiState.value.selectedGenre == genre) return
    _uiState.update { it.copy(selectedGenre = genre) }
    loadFirstPage(forceRefresh = false)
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
    loadJob =
      viewModelScope.launch {
        val state = _uiState.value
        _uiState.update { it.copy(isLoading = true, errorMessage = null, currentPage = 1) }

        val result =
          fetchPage(
            sort = state.selectedSort,
            filter = state.selectedFilter,
            genre = state.selectedGenre,
            page = 1,
            forceRefresh = forceRefresh,
          )

        when (result) {
          is NetworkResult.Success -> {
            rawFetchedItems = result.data.items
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
            _uiState.update {
              it.copy(
                isLoading = false,
                items = emptyList(),
                hasNextPage = false,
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
    viewModelScope.launch {
      _uiState.update { it.copy(isLoadingMore = true) }
      val result =
        fetchPage(
          sort = state.selectedSort,
          filter = state.selectedFilter,
          genre = state.selectedGenre,
          page = nextPage,
          forceRefresh = false,
        )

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
    genre: AnimeGenreOption,
    page: Int,
    forceRefresh: Boolean,
  ) =
    animeRepository.browseAnime(
      sort =
        if (sort == BrowseSortOption.POPULARITY_DESC) listOf(sort.aniListSort)
        else listOf(sort.aniListSort, "POPULARITY_DESC"),
      status =
        when (filter) {
          SearchFilterChip.CURRENT_SEASON,
          SearchFilterChip.AIRING -> "RELEASING"
          SearchFilterChip.COMPLETED -> "FINISHED"
          else -> null
        },
      genre = genre.aniListGenre,
      page = page,
      forceRefresh = forceRefresh,
    )

  private fun applyClientFilter(items: List<Anime>, filter: SearchFilterChip): List<Anime> =
    when (filter) {
      SearchFilterChip.ALL -> items
      SearchFilterChip.CURRENT_SEASON,
      SearchFilterChip.AIRING -> items.filter { it.status == AnimeStatus.RELEASING }
      SearchFilterChip.COMPLETED -> items.filter { it.status == AnimeStatus.FINISHED }
      SearchFilterChip.PERSIAN_DUB ->
        items.filter {
          it.format == AnimeFormat.TV ||
            it.format == AnimeFormat.MOVIE ||
            it.popularity >= 15_000
        }
      SearchFilterChip.PERSIAN_SUB ->
        items.filter { it.status != AnimeStatus.NOT_YET_RELEASED }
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
