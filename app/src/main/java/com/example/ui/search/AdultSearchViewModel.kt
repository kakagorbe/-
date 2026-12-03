package com.example.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.remote.adult.AdultPasswordStore
import com.example.data.remote.common.NetworkResult
import com.example.domain.model.Anime
import com.example.domain.repository.AnimeRepository
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * 1.0.23: adults search — name search + genre filter over the live
 * Hanime catalog, behind the same fixed-password gate as the home
 * Adults section. The unlock lasts the session only: [isUnlocked]
 * starts from [AdultPasswordStore.isUnlockedThisSession], so
 * unlocking in the home section (or here) unlocks both for the
 * session, and closing the app locks both again.
 *
 * The catalog comes from [AnimeRepository.searchAdultCatalog] (same
 * 30-min cache as the home feeds), so typing costs no network.
 * Name query + selected genres combine (AND). Results come back as
 * the full matched list and are shown 20 at a time — [loadMore]
 * appends the next page from the cached full list, so paging never
 * re-fetches the catalog. Nothing here ever touches main search, home,
 * library, continue-watching or history: the state and the results
 * live only in this ViewModel.
 */
@OptIn(FlowPreview::class)
class AdultSearchViewModel(
  private val animeRepository: AnimeRepository,
  private val adultPasswordStore: AdultPasswordStore,
) : ViewModel() {

  private val _uiState = MutableStateFlow(AdultSearchUiState())
  val uiState: StateFlow<AdultSearchUiState> = _uiState.asStateFlow()

  private val _isUnlocked =
    MutableStateFlow(adultPasswordStore.isUnlockedThisSession)
  val isUnlocked: StateFlow<Boolean> = _isUnlocked.asStateFlow()

  private val searchQueryFlow = MutableStateFlow("")
  private var searchJob: Job? = null
  // 1.0.23: search generation — typing (debounced) and filter
  // applies launch separate searches; a stale one finishing late
  // must never overwrite a newer result.
  private var searchGeneration = 0
  // 1.0.26: the full result list from the resolver; [AdultSearchUiState.results]
  // holds only the visible window (first page), and [loadMore] slices
  // the next page from this list — no re-fetch per page.
  private var allResults: List<Anime> = emptyList()

  init {
    observeDebouncedSearch()
  }

  /**
   * Verify the fixed password. On success the session flag is set
   * (inside [AdultPasswordStore.verify]) and the catalog loads.
   * Returns true when the password is right — the dialog closes;
   * a wrong password keeps the dialog open with its error.
   */
  fun unlock(password: String): Boolean {
    val ok = adultPasswordStore.verify(password)
    if (ok) {
      _isUnlocked.value = true
      refresh()
    }
    return ok
  }

  /** Name query (300 ms debounced, like the main search). */
  fun onQueryChange(query: String) {
    _uiState.update { it.copy(query = query) }
    searchQueryFlow.value = query
  }

  /** (Re)load the catalog for the current query + genres. */
  fun refresh() {
    searchJob?.cancel()
    searchJob =
      viewModelScope.launch {
        runSearch(_uiState.value.query, _uiState.value.selectedGenres)
      }
  }

  /** Retry after an unreachable (VPN) failure. */
  fun retry() {
    refresh()
  }

  /**
   * 1.0.26: append the next page of the current full result list.
   * Instant local slicing over [allResults] — no network, no loading
   * spinner. A no-op when everything is already visible.
   */
  fun loadMore() {
    val visible = _uiState.value.results.size
    if (visible >= allResults.size) return
    val next = allResults.take(visible + ADULT_SEARCH_PAGE_SIZE)
    _uiState.update {
      it.copy(
        results = next,
        hasMoreResults = allResults.size > next.size,
      )
    }
  }

  /** Open the genre filter bottom sheet (draft seeded from applied). */
  fun openFilterSheet() {
    _uiState.update {
      it.copy(
        isFilterSheetOpen = true,
        draftGenres = it.selectedGenres,
      )
    }
  }

  /** Close the sheet without applying (draft is discarded). */
  fun closeFilterSheet() {
    _uiState.update { it.copy(isFilterSheetOpen = false) }
  }

  /** Toggle one genre in the sheet draft (multi-select). */
  fun toggleDraftGenre(tag: String) {
    _uiState.update {
      it.copy(
        draftGenres =
          if (tag in it.draftGenres) it.draftGenres - tag
          else it.draftGenres + tag,
      )
    }
  }

  /** The quick search field inside the sheet (finds a genre). */
  fun setGenreSearchQuery(query: String) {
    _uiState.update { it.copy(genreSearchQuery = query) }
  }

  /** Apply — copy the draft to the applied set, close, re-search. */
  fun applyFilterSheet() {
    val applied = _uiState.value
    _uiState.update {
      it.copy(
        isFilterSheetOpen = false,
        selectedGenres = it.draftGenres,
        genreSearchQuery = "",
      )
    }
    searchJob?.cancel()
    searchJob =
      viewModelScope.launch {
        runSearch(applied.query, applied.draftGenres)
      }
  }

  /** Reset — clear the sheet draft only (Apply still needed). */
  fun resetFilterSheet() {
    _uiState.update { it.copy(draftGenres = emptySet()) }
  }

  /** Remove one applied genre chip (tapping its X) and re-search. */
  fun removeGenre(tag: String) {
    if (tag !in _uiState.value.selectedGenres) return
    val remaining = _uiState.value.selectedGenres - tag
    _uiState.update { it.copy(selectedGenres = remaining) }
    searchJob?.cancel()
    searchJob =
      viewModelScope.launch {
        runSearch(_uiState.value.query, remaining)
      }
  }

  /** Clear all applied genres (empty-state CTA) and re-search. */
  fun clearAllGenres() {
    if (_uiState.value.selectedGenres.isEmpty()) return
    _uiState.update { it.copy(selectedGenres = emptySet()) }
    searchJob?.cancel()
    searchJob =
      viewModelScope.launch {
        runSearch(_uiState.value.query, emptySet())
      }
  }

  private fun observeDebouncedSearch() {
    viewModelScope.launch {
      searchQueryFlow
        .debounce(SEARCH_DEBOUNCE_MS)
        .collect { query ->
          if (!_isUnlocked.value) return@collect
          runSearch(query, _uiState.value.selectedGenres)
        }
    }
  }

  /**
   * One search run. The first successful run also clears
   * [AdultSearchUiState.isCatalogLoading] (the genre sheet needs
   * the counts); a failure shows the silent «فیلترشکن بزن» state,
   * like the home section — never a crash, never fake titles.
   */
  private suspend fun runSearch(query: String, genres: Set<String>) {
    val generation = ++searchGeneration
    _uiState.update { it.copy(isLoading = true, isUnreachable = false) }
    when (
      val result =
        animeRepository.searchAdultCatalog(query = query, genres = genres)
    ) {
      is NetworkResult.Success -> {
        if (generation != searchGeneration) return
        allResults = result.data.results
        _uiState.update {
          it.copy(
            isLoading = false,
            isCatalogLoading = false,
            results = allResults.take(ADULT_SEARCH_PAGE_SIZE),
            hasMoreResults = allResults.size > ADULT_SEARCH_PAGE_SIZE,
            genreCounts = result.data.genreCounts,
            isUnreachable = false,
          )
        }
      }
      is NetworkResult.Error -> {
        if (generation != searchGeneration) return
        _uiState.update {
          it.copy(
            isLoading = false,
            isCatalogLoading = false,
            isUnreachable = true,
          )
        }
      }
    }
  }

  class Factory(
    private val animeRepository: AnimeRepository,
    private val adultPasswordStore: AdultPasswordStore,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      if (modelClass.isAssignableFrom(AdultSearchViewModel::class.java)) {
        return AdultSearchViewModel(
          animeRepository = animeRepository,
          adultPasswordStore = adultPasswordStore,
        ) as T
      }
      throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
  }

  private companion object {
    // Same 300 ms debounce as the main search.
    const val SEARCH_DEBOUNCE_MS = 300L
    // 1.0.26: search page size — the visible window grows by this
    // many titles per [loadMore] call.
    const val ADULT_SEARCH_PAGE_SIZE = 20
  }
}
