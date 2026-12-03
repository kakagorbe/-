package com.example.ui.search

import androidx.annotation.StringRes
import com.example.R
import com.example.domain.model.Anime
import com.example.ui.home.AnimeCountryOption
import com.example.ui.home.AnimeGenreOption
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
  // 1.0.23: the filter bottom sheet (sample A — bottom sheet, picked by
  // the user) replaces the inline advanced-filters panel: genre +
  // country + status + year live in the sheet, as draft until Apply.
  // The Tune icon opens the sheet; the badge counts all four groups.
  val isFilterSheetOpen: Boolean = false,
  // 1.0.23: genre list — the live Animex list when it lands (same
  // source as Browse), the static list until then. The "All" option
  // (genreName == null) is never offered in the sheet: multi-select
  // with Apply/Reset has no use for it.
  val availableGenres: List<AnimeGenreOption> = AnimeGenreOption.defaultGenres,
  // 1.0.23: country list — the animex WP taxonomy (same source as
  // Browse); no static fallback exists, so the country group stays
  // hidden until it lands.
  val availableCountries: List<AnimeCountryOption> = emptyList(),
  // 1.0.23: applied genre + country filters (multi-select, AND).
  // Genre: an item must carry ALL selected genres. Country: an item
  // must carry one of the selected countries. Both follow the
  // seasonYear rule (see SearchViewModel.applyFilter): an item that
  // carries no data for a field passes that field through instead of
  // being dropped for data it never had.
  val selectedGenres: Set<AnimeGenreOption> = emptySet(),
  val selectedCountries: Set<AnimeCountryOption> = emptySet(),
  // 1.0.32: "except these countries" mode — when true, [selectedCountries]
  // are EXCLUDED instead of included (one server call,
  // `?country_exclude=`, verified live). Items with no country data
  // still pass through (same pass-through rule as include mode).
  val countryExclude: Boolean = false,
  // 1.0.23: draft selections inside the sheet — Apply copies them to
  // the applied sets above; Cancel/dismiss throws them away.
  val draftGenres: Set<AnimeGenreOption> = emptySet(),
  val draftCountries: Set<AnimeCountryOption> = emptySet(),
  val draftCountryExclude: Boolean = false,
  val draftStatus: SearchStatusFilter = SearchStatusFilter.ALL,
  val draftYear: Int? = null,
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
      selectedGenres.size +
        selectedCountries.size +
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
