package com.example.ui.browse

import androidx.annotation.StringRes
import com.example.R
import com.example.domain.model.Anime
import com.example.ui.home.AnimeGenreOption
import com.example.ui.search.SearchFilterChip
import com.example.ui.search.SearchFormatFilter
import com.example.ui.search.SearchViewMode

enum class BrowseSortOption(val aniListSort: String, @StringRes val labelRes: Int) {
  SCORE_DESC("SCORE_DESC", R.string.browse_sort_score),
  POPULARITY_DESC("POPULARITY_DESC", R.string.browse_sort_popularity),
  // 1.0.5 (group F): trending was the one missing sort — the query already
  // accepted any MediaSort string, only the UI option was missing.
  TRENDING_DESC("TRENDING_DESC", R.string.browse_sort_trending),
  YEAR_DESC("START_DATE_DESC", R.string.browse_sort_year),
}

/**
 * 1.0.5 (group F) — explicit season filter for browse. AniList takes a
 * MediaSeason enum; ALL sends no season at all. The status chips keep
 * their old meaning (CURRENT_SEASON still derives the season from the
 * device date when no explicit season is picked — see BrowseViewModel).
 */
enum class BrowseSeasonOption(val aniListSeason: String?, @StringRes val labelRes: Int) {
  ALL(null, R.string.filter_all),
  WINTER("WINTER", R.string.season_winter),
  SPRING("SPRING", R.string.season_spring),
  SUMMER("SUMMER", R.string.season_summer),
  FALL("FALL", R.string.season_fall),
}

data class BrowseUiState(
  val selectedSort: BrowseSortOption = BrowseSortOption.POPULARITY_DESC,
  val selectedFilter: SearchFilterChip = SearchFilterChip.ALL,
  // 1.0.2: multi-select genres. Empty = all genres (the "All" chip is the
  // selected one when this is empty). Tapping a genre toggles it; the list
  // reloads on every toggle — see BrowseViewModel.toggleGenre.
  val selectedGenres: Set<AnimeGenreOption> = emptySet(),
  // 1.0.5 (group F): full browse filters. Excluded genres are applied
  // client-side (see BrowseViewModel): the AniList feed query has no
  // $genreNotIn variable yet, so the server cannot exclude them — the
  // filter drops matching items after the fetch, the same way the status
  // chip already filters client-side. Format / season / year go to the
  // server like the other browse parameters.
  val excludedGenres: Set<AnimeGenreOption> = emptySet(),
  val selectedFormat: SearchFormatFilter = SearchFormatFilter.ALL,
  val selectedSeason: BrowseSeasonOption = BrowseSeasonOption.ALL,
  val selectedYear: Int? = null,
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
      (if (selectedFormat != SearchFormatFilter.ALL) 1 else 0) +
        (if (selectedSeason != BrowseSeasonOption.ALL) 1 else 0) +
        (if (selectedYear != null) 1 else 0) +
        excludedGenres.size
}
