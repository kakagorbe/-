package com.example.data.local.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "continue_watching_items")
data class ContinueWatchingItemEntity(
  @PrimaryKey val animeId: Int,
  val animeTitle: String,
  val coverImageUrl: String?,
  val episodeNumber: Int,
  val episodeTitle: String,
  val positionMs: Long,
  val durationMs: Long,
  val lastAudioType: String,
  val lastSourceName: String?,
  val updatedAtEpochMs: Long = System.currentTimeMillis(),
)
