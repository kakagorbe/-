package com.example.domain.repository

import com.example.data.remote.common.NetworkResult
import com.example.data.remote.streaming.ResolvedStreamsResult
import com.example.data.remote.streaming.StreamAudioType
import com.example.domain.model.Anime
import com.example.domain.model.PagedAnimeResult

interface AnimeRepository {

  /**
   * 1.0.9: home lists built from the streaming sources, used ONLY when
   * AniList fails (see [getSourceHomeFeeds]). The three sections map to
   * the Home feed's trending / latest / top-rated rows; the other rows
   * (weekly, airing, completed) have no source equivalent and stay
   * failed with their per-section retry.
   */
  data class SourceHomeFeeds(
    val trending: List<Anime>,
    val latest: List<Anime>,
    val topRated: List<Anime>,
  )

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
   * 1.0.9: Home fallback — the home lists rebuilt from the streaming
   * sources (today: the Animex home feed) for when AniList is
   * unreachable from the user's network. The AniList path stays primary;
   * callers try this only when every AniList home feed failed, so a
   * phone that is online never shows "no internet" for an unreachable
   * info server. The returned items carry negative ids (see
   * `AnimexHomeItem.toDomainAnime`); tapping one rebuilds its details
   * from the same source via [getAnimeDetails]. Never throws: any
   * failure is a [NetworkResult.Error].
   */
  suspend fun getSourceHomeFeeds(): NetworkResult<SourceHomeFeeds>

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
   *
   * 1.0.6 — HONEST STUB, no network: the 1.0.4 home-probe removal left
   * this method with no callers, and the implementation
   * ([AnimeRepositoryImpl.isPlayableInSources]) always returns `true`
   * without touching the network. Playability is decided only by
   * resolving at tap time now; lists show metadata as-is. The KDoc
   * below used to describe a real probe (episode 1 against the sources
   * in priority order, cached per anime id) — that behaviour is gone,
   * so do not rely on this method to filter anything. Delete it together
   * with the interface method when the interface is next touched.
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
    /**
     * 1.0.6: kept only for history — no implementation caches anything
     * any more (see [isPlayableInSources]: the probe is gone and the
     * implementation always answers `true` without network). Do not use
     * this as a real TTL; delete it together with the method.
     */
    const val PLAYABILITY_CACHE_TTL_HOURS = 6L
  }
}
