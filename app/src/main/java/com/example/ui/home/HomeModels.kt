package com.example.ui.home

import androidx.annotation.StringRes
import com.example.R
import com.example.domain.model.Anime
import com.example.domain.model.ContinueWatchingProgress

data class AnimeGenreOption(
  val aniListGenre: String?,
  @StringRes val labelRes: Int,
) {
  companion object {
    // 1.0.2: the 7 genre strings below (genre_ecchi / genre_mecha /
    // genre_music / genre_psychological / genre_slice_of_life /
    // genre_supernatural / genre_mahou_shoujo) now exist in strings.xml,
    // so the labels below are real, not placeholders.
    val defaultGenres: List<AnimeGenreOption> =
      listOf(
        AnimeGenreOption(aniListGenre = null, labelRes = R.string.genre_all),
        AnimeGenreOption(aniListGenre = "Action", labelRes = R.string.genre_action),
        AnimeGenreOption(aniListGenre = "Romance", labelRes = R.string.genre_romance),
        AnimeGenreOption(aniListGenre = "Fantasy", labelRes = R.string.genre_fantasy),
        AnimeGenreOption(aniListGenre = "Adventure", labelRes = R.string.genre_adventure),
        AnimeGenreOption(aniListGenre = "Drama", labelRes = R.string.genre_drama),
        AnimeGenreOption(aniListGenre = "Comedy", labelRes = R.string.genre_comedy),
        AnimeGenreOption(aniListGenre = "Sci-Fi", labelRes = R.string.genre_scifi),
        AnimeGenreOption(aniListGenre = "Horror", labelRes = R.string.genre_horror),
        AnimeGenreOption(aniListGenre = "Mystery", labelRes = R.string.genre_mystery),
        AnimeGenreOption(aniListGenre = "Sports", labelRes = R.string.genre_sports),
        AnimeGenreOption(aniListGenre = "Thriller", labelRes = R.string.genre_thriller),
        AnimeGenreOption(aniListGenre = "Ecchi", labelRes = R.string.genre_ecchi),
        AnimeGenreOption(aniListGenre = "Mecha", labelRes = R.string.genre_mecha),
        AnimeGenreOption(aniListGenre = "Music", labelRes = R.string.genre_music),
        AnimeGenreOption(aniListGenre = "Psychological", labelRes = R.string.genre_psychological),
        AnimeGenreOption(aniListGenre = "Slice of Life", labelRes = R.string.genre_slice_of_life),
        AnimeGenreOption(aniListGenre = "Supernatural", labelRes = R.string.genre_supernatural),
        AnimeGenreOption(aniListGenre = "Mahou Shoujo", labelRes = R.string.genre_mahou_shoujo),
      )
  }
}

data class HomeUiState(
  val isInitialLoading: Boolean = true,
  val isGenreLoading: Boolean = false,
  val heroItems: List<Anime> = emptyList(),
  val activeHeroIndex: Int = 0,
  val trendingItems: List<Anime> = emptyList(),
  val latestItems: List<Anime> = emptyList(),
  val topRatedItems: List<Anime> = emptyList(),
  val weeklyReleaseItems: List<Anime> = emptyList(),
  val airingItems: List<Anime> = emptyList(),
  val completedItems: List<Anime> = emptyList(),
  val genreFilteredItems: List<Anime> = emptyList(),
  val selectedGenre: AnimeGenreOption = AnimeGenreOption.defaultGenres.first(),
  val continueWatching: List<ContinueWatchingProgress> = emptyList(),
  val watchlistIds: Set<Int> = emptySet(),
  // Feed-level error (shown only when there is nothing to show at all).
  val feedErrorMessage: String? = null,
  // Genre-filter error, kept separate so it never leaks into the feed error UI.
  val genreErrorMessage: String? = null,
  // Section keys ("trending", "latest", "top_rated", "weekly_release",
  // "airing", "completed") whose feed failed while other sections loaded.
  val failedSections: Set<String> = emptySet(),
  // 1.0.2: playability probe results, keyed by Anime.id. Only entries that
  // the probe answered `false` hide an item (see HomeScreen.onlyPlayable):
  // an item whose probe has not run (or failed) stays visible, so a slow
  // or failed probe never blanks the feed. Entries are kept while the home
  // list is on screen and across feed reloads — the repository itself
  // caches each answer for 6 hours (AnimeRepository.PLAYABILITY_CACHE_TTL_HOURS).
  val playability: Map<Int, Boolean> = emptyMap(),
) {
  val activeHeroAnime: Anime?
    get() = heroItems.getOrNull(activeHeroIndex) ?: heroItems.firstOrNull()

  val activeAmbientColorHex: String?
    get() = activeHeroAnime?.accentColorHex
}
