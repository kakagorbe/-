package com.example.ui.search

import androidx.annotation.StringRes
import com.example.R
import com.example.domain.model.Anime
import com.example.ui.navigation.SearchPreset
import java.util.Calendar

enum class SearchFilterChip(@StringRes val labelRes: Int) {
  ALL(R.string.filter_all),
  // NOTE: dub/sub filters were removed — they were fake filters
  // (popularity/format heuristics, not real dub/sub data) and must stay out
  // until real dub/sub data exists.
  // 1.0.10: CURRENT_SEASON is a status chip now — the sources have no
  // season concept, so it means "currently airing" (status RELEASING),
  // not a calendar season.
  CURRENT_SEASON(R.string.filter_current_season),
  AIRING(R.string.filter_airing),
  COMPLETED(R.string.filter_completed),
}

// 1.0.10: the format filter is gone — no source carries a format the
// search/browse calls can filter on (the old AniList format enum had no
// source equivalent), so a format row would be a fake filter. Format is
// still shown per anime (Anime.format) where the data has it.
// currentSeasonAndYear() was deleted with it: the season it computed
// was only ever passed to the AniList feed query.

/**
 * Status filter. [statusKey] is the source status string ("RELEASING" /
 * "FINISHED" / "NOT_YET_RELEASED") — the same values [Anime.status]
 * carries, so the data layer can apply it client-side as well.
 */
enum class SearchStatusFilter(val statusKey: String?, @StringRes val labelRes: Int) {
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
      (if (selectedStatus != SearchStatusFilter.ALL) 1 else 0) +
        (if (selectedYear != null) 1 else 0)

  companion object {
    // Years from the current device year down to 2000 (was hardcoded 2026..2020).
    // Calendar is used instead of java.time.LocalDate on purpose: minSdk is 24
    // and the app has no core library desugaring.
    val availableYears: List<Int> =
      (Calendar.getInstance().get(Calendar.YEAR) downTo 2000).toList()
  }
}
