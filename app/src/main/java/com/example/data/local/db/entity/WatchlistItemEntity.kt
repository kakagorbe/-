package com.example.data.local.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "watchlist_items")
data class WatchlistItemEntity(
  @PrimaryKey val animeId: Int,
  val title: String,
  val romajiTitle: String,
  val englishTitle: String?,
  val coverImageUrl: String?,
  val bannerImageUrl: String?,
  val averageScore: Int?,
  val episodesCount: Int?,
  val format: String,
  val status: String,
  val genresCsv: String,
  val notifyNewEpisodes: Boolean = true,
  val lastKnownAiredEpisode: Int = 0,
  val addedAtEpochMs: Long = System.currentTimeMillis(),
)
