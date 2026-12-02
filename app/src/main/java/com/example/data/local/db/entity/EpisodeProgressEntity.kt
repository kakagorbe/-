package com.example.data.local.db.entity

import androidx.room.Entity
import androidx.room.Index

/**
 * 1.0.2: per-episode playback progress — one row per (anime, season, episode).
 *
 * This is a NEW table, separate from `continue_watching_items`: the home
 * screen's "continue watching" section keeps one row per anime, while the
 * details screen reads this table to show "ادامه پخش + X٪" next to each
 * episode and to know up to which episode was last watched. Episode numbers
 * repeat across seasons, so the composite primary key is the whole triple.
 */
@Entity(
  tableName = "episode_progress",
  primaryKeys = ["animeId", "seasonNumber", "episodeNumber"],
  indices = [
    Index(value = ["animeId"]),
    Index(value = ["animeId", "updatedAtEpochMs"]),
  ],
)
data class EpisodeProgressEntity(
  val animeId: Int,
  val seasonNumber: Int,
  val episodeNumber: Int,
  val positionMs: Long,
  val durationMs: Long,
  val updatedAtEpochMs: Long = System.currentTimeMillis(),
)
