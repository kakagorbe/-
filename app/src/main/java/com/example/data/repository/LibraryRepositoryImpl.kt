package com.example.data.repository

import com.example.data.local.db.dao.ContinueWatchingDao
import com.example.data.local.db.dao.EpisodeProgressDao
import com.example.data.local.db.dao.TitleMappingDao
import com.example.data.local.db.dao.WatchlistDao
import com.example.data.mapper.LibraryMapper.toDomain
import com.example.data.mapper.LibraryMapper.toEntity
import com.example.data.mapper.LibraryMapper.toWatchlistEntity
import com.example.domain.model.Anime
import com.example.domain.model.ContinueWatchingProgress
import com.example.domain.model.TitleMapping
import com.example.domain.model.WatchlistAnime
import com.example.domain.model.WatchlistStatus
import com.example.domain.repository.EpisodeProgress
import com.example.domain.repository.LibraryRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class LibraryRepositoryImpl(
  private val watchlistDao: WatchlistDao,
  private val continueWatchingDao: ContinueWatchingDao,
  private val titleMappingDao: TitleMappingDao,
  // 1.0.2: new — per-episode progress. Wiring (MainShell.kt, PlayerActivity.kt)
  // must pass database.episodeProgressDao(); see NOTES.md.
  private val episodeProgressDao: EpisodeProgressDao,
) : LibraryRepository {

  override fun observeWatchlist(): Flow<List<WatchlistAnime>> =
    watchlistDao.observeAll().map { entities -> entities.map { it.toDomain() } }

  override fun observeIsInWatchlist(animeId: Int): Flow<Boolean> =
    watchlistDao.observeIsInWatchlist(animeId)

  override suspend fun toggleWatchlist(anime: Anime): Boolean {
    val existing = watchlistDao.getByAnimeId(anime.id)
    return if (existing != null) {
      watchlistDao.deleteByAnimeId(anime.id)
      false
    } else {
      watchlistDao.upsert(anime.toWatchlistEntity())
      true
    }
  }

  override suspend fun removeFromWatchlist(animeId: Int) {
    watchlistDao.deleteByAnimeId(animeId)
  }

  // 1.0.5: library status. observe maps the stored raw name back to the
  // enum (unknown values fall back to PLANNING in fromRaw); the flow
  // emits null when the anime has no watchlist row at all.
  override fun observeWatchlistStatus(animeId: Int): Flow<WatchlistStatus?> =
    watchlistDao.observeLibraryStatus(animeId).map { it?.let(WatchlistStatus::fromRaw) }

  override suspend fun setWatchlistStatus(animeId: Int, status: WatchlistStatus) {
    watchlistDao.updateLibraryStatus(animeId, status.raw)
  }

  override suspend fun setEpisodeNotifications(animeId: Int, enabled: Boolean) {
    watchlistDao.updateNotifyEnabled(animeId, enabled)
  }

  override suspend fun updateLastKnownEpisode(animeId: Int, episode: Int) {
    watchlistDao.updateLastKnownEpisode(animeId, episode)
  }

  override fun observeContinueWatching(limit: Int): Flow<List<ContinueWatchingProgress>> =
    continueWatchingDao.observeRecent(limit).map { entities -> entities.map { it.toDomain() } }

  override fun observeAnimeProgress(animeId: Int): Flow<ContinueWatchingProgress?> =
    continueWatchingDao.observeForAnime(animeId).map { it?.toDomain() }

  override suspend fun saveWatchProgress(progress: ContinueWatchingProgress) {
    continueWatchingDao.upsert(progress.toEntity())
  }

  override suspend fun removeContinueWatching(animeId: Int) {
    continueWatchingDao.deleteByAnimeId(animeId)
  }

  override suspend fun clearContinueWatching() {
    continueWatchingDao.clearAll()
  }

  override suspend fun saveEpisodeProgress(progress: EpisodeProgress) {
    episodeProgressDao.upsert(progress.toEntity())
  }

  override fun observeEpisodeProgress(animeId: Int): Flow<List<EpisodeProgress>> =
    episodeProgressDao.observeForAnime(animeId).map { entities ->
      entities.map { it.toDomain() }
    }

  override fun observeEpisodeProgress(
    animeId: Int,
    seasonNumber: Int,
    episodeNumber: Int,
  ): Flow<EpisodeProgress?> =
    episodeProgressDao
      .observeEpisode(animeId, seasonNumber, episodeNumber)
      .map { it?.toDomain() }

  override suspend fun getHighestWatchedEpisode(animeId: Int): EpisodeProgress? =
    episodeProgressDao.getHighestWatchedEpisode(animeId)?.toDomain()

  override suspend fun removeEpisodeProgress(animeId: Int) {
    episodeProgressDao.deleteByAnimeId(animeId)
  }

  override suspend fun clearAllEpisodeProgress() {
    episodeProgressDao.clearAll()
  }

  override fun observeAllTitleMappings(): Flow<List<TitleMapping>> =
    titleMappingDao.observeAll().map { entities -> entities.map { it.toDomain() } }

  override fun observeMappingsForAnime(animeId: Int): Flow<List<TitleMapping>> =
    titleMappingDao.observeForAnime(animeId).map { entities -> entities.map { it.toDomain() } }

  override fun searchMappingsByPersianTitle(query: String): Flow<List<TitleMapping>> =
    titleMappingDao.searchByPersianTitle(query).map { entities -> entities.map { it.toDomain() } }

  override suspend fun saveTitleMapping(mapping: TitleMapping): Long =
    titleMappingDao.upsert(mapping.toEntity())

  override suspend fun deleteTitleMapping(id: Long) {
    titleMappingDao.deleteById(id)
  }

  override suspend fun getCombinedTitleCandidates(anime: Anime): List<String> {
    val mappings = titleMappingDao.getForAnime(anime.id)
    return buildList {
      mappings.forEach { mapping ->
        mapping.preferredSourceQuery?.takeIf { it.isNotBlank() }?.let(::add)
        mapping.persianTitle.takeIf { it.isNotBlank() }?.let(::add)
        mapping.englishTitle?.takeIf { it.isNotBlank() }?.let(::add)
        mapping.romajiTitle?.takeIf { it.isNotBlank() }?.let(::add)
      }
      addAll(anime.titleCandidates)
    }.distinct()
  }
}
