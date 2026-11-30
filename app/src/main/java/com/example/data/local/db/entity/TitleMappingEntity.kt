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
  val updatedAtEpochMs: Long = System.currentTimeMillis(),
)
