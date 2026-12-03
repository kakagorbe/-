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
