package com.example.data.local.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.local.db.entity.DownloadItemEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface DownloadDao {

  @Query("SELECT * FROM downloads ORDER BY updatedAtEpochMs DESC")
  fun observeAllDownloads(): Flow<List<DownloadItemEntity>>

  @Query("SELECT * FROM downloads WHERE id = :id LIMIT 1")
  suspend fun getById(id: String): DownloadItemEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(item: DownloadItemEntity)

  @Query(
    "UPDATE downloads SET downloadedBytes = :downloadedBytes, totalBytes = :totalBytes, progressPercent = :progressPercent, status = :status, localFilePath = :localFilePath, updatedAtEpochMs = :updatedAt WHERE id = :id"
  )
  suspend fun updateProgress(
    id: String,
    downloadedBytes: Long,
    totalBytes: Long,
    progressPercent: Int,
    status: String,
    localFilePath: String?,
    updatedAt: Long = System.currentTimeMillis(),
  )

  @Query(
    "UPDATE downloads SET status = :status, localFilePath = :localFilePath, errorMessage = :errorMessage, updatedAtEpochMs = :updatedAt WHERE id = :id"
  )
  suspend fun updateStatus(
    id: String,
    status: String,
    localFilePath: String? = null,
    errorMessage: String? = null,
    updatedAt: Long = System.currentTimeMillis(),
  )

  @Query("DELETE FROM downloads WHERE id = :id")
  suspend fun deleteById(id: String)

  @Query("SELECT * FROM downloads")
  suspend fun getAllOnce(): List<DownloadItemEntity>

  @Query("DELETE FROM downloads")
  suspend fun deleteAll()
}
