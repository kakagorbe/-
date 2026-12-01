package com.example.ui.browse

import androidx.annotation.StringRes
import com.example.R
import com.example.domain.model.Anime
import com.example.ui.home.AnimeGenreOption
import com.example.ui.search.SearchFilterChip
import com.example.ui.search.SearchViewMode

enum class BrowseSortOption(val aniListSort: String, @StringRes val labelRes: Int) {
  SCORE_DESC("SCORE_DESC", R.string.browse_sort_score),
  POPULARITY_DESC("POPULARITY_DESC", R.string.browse_sort_popularity),
  YEAR_DESC("START_DATE_DESC", R.string.browse_sort_year),
}

data class BrowseUiState(
  val selectedSort: BrowseSortOption = BrowseSortOption.POPULARITY_DESC,
  val selectedFilter: SearchFilterChip = SearchFilterChip.ALL,
  // 1.0.2: multi-select genres. Empty = all genres (the "All" chip is the
  // selected one when this is empty). Tapping a genre toggles it; the list
  // reloads on every toggle — see BrowseViewModel.toggleGenre.
  val selectedGenres: Set<AnimeGenreOption> = emptySet(),
  val viewMode: SearchViewMode = SearchViewMode.GRID,
  val isLoading: Boolean = true,
  val isLoadingMore: Boolean = false,
  val items: List<Anime> = emptyList(),
  val currentPage: Int = 1,
  val hasNextPage: Boolean = false,
  val errorMessage: String? = null,
)
