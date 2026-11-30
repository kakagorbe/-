package com.example.ui.search

import androidx.annotation.StringRes
import com.example.R
import com.example.domain.model.Anime
import com.example.ui.navigation.SearchPreset

enum class SearchFilterChip(@StringRes val labelRes: Int) {
  ALL(R.string.filter_all),
  PERSIAN_DUB(R.string.filter_persian_dub),
  PERSIAN_SUB(R.string.filter_persian_sub),
  CURRENT_SEASON(R.string.filter_current_season),
  AIRING(R.string.filter_airing),
  COMPLETED(R.string.filter_completed),
}

enum class SearchFormatFilter(val aniListFormat: String?, @StringRes val labelRes: Int) {
  ALL(null, R.string.filter_all),
  TV("TV", R.string.format_tv),
  MOVIE("MOVIE", R.string.format_movie),
  OVA("OVA", R.string.format_ova),
  ONA("ONA", R.string.format_ona),
}

enum class SearchStatusFilter(val aniListStatus: String?, @StringRes val labelRes: Int) {
  ALL(null, R.string.filter_all),
  RELEASING("RELEASING", R.string.status_releasing),
  FINISHED("FINISHED", R.string.status_finished),
  NOT_YET_RELEASED("NOT_YET_RELEASED", R.string.status_not_yet_released),
}

enum class SearchViewMode {
  GRID,
  LIST,
}

data class SearchUiState(
  val query: String = "",
  val selectedFilter: SearchFilterChip = SearchFilterChip.ALL,
  val selectedFormat: SearchFormatFilter = SearchFormatFilter.ALL,
  val selectedStatus: SearchStatusFilter = SearchStatusFilter.ALL,
  val selectedYear: Int? = null,
  val isAdvancedFiltersExpanded: Boolean = false,
  val activePreset: SearchPreset = SearchPreset.TRENDING,
  val activeGenre: String = "",
  val activeGenreLabel: String = "",
  val viewMode: SearchViewMode = SearchViewMode.GRID,
  val isLoading: Boolean = true,
  val isLoadingMore: Boolean = false,
  val results: List<Anime> = emptyList(),
  val currentPage: Int = 1,
  val hasNextPage: Boolean = false,
  val errorMessage: String? = null,
) {
  val activeAdvancedFilterCount: Int
    get() =
      (if (selectedFormat != SearchFormatFilter.ALL) 1 else 0) +
        (if (selectedStatus != SearchStatusFilter.ALL) 1 else 0) +
        (if (selectedYear != null) 1 else 0)

  companion object {
    val availableYears: List<Int> = listOf(2026, 2025, 2024, 2023, 2022, 2021, 2020)
  }
}
