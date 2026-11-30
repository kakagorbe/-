package com.example.data.local.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.local.db.dao.ContinueWatchingDao
import com.example.data.local.db.dao.DownloadDao
import com.example.data.local.db.dao.TitleMappingDao
import com.example.data.local.db.dao.WatchlistDao
import com.example.data.local.db.entity.ContinueWatchingItemEntity
import com.example.data.local.db.entity.DownloadItemEntity
import com.example.data.local.db.entity.TitleMappingEntity
import com.example.data.local.db.entity.WatchlistItemEntity

@Database(
  entities =
    [
      WatchlistItemEntity::class,
      ContinueWatchingItemEntity::class,
      TitleMappingEntity::class,
      DownloadItemEntity::class,
    ],
  version = 2,
  exportSchema = false,
)
abstract class MehrAnimeDatabase : RoomDatabase() {

  abstract fun watchlistDao(): WatchlistDao

  abstract fun continueWatchingDao(): ContinueWatchingDao

  abstract fun titleMappingDao(): TitleMappingDao

  abstract fun downloadDao(): DownloadDao

  companion object {
    private const val DATABASE_NAME = "mehr_anime.db"

    val MIGRATION_1_2 =
      object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `downloads` (
              `id` TEXT NOT NULL,
              `animeId` INTEGER NOT NULL,
              `animeTitle` TEXT NOT NULL,
              `coverImageUrl` TEXT,
              `episodeNumber` INTEGER NOT NULL,
              `episodeTitle` TEXT NOT NULL,
              `qualityLabel` TEXT NOT NULL,
              `audioType` TEXT NOT NULL,
              `sourceName` TEXT NOT NULL,
              `streamUrl` TEXT NOT NULL,
              `referer` TEXT NOT NULL,
              `userAgent` TEXT NOT NULL,
              `localFilePath` TEXT,
              `downloadedBytes` INTEGER NOT NULL,
              `totalBytes` INTEGER NOT NULL,
              `progressPercent` INTEGER NOT NULL,
              `status` TEXT NOT NULL,
              `errorMessage` TEXT,
              `createdAtEpochMs` INTEGER NOT NULL,
              `updatedAtEpochMs` INTEGER NOT NULL,
              PRIMARY KEY(`id`)
            )
            """.trimIndent()
          )
          db.execSQL("CREATE INDEX IF NOT EXISTS `index_downloads_animeId` ON `downloads` (`animeId`)")
          db.execSQL("CREATE INDEX IF NOT EXISTS `index_downloads_status` ON `downloads` (`status`)")
        }
      }

    @Volatile private var instance: MehrAnimeDatabase? = null

    fun getInstance(context: Context): MehrAnimeDatabase {
      return instance
        ?: synchronized(this) {
          instance
            ?: Room.databaseBuilder(
                context.applicationContext,
                MehrAnimeDatabase::class.java,
                DATABASE_NAME,
              )
              .addMigrations(MIGRATION_1_2)
              .build()
              .also { instance = it }
        }
    }
  }
}
