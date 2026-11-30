package com.example.data.local.db.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
  tableName = "downloads",
  indices = [Index(value = ["animeId"]), Index(value = ["status"])],
)
data class DownloadItemEntity(
  @PrimaryKey val id: String,
  val animeId: Int,
  val animeTitle: String,
  val coverImageUrl: String?,
  val episodeNumber: Int,
  val episodeTitle: String,
  val qualityLabel: String,
  val audioType: String,
  val sourceName: String,
  val streamUrl: String,
  val referer: String,
  val userAgent: String,
  val localFilePath: String?,
  val downloadedBytes: Long,
  val totalBytes: Long,
  val progressPercent: Int,
  val status: String,
  val errorMessage: String?,
  val createdAtEpochMs: Long,
  val updatedAtEpochMs: Long,
)
