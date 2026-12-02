package com.example.domain.repository

import com.example.data.remote.common.NetworkResult
import com.example.data.remote.streaming.ResolvedStreamsResult
import com.example.data.remote.streaming.StreamAudioType
import com.example.domain.model.Anime
import com.example.domain.model.PagedAnimeResult

interface AnimeRepository {

  suspend fun getTrendingAnime(
    page: Int = 1,
    forceRefresh: Boolean = false,
  ): NetworkResult<PagedAnimeResult>

  suspend fun getLatestUpdatingAnime(
    page: Int = 1,
    forceRefresh: Boolean = false,
  ): NetworkResult<PagedAnimeResult>

  suspend fun getTopRatedAnime(
    page: Int = 1,
    forceRefresh: Boolean = false,
  ): NetworkResult<PagedAnimeResult>

  suspend fun getAnimeByGenre(
    genre: String,
    page: Int = 1,
    forceRefresh: Boolean = false,
  ): NetworkResult<PagedAnimeResult>

  suspend fun getWeeklyReleaseAnime(
    page: Int = 1,
    forceRefresh: Boolean = false,
  ): NetworkResult<PagedAnimeResult>

  suspend fun getAiringAnime(
    page: Int = 1,
    forceRefresh: Boolean = false,
  ): NetworkResult<PagedAnimeResult>

  suspend fun getCompletedAnime(
    page: Int = 1,
    forceRefresh: Boolean = false,
  ): NetworkResult<PagedAnimeResult>

  /**
   * 1.0.2: [genres] is the server-side multi-genre filter — AniList
   * `genre_in` applies a real AND across the whole result set, so an anime
   * must carry ALL listed genres. [genre] is kept only so existing
   * single-genre callers keep compiling; when both are given, [genres]
   * wins. Pass null (or an empty list) for "no genre filter".
   */
  suspend fun browseAnime(
    sort: List<String> = listOf("POPULARITY_DESC"),
    status: String? = null,
    format: String? = null,
    seasonYear: Int? = null,
    season: String? = null,
    genre: String? = null,
    genres: List<String>? = null,
    // 1.0.5 (coordinator glue, group F's server-side exclusion): genres
    // to exclude, server-side via FEED_QUERY $genreNotIn.
    genreNotIn: List<String>? = null,
    page: Int = 1,
    forceRefresh: Boolean = false,
  ): NetworkResult<PagedAnimeResult>

  suspend fun searchAnime(
    query: String,
    genre: String? = null,
    format: String? = null,
    status: String? = null,
    seasonYear: Int? = null,
    sort: List<String>? = null,
    page: Int = 1,
    forceRefresh: Boolean = false,
  ): NetworkResult<PagedAnimeResult>

  suspend fun getAnimeDetails(
    animeId: Int,
    forceRefresh: Boolean = false,
  ): NetworkResult<Anime>

  /**
   * Resolves playable (Persian-subtitled) links for one episode.
   *
   * 1.0.2: dub removed — [audioType] is accepted only so existing callers
   * keep compiling and is ignored: the resolver always returns
   * [StreamAudioType.PERSIAN_SUB] links. The UI round should drop the
   * parameter (and the dub/sub choice dialog) and call this with no audio
   * argument; until then callers may pass anything, including the
   * deprecated PERSIAN_DUB, and still get sub links back.
   */
  suspend fun resolveEpisodeStreams(
    anime: Anime,
    episodeNumber: Int,
    audioType: StreamAudioType,
    // 1-based position of this anime among its season chain (AniList
    // relations), when the caller knows it — sources with per-season
    // catalogues (Bolbol Jan) filter on it. Null means "unknown".
    seasonNumber: Int? = null,
  ): NetworkResult<ResolvedStreamsResult>

  /**
   * 1.0.2: whether this anime is playable in at least one streaming source.
   * Used to keep home/browse/search lists exactly to what the sources carry,
   * so the user never opens an anime that cannot play.
   *
   * How it works: the anime's cached title mappings (if any) plus its
   * AniList titles are probed against the sources in priority order, asking
   * for episode 1; the first source that returns a link wins. The answer is
   * cached in memory for [PLAYABILITY_CACHE_TTL_HOURS] hours per anime id —
   * a probe is up to 4 network calls, so lists must NOT call this eagerly
   * for every item (e.g. while scrolling); call it lazily for visible items
   * only, and reuse the result while the list is on screen. A `true` means
   * "episode 1 exists somewhere"; later episodes are resolved on demand and
   * may still fail individually.
   */
  suspend fun isPlayableInSources(anime: Anime): Boolean

  /**
   * 1.0.2: stores a "broken link" report for an episode that would not play.
   * The implementation only inserts a row into the local `broken_link_reports`
   * table — there is NO server receiving these reports (yet): they stay on
   * the user's phone and there is no admin view for them. [sourceName] is
   * internal only and must never be shown in the UI (source names are not
   * named in the app). Callers (player / details) pass the source that was
   * active when playback failed, or null when unknown.
   */
  suspend fun reportBrokenLink(
    animeId: Int,
    animeTitle: String,
    seasonNumber: Int?,
    episodeNumber: Int,
    sourceName: String?,
    streamUrl: String?,
  )

  companion object {
    /** In-memory TTL for [isPlayableInSources] results, in hours. */
    const val PLAYABILITY_CACHE_TTL_HOURS = 6L
  }
}
