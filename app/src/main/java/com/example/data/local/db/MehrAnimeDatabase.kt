package com.example.data.local.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.local.db.dao.BrokenLinkReportDao
import com.example.data.local.db.dao.ContinueWatchingDao
import com.example.data.local.db.dao.DownloadDao
import com.example.data.local.db.dao.EpisodeProgressDao
import com.example.data.local.db.dao.TitleMappingDao
import com.example.data.local.db.dao.WatchlistDao
import com.example.data.local.db.entity.BrokenLinkReportEntity
import com.example.data.local.db.entity.ContinueWatchingItemEntity
import com.example.data.local.db.entity.DownloadItemEntity
import com.example.data.local.db.entity.EpisodeProgressEntity
import com.example.data.local.db.entity.TitleMappingEntity
import com.example.data.local.db.entity.WatchlistItemEntity

@Database(
  entities =
    [
      WatchlistItemEntity::class,
      ContinueWatchingItemEntity::class,
      TitleMappingEntity::class,
      DownloadItemEntity::class,
      // 1.0.2: per-episode playback progress (new table).
      EpisodeProgressEntity::class,
      // 1.0.2: "broken link" reports (new table, local only).
      BrokenLinkReportEntity::class,
    ],
  version = 7,
  exportSchema = false,
)
abstract class MehrAnimeDatabase : RoomDatabase() {

  abstract fun watchlistDao(): WatchlistDao

  abstract fun continueWatchingDao(): ContinueWatchingDao

  abstract fun titleMappingDao(): TitleMappingDao

  abstract fun downloadDao(): DownloadDao

  // 1.0.2: per-episode progress DAO.
  abstract fun episodeProgressDao(): EpisodeProgressDao

  // 1.0.2: "broken link" reports DAO.
  abstract fun brokenLinkReportDao(): BrokenLinkReportDao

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

    /**
     * 1.0.2: adds the new `episode_progress` table only. This is the safe
     * migration shape for this app: it touches no existing table and deletes
     * no data — users upgrading from v2 keep their watchlist, continue
     * watching, title mappings and downloads untouched, and the new table
     * simply starts empty. (A destructive fallback was deliberately NOT
     * used: losing the library on upgrade would be worse than a new empty
     * table.) Follows the same CREATE TABLE IF NOT EXISTS + index style as
     * MIGRATION_1_2.
     */
    val MIGRATION_2_3 =
      object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `episode_progress` (
              `animeId` INTEGER NOT NULL,
              `seasonNumber` INTEGER NOT NULL,
              `episodeNumber` INTEGER NOT NULL,
              `positionMs` INTEGER NOT NULL,
              `durationMs` INTEGER NOT NULL,
              `updatedAtEpochMs` INTEGER NOT NULL,
              PRIMARY KEY(`animeId`, `seasonNumber`, `episodeNumber`)
            )
            """.trimIndent()
          )
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_episode_progress_animeId` " +
              "ON `episode_progress` (`animeId`)"
          )
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_episode_progress_animeId_updatedAtEpochMs` " +
              "ON `episode_progress` (`animeId`, `updatedAtEpochMs`)"
          )
        }
      }

    /**
     * 1.0.2: adds the new `broken_link_reports` table only. Same safe shape
     * as MIGRATION_2_3: it touches no existing table and deletes no data —
     * users upgrading from v3 keep everything, and the new table simply
     * starts empty.
     */
    val MIGRATION_3_4 =
      object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `broken_link_reports` (
              `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
              `animeId` INTEGER NOT NULL,
              `animeTitle` TEXT NOT NULL,
              `seasonNumber` INTEGER,
              `episodeNumber` INTEGER NOT NULL,
              `sourceName` TEXT,
              `streamUrl` TEXT,
              `reportedAtEpochMs` INTEGER NOT NULL
            )
            """.trimIndent()
          )
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_broken_link_reports_animeId` " +
              "ON `broken_link_reports` (`animeId`)"
          )
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_broken_link_reports_reportedAtEpochMs` " +
              "ON `broken_link_reports` (`reportedAtEpochMs`)"
          )
        }
      }

    /**
     * 1.0.5: adds the `libraryStatus` column to `watchlist_items` only.
     * The FIRST ALTER on an existing table: MIGRATION_2_3 / MIGRATION_3_4
     * only CREATE TABLE new tables and never ALTER one. Same incremental
     * pattern otherwise — one additive ALTER TABLE, no table is rebuilt
     * and no row is deleted — users upgrading from v4 keep their whole
     * watchlist, and every existing row reads as 'PLANNING' (the NOT
     * NULL DEFAULT). No destructive fallback is used anywhere: losing
     * the library on upgrade would be worse than a default status.
     */
    val MIGRATION_4_5 =
      object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL(
            "ALTER TABLE `watchlist_items` " +
              "ADD COLUMN `libraryStatus` TEXT NOT NULL DEFAULT 'PLANNING'"
          )
        }
      }

    /**
     * 1.0.11: adds the `filmjooSlug` column to `title_mappings` only.
     * Same incremental pattern as MIGRATION_4_5 — one additive ALTER
     * TABLE, no table is rebuilt and no row is deleted — users
     * upgrading from v5 keep their whole library, and every existing
     * row reads as null (no slug saved yet; the next search saves one).
     * No destructive fallback is used anywhere: losing the library on
     * upgrade would be worse than a null column.
     */
    val MIGRATION_5_6 =
      object : Migration(5, 6) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL(
            "ALTER TABLE `title_mappings` ADD COLUMN `filmjooSlug` TEXT"
          )
        }
      }

    /**
     * 1.0.70: adds the `subtitleUrl` column to `downloads` only.
     * Same incremental pattern as MIGRATION_5_6 — one additive ALTER
     * TABLE, no table is rebuilt and no row is deleted — users
     * upgrading from v6 keep their whole library and their downloads,
     * and every existing row reads as null (no separate subtitle saved
     * yet; the next enqueue saves one). No destructive fallback is
     * used anywhere: losing the library on upgrade would be worse
     * than a null column.
     */
    val MIGRATION_6_7 =
      object : Migration(6, 7) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL(
            "ALTER TABLE `downloads` ADD COLUMN `subtitleUrl` TEXT"
          )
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
              .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7)
              .build()
              .also { instance = it }
        }
    }
  }
}
