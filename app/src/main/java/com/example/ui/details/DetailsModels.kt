package com.example.ui.details

import com.example.data.remote.streaming.ResolvedStreamsResult
import com.example.data.remote.streaming.StreamAudioType
import com.example.domain.model.Anime
import com.example.domain.model.ContinueWatchingProgress
import com.example.domain.model.DownloadItem
import com.example.domain.model.Episode

data class SeasonTabOption(
  val animeId: Int,
  val seasonIndex: Int,
  val subtitle: String? = null,
)

sealed interface DownloadFeedbackEvent {
  data class Started(val episodeNumber: Int) : DownloadFeedbackEvent

  data object NoDirectLink : DownloadFeedbackEvent
}

sealed interface StreamResolutionState {
  data object Idle : StreamResolutionState

  data class Resolving(
    val episodeNumber: Int,
    val audioType: StreamAudioType,
  ) : StreamResolutionState

  data class Resolved(
    val anime: Anime,
    val episode: Episode,
    val audioType: StreamAudioType,
    val result: ResolvedStreamsResult,
  ) : StreamResolutionState

  data class Failed(
    val message: String,
    val anime: Anime,
    val episode: Episode,
    val audioType: StreamAudioType,
  ) : StreamResolutionState
}

/** Shown when an episode has both a sub and a dub link: the user picks one. */
data class AudioChoiceDialog(
  val episode: Episode,
  val subResult: ResolvedStreamsResult,
  val dubResult: ResolvedStreamsResult,
)

sealed interface DetailsUiState {
  data object Loading : DetailsUiState

  data class Error(val message: String) : DetailsUiState

  data class Success(
    val anime: Anime,
    val isInWatchlist: Boolean = false,
    val continueProgress: ContinueWatchingProgress? = null,
    val seasonTabs: List<SeasonTabOption> = emptyList(),
    val selectedSeasonAnimeId: Int = anime.id,
    val episodeDownloads: Map<Int, DownloadItem> = emptyMap(),
    val audioChoiceDialog: AudioChoiceDialog? = null,
  ) : DetailsUiState
}
