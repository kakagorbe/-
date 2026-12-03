package com.example.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.remote.streaming.SourceIds
import com.example.domain.model.ContinueWatchingProgress
import com.example.domain.model.WatchlistAnime
import com.example.domain.model.WatchlistStatus
import com.example.domain.repository.LibraryRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class LibrarySortMode {
  TITLE,
  RECENTLY_ADDED,
}

class LibraryViewModel(
  private val libraryRepository: LibraryRepository,
) : ViewModel() {

  private val _sortMode = MutableStateFlow(LibrarySortMode.RECENTLY_ADDED)
  val sortMode: StateFlow<LibrarySortMode> = _sortMode.asStateFlow()

  fun setSortMode(mode: LibrarySortMode) {
    _sortMode.value = mode
  }

  // 1.0.5: library-status filter. Null = "all statuses" (the old
  // unfiltered list). The filter survives rotation via the ViewModel,
  // like the sort mode; it is not persisted — reopening the library
  // always starts unfiltered.
  private val _statusFilter = MutableStateFlow<WatchlistStatus?>(null)
  val statusFilter: StateFlow<WatchlistStatus?> = _statusFilter.asStateFlow()

  fun setStatusFilter(status: WatchlistStatus?) {
    _statusFilter.value = status
  }

  // Raw watchlist, shared by the filtered list and the per-status
  // counts below so the database is observed once, not twice.
  private val rawWatchlist: StateFlow<List<WatchlistAnime>?> =
    libraryRepository.observeWatchlist()
      // 1.0.17: adult titles never appear in the library (list or counts).
      .map { list ->
        list?.filter {
          SourceIds.kindOf(it.animeId) != SourceIds.SourceKind.HANIME
        }
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = null,
      )

  /** Per-status counts of the whole watchlist (ignores the active filter). */
  val statusCounts: StateFlow<Map<WatchlistStatus, Int>> =
    rawWatchlist
      .map { list -> list.orEmpty().groupingBy { it.libraryStatus }.eachCount() }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyMap(),
      )

  // Null until the first database emission arrives, so the UI can show a
  // shimmer instead of a false empty state on first load.
  val watchlist: StateFlow<List<WatchlistAnime>?> =
    combine(
        rawWatchlist,
        _sortMode,
        _statusFilter,
      ) { list, mode, filter ->
        val filtered =
          if (list == null) null
          else if (filter == null) list
          else list.filter { it.libraryStatus == filter }
        when {
          filtered == null -> null
          mode == LibrarySortMode.TITLE -> filtered.sortedBy { it.title.lowercase() }
          else -> filtered.sortedByDescending { it.addedAtEpochMs }
        }
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = null,
      )

  val continueWatching: StateFlow<List<ContinueWatchingProgress>?> =
    combine(
        libraryRepository.observeContinueWatching(limit = 50),
        _sortMode,
      ) { list, mode ->
        // 1.0.17: adult titles never appear in the library history.
        val normal =
          list.filter {
            SourceIds.kindOf(it.animeId) != SourceIds.SourceKind.HANIME
          }
        when (mode) {
          LibrarySortMode.TITLE -> normal.sortedBy { it.animeTitle.lowercase() }
          LibrarySortMode.RECENTLY_ADDED -> normal.sortedByDescending { it.updatedAtEpochMs }
        }
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = null,
      )

  fun removeFromWatchlist(animeId: Int) {
    viewModelScope.launch {
      libraryRepository.removeFromWatchlist(animeId)
    }
  }

  // 1.0.20: library progress rings — completed-episode counts per anime.
  // The count is the number of DISTINCT (season, episode) rows whose
  // position passed WATCHED_THRESHOLD_PERCENT (EpisodeProgress.isCompleted)
  // — the same read-time cut-off as the details episode tick. One
  // observeEpisodeProgress flow per anime id currently in the watchlist
  // or the history; an anime with no episode-progress rows at all is
  // absent from the map, and the UI draws no ring for it (never a fake
  // 0% or 100%). No new repository/DAO method — only the existing
  // observeEpisodeProgress(animeId) is surfaced here.
  val episodeProgressCounts: StateFlow<Map<Int, Int>> =
    combine(rawWatchlist, continueWatching) { watchlist, history ->
        val ids = LinkedHashSet<Int>()
        watchlist.orEmpty().forEach { ids += it.animeId }
        history.orEmpty().forEach { ids += it.animeId }
        ids.toList()
      }
      .flatMapLatest { ids ->
        if (ids.isEmpty()) {
          flowOf(emptyMap())
        } else {
          combine(
            ids.map { id ->
              libraryRepository.observeEpisodeProgress(id).map { rows ->
                id to
                  rows.filter { it.isCompleted }
                    .distinctBy { it.seasonNumber to it.episodeNumber }
                    .size
              }
            }
          ) { pairs ->
            pairs.toMap()
          }
        }
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyMap(),
      )

  // 1.0.20: known total episode counts per anime id, from the watchlist
  // rows (episodesCount saved at add time). The history items carry no
  // total themselves, so their rings read the total from this map; an
  // anime that is not in the watchlist (or has no known total) gets no
  // ring. Lives on rawWatchlist, not the filtered list, so an active
  // status filter can never hide a history ring.
  val totalEpisodesById: StateFlow<Map<Int, Int>> =
    rawWatchlist
      .map { list ->
        list.orEmpty().mapNotNull { item ->
          item.episodesCount?.takeIf { it > 0 }?.let { item.animeId to it }
        }.toMap()
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyMap(),
      )

  fun removeFromHistory(animeId: Int) {
    viewModelScope.launch {
      libraryRepository.removeContinueWatching(animeId)
    }
  }

  fun clearWatchHistory() {
    viewModelScope.launch {
      libraryRepository.clearContinueWatching()
    }
  }

  class Factory(private val libraryRepository: LibraryRepository) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      if (modelClass.isAssignableFrom(LibraryViewModel::class.java)) {
        return LibraryViewModel(libraryRepository) as T
      }
      throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
  }
}
