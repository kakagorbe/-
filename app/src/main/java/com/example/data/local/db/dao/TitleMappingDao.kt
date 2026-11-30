package com.example.data.local.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.local.db.entity.TitleMappingEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TitleMappingDao {

  @Query("SELECT * FROM title_mappings ORDER BY updatedAtEpochMs DESC")
  fun observeAll(): Flow<List<TitleMappingEntity>>

  @Query("SELECT * FROM title_mappings WHERE animeId = :animeId ORDER BY updatedAtEpochMs DESC")
  fun observeForAnime(animeId: Int): Flow<List<TitleMappingEntity>>

  @Query("SELECT * FROM title_mappings WHERE animeId = :animeId ORDER BY updatedAtEpochMs DESC")
  suspend fun getForAnime(animeId: Int): List<TitleMappingEntity>

  // LIKE wildcards in the query are escaped (\, %, _) with ESCAPE '\', so a
  // user query can never act as a wildcard; a blank query matches nothing
  // (never the whole table). Escaping is done in SQL (replace, innermost
  // first) so callers keep passing the raw query text.
  @Query(
    "SELECT * FROM title_mappings WHERE length(trim(:query)) > 0 AND persianTitle LIKE '%' || replace(replace(replace(:query, '\\', '\\\\'), '%', '\\%'), '_', '\\_') || '%' ESCAPE '\\' ORDER BY updatedAtEpochMs DESC"
  )
  fun searchByPersianTitle(query: String): Flow<List<TitleMappingEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(mapping: TitleMappingEntity): Long

  @Query("DELETE FROM title_mappings WHERE id = :id")
  suspend fun deleteById(id: Long)
}
