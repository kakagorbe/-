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
  // 1.0.5: library status, stored as the WatchlistStatus raw name
  // ("WATCHING", "COMPLETED", ...). Added by MIGRATION_4_5 with
  // DEFAULT 'PLANNING', so rows saved before 1.0.5 read as planning.
  val libraryStatus: String = "PLANNING",
  val addedAtEpochMs: Long = System.currentTimeMillis(),
)
