package com.example.ui.search

import androidx.annotation.StringRes
import com.example.R
import com.example.domain.model.Anime
import com.example.ui.navigation.SearchPreset
import java.util.Calendar

enum class SearchFilterChip(@StringRes val labelRes: Int) {
  ALL(R.string.filter_all),
  // NOTE: PERSIAN_DUB / PERSIAN_SUB were removed — they were fake filters
  // (popularity/format heuristics, not real dub/sub data) and must stay out
  // until real dub/sub data exists.
  CURRENT_SEASON(R.string.filter_current_season),
  AIRING(R.string.filter_airing),
  COMPLETED(R.string.filter_completed),
}

/**
 * The current AniList season and year from the device date (1-3 WINTER,
 * 4-6 SPRING, 7-9 SUMMER, otherwise FALL). Calendar is used instead of
 * java.time.LocalDate on purpose: minSdk is 24 and the app has no core
 * library desugaring, so LocalDate would crash on API 24-25 devices.
 */
internal fun currentSeasonAndYear(): Pair<String, Int> {
  val calendar = Calendar.getInstance()
  val month = calendar.get(Calendar.MONTH) + 1
  val season =
    when (month) {
      in 1..3 -> "WINTER"
      in 4..6 -> "SPRING"
      in 7..9 -> "SUMMER"
      else -> "FALL"
    }
  return season to calendar.get(Calendar.YEAR)
}

enum class SearchFormatFilter(val aniListFormat: String?, @StringRes val labelRes: Int) {
  ALL(null, R.string.filter_all),
  TV("TV", R.string.format_tv),
  TV_SHORT("TV_SHORT", R.string.format_tv_short),
  MOVIE("MOVIE", R.string.format_movie),
  SPECIAL("SPECIAL", R.string.format_special),
  OVA("OVA", R.string.format_ova),
  ONA("ONA", R.string.format_ona),
  MUSIC("MUSIC", R.string.format_music),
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
    // Years from the current device year down to 2000 (was hardcoded 2026..2020).
    // Calendar is used instead of java.time.LocalDate on purpose: minSdk is 24
    // and the app has no core library desugaring.
    val availableYears: List<Int> =
      (Calendar.getInstance().get(Calendar.YEAR) downTo 2000).toList()
  }
}
