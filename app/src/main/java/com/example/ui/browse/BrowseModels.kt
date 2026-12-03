package com.example.ui.browse

import androidx.annotation.StringRes
import com.example.R
import com.example.domain.model.Anime
import com.example.ui.home.AnimeCountryOption
import com.example.ui.home.AnimeGenreOption
import com.example.ui.search.SearchFilterChip
import com.example.ui.search.SearchViewMode

/**
 * 1.0.10: sort options for the source browse call. [sortKey] is the key
 * the repository maps to a server sort (DESIGN §2): SCORE_DESC and
 * POPULARITY_DESC → `sort=rating`, TRENDING_DESC and START_DATE_DESC →
 * `sort=latest`. The source has no popularity/trending sort — rating /
 * latest are the closest server sorts, and the labels stay honest
 * about what the row shows (score / newest first).
 */
enum class BrowseSortOption(val sortKey: String, @StringRes val labelRes: Int) {
  SCORE_DESC("SCORE_DESC", R.string.browse_sort_score),
  POPULARITY_DESC("POPULARITY_DESC", R.string.browse_sort_popularity),
  // 1.0.5 (group F): trending was the one missing sort — the query already
  // accepted any MediaSort string, only the UI option was missing.
  TRENDING_DESC("TRENDING_DESC", R.string.browse_sort_trending),
  YEAR_DESC("START_DATE_DESC", R.string.browse_sort_year),
}

// 1.0.10: the season filter is gone — the sources have no season
// concept (no MediaSeason equivalent), so a season row would be a fake
// filter. The CURRENT_SEASON status chip keeps its old meaning
// ("currently airing", status RELEASING) without a calendar season.

data class BrowseUiState(
  val selectedSort: BrowseSortOption = BrowseSortOption.POPULARITY_DESC,
  val selectedFilter: SearchFilterChip = SearchFilterChip.ALL,
  // 1.0.2: multi-select genres. Empty = all genres (the "All" chip is the
  // selected one when this is empty). Tapping a genre toggles it; the list
  // reloads on every toggle — see BrowseViewModel.toggleGenre.
  val selectedGenres: Set<AnimeGenreOption> = emptySet(),
  // 1.0.10: the genre chips shown above the list. The static list until
  // the source genre list lands (BrowseViewModel.loadGenres), then the
  // fetched Persian names.
  val availableGenres: List<AnimeGenreOption> = AnimeGenreOption.defaultGenres,
  // 1.0.5 (group F): excluded genres are applied client-side only in
  // 1.0.10 — the source browse call has no exclusion parameter (the old
  // FEED_QUERY $genreNotIn died with AniList). applyClientFilter stays
  // the single place that enforces them, on the fetched page.
  val excludedGenres: Set<AnimeGenreOption> = emptySet(),
  val selectedYear: Int? = null,
  // 1.0.15: country filter — the list comes from the source taxonomy
  // (BrowseViewModel.loadCountries); there is no static fallback list
  // — until it lands the country row is hidden and browse works
  // exactly as before.
  // 1.0.32: multi-select (empty = all countries) + "except" mode
  // ([countryExclude]): the picked countries are excluded instead
  // of included, in one server call (`?country_exclude=`).
  val selectedCountries: Set<AnimeCountryOption> = emptySet(),
  val countryExclude: Boolean = false,
  val availableCountries: List<AnimeCountryOption> = emptyList(),
  val isFiltersExpanded: Boolean = false,
  val viewMode: SearchViewMode = SearchViewMode.GRID,
  val isLoading: Boolean = true,
  val isLoadingMore: Boolean = false,
  val items: List<Anime> = emptyList(),
  val currentPage: Int = 1,
  val hasNextPage: Boolean = false,
  val errorMessage: String? = null,
) {
  // Badge count for the filter toggle: the panel filters only. Genres are
  // not counted — they are always visible as chips above the list.
  val activeBrowseFilterCount: Int
    get() =
      (if (selectedYear != null) 1 else 0) +
        excludedGenres.size
}
