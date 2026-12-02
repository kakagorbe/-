package com.example.ui.search

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// 1.0.5 (group F): search-history DataStore. Same pattern as
// SettingsDataStore (preferencesDataStore delegate on Context, corrupt-read
// fallback to empty) — a separate file so history never touches settings.
private val Context.searchHistoryDataStore: DataStore<Preferences> by
  preferencesDataStore(name = "mehr_anime_search_history")

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class SearchViewModel(
  private val animeRepository: AnimeRepository,
  // 1.0.2: the Persian-title mapping below was removed. The data layer now
  // matches a query against ALL titles itself (english / romaji / native /
  // synonyms + the user's Persian title mappings) and falls back to the
  // untouched server page if its client-side matcher would empty a page,
  // so the raw query is passed through unchanged. Re-mapping the query to
  // a single stored English/Romaji title here would narrow the search back
  // to that one title. The parameter is kept so the Factory signature (and
  // the MainShell call site, owned by the coordinator) does not change.
  @Suppress("unused")
  private val libraryRepository: LibraryRepository,
  private val initialPreset: SearchPreset = SearchPreset.TRENDING,
  private val initialGenre: String = "",
  private val initialGenreLabel: String = "",
  // 1.0.5 (group F): search history store. Optional on purpose — MainShell
  // passes SearchHistoryDataStore(appContext) for persistence; without it
  // history still works for the session (in-memory store below), so this
  // ViewModel compiles and runs with the old Factory call unchanged.
  searchHistoryStore: SearchHistoryStore? = null,
) : ViewModel() {

  // 1.0.5 (group F): live suggestions (top 8 of the current results) and
  // search history. Kept as separate flows on purpose — SearchUiState
  // lives in SearchModels.kt (owned by another group), so no new fields
  // are added there; the Screen reads these two flows directly.
  private val _suggestions = MutableStateFlow<List<Anime>>(emptyList())
  val suggestions: StateFlow<List<Anime>> = _suggestions.asStateFlow()
  private val _searchHistory = MutableStateFlow<List<String>>(emptyList())
  val searchHistory: StateFlow<List<String>> = _searchHistory.asStateFlow()

  private val historyStore: SearchHistoryStore =
    searchHistoryStore ?: InMemorySearchHistoryStore()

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
    observeSearchHistory()
    observeSettledQueryForHistory()
  }

  // 1.0.5 (group F): history is whatever the store holds, most recent first.
  private fun observeSearchHistory() {
    viewModelScope.launch {
      historyStore.historyFlow.collect { _searchHistory.value = it }
    }
  }

  /**
   * 1.0.5 (group F): records a query once it has "settled" — the user
   * stopped typing for 1 s AND the search for that exact text finished
   * without an error. The 1 s settle (longer than the 300 ms search
   * debounce) is what keeps half-typed prefixes ("nar", "naru") out of
   * the history; only queries that actually returned results are kept.
   * Taps record immediately too, via [recordCurrentQueryAsHistory].
   */
  private fun observeSettledQueryForHistory() {
    viewModelScope.launch {
      searchQueryFlow
        .debounce(1000L)
        .distinctUntilChanged()
        .collect { query ->
          val trimmed = query.trim()
          if (trimmed.length < 2) return@collect
          val state = _uiState.value
          if (
            state.query == query &&
              !state.isLoading &&
              state.errorMessage == null
          ) {
            historyStore.record(trimmed)
          }
        }
    }
  }

  /** 1.0.5 (group F): record the current query (tap on a suggestion/result). */
  fun recordCurrentQueryAsHistory() {
    val trimmed = _uiState.value.query.trim()
    if (trimmed.length < 2) return
    viewModelScope.launch { historyStore.record(trimmed) }
  }

  /** 1.0.5 (group F): re-run a history entry (recording moves it to the top). */
  fun onHistoryItemClick(query: String) {
    onQueryChange(query)
  }

  /** 1.0.5 (group F): delete one history entry. */
  fun removeHistoryItem(query: String) {
    viewModelScope.launch { historyStore.remove(query) }
  }

  /** 1.0.5 (group F): delete the whole search history. */
  fun clearSearchHistory() {
    viewModelScope.launch { historyStore.clearAll() }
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
            // 1.0.5 (group F): suggestions belong to the query being
            // fetched — drop the previous query's rows while loading so a
            // stale row can never be tapped for the new text.
            _suggestions.value = emptyList()

            val networkResult =
              fetchPageForState(
                query = rawQuery.trim(),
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
              // 1.0.5 (group F): live suggestions are the top rows of this
              // same debounced search — no second network call per
              // keystroke; the search itself is already debounced at
              // 300 ms. The Screen only shows them while a query is typed.
              _suggestions.value = filtered.take(SUGGESTION_MAX_ROWS)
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
        val result =
          fetchPageForState(
            query = capturedQuery.trim(),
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
    query: String,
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
      query.isNotBlank() ->
        animeRepository.searchAnime(
          query = query,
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
    // 1.0.5 (group F): optional — MainShell passes
    // SearchHistoryDataStore(appContext); null keeps the old call working
    // with session-only history.
    private val searchHistoryStore: SearchHistoryStore? = null,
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
          searchHistoryStore = searchHistoryStore,
        ) as T
      }
      throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
  }

  private companion object {
    // 1.0.5 (group F): live-suggestion rows under the search field
    // (research §3.4: at most 8, like the Miruro-style suggestions).
    const val SUGGESTION_MAX_ROWS = 8
  }
}

