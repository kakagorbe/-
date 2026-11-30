package com.example.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.domain.model.ContinueWatchingProgress
import com.example.domain.model.WatchlistAnime
import com.example.domain.repository.LibraryRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class LibraryViewModel(
  private val libraryRepository: LibraryRepository,
) : ViewModel() {

  val watchlist: StateFlow<List<WatchlistAnime>> =
    libraryRepository.observeWatchlist().stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = emptyList(),
    )

  val continueWatching: StateFlow<List<ContinueWatchingProgress>> =
    libraryRepository.observeContinueWatching(limit = 50).stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = emptyList(),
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
