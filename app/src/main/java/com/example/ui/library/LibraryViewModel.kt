package com.example.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.domain.model.ContinueWatchingProgress
import com.example.domain.model.WatchlistAnime
import com.example.domain.repository.LibraryRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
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

  // Null until the first database emission arrives, so the UI can show a
  // shimmer instead of a false empty state on first load.
  val watchlist: StateFlow<List<WatchlistAnime>?> =
    combine(
        libraryRepository.observeWatchlist(),
        _sortMode,
      ) { list, mode ->
        when (mode) {
          LibrarySortMode.TITLE -> list.sortedBy { it.title.lowercase() }
          LibrarySortMode.RECENTLY_ADDED -> list.sortedByDescending { it.addedAtEpochMs }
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
        when (mode) {
          LibrarySortMode.TITLE -> list.sortedBy { it.animeTitle.lowercase() }
          LibrarySortMode.RECENTLY_ADDED -> list.sortedByDescending { it.updatedAtEpochMs }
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
