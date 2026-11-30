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
  val selectedGenre: AnimeGenreOption = AnimeGenreOption.defaultGenres.first(),
  val viewMode: SearchViewMode = SearchViewMode.GRID,
  val isLoading: Boolean = true,
  val isLoadingMore: Boolean = false,
  val items: List<Anime> = emptyList(),
  val currentPage: Int = 1,
  val hasNextPage: Boolean = false,
  val errorMessage: String? = null,
)
