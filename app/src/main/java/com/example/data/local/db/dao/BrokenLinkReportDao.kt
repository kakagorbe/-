package com.example.data.local.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.example.data.local.db.entity.BrokenLinkReportEntity
import kotlinx.coroutines.flow.Flow

/**
 * 1.0.2: "broken link" reports (table `broken_link_reports`).
 * Reports are stored locally only — there is no server and no admin view
 * yet. The read/delete methods exist so a future management/export screen
 * (or a future sync) can use them; today only [insert] is called, from
 * [com.example.domain.repository.AnimeRepository.reportBrokenLink].
 */
@Dao
interface BrokenLinkReportDao {

  @Insert
  suspend fun insert(report: BrokenLinkReportEntity): Long

  @Query("SELECT * FROM broken_link_reports ORDER BY reportedAtEpochMs DESC")
  fun observeAll(): Flow<List<BrokenLinkReportEntity>>

  @Query("SELECT * FROM broken_link_reports ORDER BY reportedAtEpochMs DESC")
  suspend fun getAll(): List<BrokenLinkReportEntity>

  @Query("DELETE FROM broken_link_reports WHERE id = :id")
  suspend fun deleteById(id: Long)
}