/**
 * 1.0.5 (group F) — search-history storage. The ViewModel only talks to
 * this interface: [SearchHistoryDataStore] persists to DataStore when
 * MainShell wires it, [InMemorySearchHistoryStore] keeps history for the
 * session when nothing is wired. Most recent first, max 10 entries.
 */
interface SearchHistoryStore {
  val historyFlow: Flow<List<String>>
  suspend fun record(query: String)
  suspend fun remove(query: String)
  suspend fun clearAll()
}

/**
 * DataStore-backed history. One file, one key, no migration: the
 * queries are stored as ONE delimited string (most recent first), NOT
 * a string set — DataStore sets do not preserve order, so a set would
 * scramble "most recent first" after every restart. The separator is
 * U+001F (unit separator), which never appears in a typed query.
 * A corrupt/odd read falls back to empty instead of crashing (same
 * rule as SettingsDataStore).
 *
 * NOTE (wiring, coordinator): MainShell must pass
 * `SearchHistoryDataStore(appContext)` to `SearchViewModel.Factory`; the
 * class lives in this file so the wiring is a single import + argument.
 * It can move to data/local/ later without changing the interface.
 */
class SearchHistoryDataStore(private val context: Context) : SearchHistoryStore {

  override val historyFlow: Flow<List<String>> =
    context.searchHistoryDataStore.data
      .catch { emit(emptyPreferences()) }
      .map { prefs -> parseStored(prefs[Keys.RECENT_QUERIES]) }

  override suspend fun record(query: String) {
    val trimmed = query.trim()
    if (trimmed.isEmpty()) return
    context.searchHistoryDataStore.edit { prefs ->
      val current = parseStored(prefs[Keys.RECENT_QUERIES]).toMutableList()
      current.remove(trimmed)
      current.add(0, trimmed)
      prefs[Keys.RECENT_QUERIES] = current.take(MAX_HISTORY_ITEMS).joinToString(SEPARATOR)
    }
  }

  override suspend fun remove(query: String) {
    context.searchHistoryDataStore.edit { prefs ->
      val current = parseStored(prefs[Keys.RECENT_QUERIES]).toMutableList()
      if (current.remove(query)) {
        prefs[Keys.RECENT_QUERIES] = current.joinToString(SEPARATOR)
      }
    }
  }

  override suspend fun clearAll() {
    context.searchHistoryDataStore.edit { prefs ->
      prefs.remove(Keys.RECENT_QUERIES)
    }
  }

  private fun parseStored(stored: String?): List<String> =
    stored?.split(SEPARATOR)?.filter { it.isNotEmpty() } ?: emptyList()

  private object Keys {
    val RECENT_QUERIES = stringPreferencesKey("recent_queries")
  }

  companion object {
    const val MAX_HISTORY_ITEMS = 10
    // Unit separator — never typed in a search query.
    private const val SEPARATOR = "\u001F"
  }
}

/** Session-only history: same ordering and cap, no disk writes. */
class InMemorySearchHistoryStore : SearchHistoryStore {
  private val _history = MutableStateFlow<List<String>>(emptyList())
  override val historyFlow: Flow<List<String>> = _history.asStateFlow()

  override suspend fun record(query: String) {
    val trimmed = query.trim()
    if (trimmed.isEmpty()) return
    _history.update { current ->
      (listOf(trimmed) + current.filter { it != trimmed })
        .take(SearchHistoryDataStore.MAX_HISTORY_ITEMS)
    }
  }

  override suspend fun remove(query: String) {
    _history.update { it - query }
  }

  override suspend fun clearAll() {
    _history.value = emptyList()
  }
}
