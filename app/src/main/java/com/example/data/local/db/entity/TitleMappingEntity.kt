package com.example.data.local.db.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
  tableName = "title_mappings",
  indices = [Index(value = ["animeId"]), Index(value = ["persianTitle"])],
)
data class TitleMappingEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val animeId: Int,
  val persianTitle: String,
  val englishTitle: String? = null,
  val romajiTitle: String? = null,
  val preferredSourceQuery: String? = null,
  /**
   * 1.0.11: the Filmjoo page slug for this anime (e.g.
   * "the-last-naruto-the-movie"), persisted at search time so the
   * details page can recover the title from the media page after a
   * process restart (see AnimeRepositoryImpl.filmjooDetailsFromSlug).
   * Null for manual mappings and for non-Filmjoo titles.
   */
  val filmjooSlug: String? = null,
  val updatedAtEpochMs: Long = System.currentTimeMillis(),
)
