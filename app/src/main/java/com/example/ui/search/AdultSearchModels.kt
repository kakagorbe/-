package com.example.ui.search

import com.example.data.remote.adult.AdultGenreCount
import com.example.domain.model.Anime

/**
 * 1.0.23: adults search state. The screen is a separate, locked
 * entry in the Search screen — adult titles NEVER mix into main
 * search results, home, library, continue-watching or history.
 *
 * [genreCounts] covers the WHOLE Hanime catalog (not just the
 * filtered results), sorted by frequency — the filter sheet always
 * shows every real genre with its true count. [results] are real
 * catalog titles only (Hanime primary; no WatchHentai search — a
 * WatchHentai-only title has no Hanime catalog id, so details and
 * stream resolve could never open it, and showing it would be a
 * dead result). Blank query + no genres shows the whole catalog by
 * views, 20 titles at a time ([hasMoreResults] tells the screen
 * there is another page to append).
 */
data class AdultSearchUiState(
  val query: String = "",
  val selectedGenres: Set<String> = emptySet(),
  val draftGenres: Set<String> = emptySet(),
  val genreSearchQuery: String = "",
  val isFilterSheetOpen: Boolean = false,
  val isLoading: Boolean = false,
  val isCatalogLoading: Boolean = true,
  val results: List<Anime> = emptyList(),
  val hasMoreResults: Boolean = false,
  val genreCounts: List<AdultGenreCount> = emptyList(),
  val isUnreachable: Boolean = false,
) {
  /** How many genres are active — the badge on the filter icon. */
  val activeGenreCount: Int
    get() = selectedGenres.size
}
