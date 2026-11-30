package com.example.ui.downloads

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.domain.model.DownloadItem
import com.example.domain.model.DownloadStatus
import com.example.domain.repository.DownloadRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class DownloadsUiState(
  val downloading: List<DownloadItem> = emptyList(),
  val paused: List<DownloadItem> = emptyList(),
  val completed: List<DownloadItem> = emptyList(),
  val totalStorageBytes: Long = 0L,
) {
  val isEmpty: Boolean
    get() = downloading.isEmpty() && paused.isEmpty() && completed.isEmpty()
}

class DownloadsViewModel(
  private val downloadRepository: DownloadRepository,
) : ViewModel() {

  val uiState: StateFlow<DownloadsUiState> =
    downloadRepository
      .observeAllDownloads()
      .map { items ->
        val diskBytes =
          withContext(Dispatchers.IO) { downloadRepository.getTotalDownloadedBytes() }
        val dbBytes = items.sumOf { it.downloadedBytes.coerceAtLeast(0L) }
        DownloadsUiState(
          downloading = items.filter { it.status == DownloadStatus.DOWNLOADING },
          paused =
            items.filter {
              it.status == DownloadStatus.PAUSED || it.status == DownloadStatus.FAILED
            },
          completed = items.filter { it.status == DownloadStatus.COMPLETED },
          totalStorageBytes = maxOf(diskBytes, dbBytes),
        )
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DownloadsUiState(),
      )

  fun pauseDownload(downloadId: String) {
    viewModelScope.launch { downloadRepository.pauseDownload(downloadId) }
  }

  fun resumeDownload(downloadId: String) {
    viewModelScope.launch { downloadRepository.resumeDownload(downloadId) }
  }

  fun deleteDownload(downloadId: String) {
    viewModelScope.launch { downloadRepository.deleteDownload(downloadId) }
  }

  fun clearAllDownloads() {
    viewModelScope.launch { downloadRepository.clearAllDownloads() }
  }

  class Factory(private val downloadRepository: DownloadRepository) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      if (modelClass.isAssignableFrom(DownloadsViewModel::class.java)) {
        return DownloadsViewModel(downloadRepository) as T
      }
      throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
  }
}
