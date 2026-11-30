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
  val errorMessage: String? = null,
) {
  val activeHeroAnime: Anime?
    get() = heroItems.getOrNull(activeHeroIndex) ?: heroItems.firstOrNull()

  val activeAmbientColorHex: String?
    get() = activeHeroAnime?.accentColorHex
}
