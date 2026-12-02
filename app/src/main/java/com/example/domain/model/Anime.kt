package com.example.domain.model

import androidx.annotation.StringRes
import com.example.R

enum class AnimeFormat(val raw: String, @StringRes val labelRes: Int) {
  TV("TV", R.string.format_tv),
  TV_SHORT("TV_SHORT", R.string.format_tv_short),
  MOVIE("MOVIE", R.string.format_movie),
  SPECIAL("SPECIAL", R.string.format_special),
  OVA("OVA", R.string.format_ova),
  ONA("ONA", R.string.format_ona),
  MUSIC("MUSIC", R.string.format_music),
  UNKNOWN("UNKNOWN", R.string.format_unknown);

  companion object {
    fun fromRaw(value: String?): AnimeFormat =
      entries.firstOrNull { it.raw.equals(value, ignoreCase = true) } ?: UNKNOWN
  }
}

enum class AnimeStatus(val raw: String, @StringRes val labelRes: Int) {
  RELEASING("RELEASING", R.string.status_releasing),
  FINISHED("FINISHED", R.string.status_finished),
  NOT_YET_RELEASED("NOT_YET_RELEASED", R.string.status_not_yet_released),
  CANCELLED("CANCELLED", R.string.status_cancelled),
  HIATUS("HIATUS", R.string.status_hiatus),
  UNKNOWN("UNKNOWN", R.string.status_unknown);

  companion object {
    fun fromRaw(value: String?): AnimeStatus =
      entries.firstOrNull { it.raw.equals(value, ignoreCase = true) } ?: UNKNOWN
  }
}

enum class AnimeSeason(val raw: String, @StringRes val labelRes: Int) {
  WINTER("WINTER", R.string.season_winter),
  SPRING("SPRING", R.string.season_spring),
  SUMMER("SUMMER", R.string.season_summer),
  FALL("FALL", R.string.season_fall);

  companion object {
    fun fromRaw(value: String?): AnimeSeason? =
      entries.firstOrNull { it.raw.equals(value, ignoreCase = true) }
  }
}

data class NextAiringInfo(
  val episode: Int,
  val airingAtEpochSec: Long,
  // m-D6: null means "unknown", never "airing now" (the old ?: 0L default lied).
  val timeUntilAiringSec: Long?,
)

data class Episode(
  val animeId: Int,
  val episodeNumber: Int,
  val title: String,
  val thumbnailUrl: String? = null,
  val airingAtEpochSec: Long? = null,
  val isAired: Boolean = true,
  val externalSiteUrl: String? = null,
  /**
   * 1.0.2: season this episode belongs to (1-based), when the caller knows
   * it. AniList itself carries no per-episode season, so the mapper leaves
   * this null; the season comes from the streaming source at resolve time
   * ([com.example.data.remote.streaming.StreamLink.seasonNumber]) or from
   * the season-tab position in the details screen. Null means "unknown",
   * never "season 1". Episode display names stay "قسمت N" — no source
   * provides real Persian episode titles.
   */
  val seasonNumber: Int? = null,
)

data class RelatedAnime(
  val id: Int,
  val relationType: String,
  @StringRes val relationLabelRes: Int,
  val title: String,
  val coverImageUrl: String?,
  val format: AnimeFormat,
  val episodesCount: Int?,
  val seasonYear: Int?,
)

/**
 * 1.0.5: trailer of an anime, from AniList `Media.trailer`
 * (fetched by the separate extras query — see
 * [com.example.data.remote.anilist.AniListExtrasQueries]; the details
 * query does not carry it). [videoId] is the site's own id
 * (e.g. the YouTube video id); [watchUrl] is null for sites the app
 * does not know how to open — the trailer card is hidden then.
 */
data class AnimeTrailer(
  val site: String,
  val videoId: String,
  val thumbnailUrl: String? = null,
) {
  val watchUrl: String?
    get() =
      when (site.lowercase()) {
        "youtube" -> "https://www.youtube.com/watch?v=$videoId"
        "dailymotion" -> "https://www.dailymotion.com/video/$videoId"
        else -> null
      }
}

/**
 * 1.0.5: one character of an anime, from AniList
 * `Media.characters` (same separate extras query as the trailer).
 * [role] is the AniList edge role ("MAIN", "SUPPORTING",
 * "BACKGROUND"); [voiceActorName] is the Japanese voice actor when
 * AniList knows one, otherwise null.
 */
data class AnimeCharacter(
  val id: Int,
  val name: String,
  val nativeName: String? = null,
  val role: String = "SUPPORTING",
  val imageUrl: String? = null,
  val voiceActorName: String? = null,
)

data class Anime(
  val id: Int,
  val idMal: Int? = null,
  val romajiTitle: String,
  val englishTitle: String? = null,
  val nativeTitle: String? = null,
  val displayTitle: String,
  val synonyms: List<String> = emptyList(),
  val description: String? = null,
  val format: AnimeFormat = AnimeFormat.UNKNOWN,
  val status: AnimeStatus = AnimeStatus.UNKNOWN,
  val episodesCount: Int? = null,
  val durationMinutes: Int? = null,
  val season: AnimeSeason? = null,
  val seasonYear: Int? = null,
  val averageScore: Int? = null,
  val popularity: Int = 0,
  val genres: List<String> = emptyList(),
  val coverImageUrl: String? = null,
  val bannerImageUrl: String? = null,
  val accentColorHex: String? = null,
  val nextAiringEpisode: NextAiringInfo? = null,
  val studioName: String? = null,
  val episodes: List<Episode> = emptyList(),
  val relations: List<RelatedAnime> = emptyList(),
  // 1.0.5: trailer + characters — null / empty until the extras query
  // fills them in (see AniListExtrasQueries). The details UI hides
  // both sections while they are absent, so an anime without them
  // still renders exactly as before.
  val trailer: AnimeTrailer? = null,
  val characters: List<AnimeCharacter> = emptyList(),
) {
  val titleCandidates: List<String>
    get() =
      buildList {
        englishTitle?.takeIf { it.isNotBlank() }?.let(::add)
        romajiTitle.takeIf { it.isNotBlank() }?.let(::add)
        // m-D11: the native title is a valid search/streaming candidate too.
        nativeTitle?.takeIf { it.isNotBlank() }?.let(::add)
        addAll(synonyms.filter { it.isNotBlank() })
      }.distinct()
}

data class PagedAnimeResult(
  val items: List<Anime>,
  val currentPage: Int,
  val lastPage: Int,
  val hasNextPage: Boolean,
)
