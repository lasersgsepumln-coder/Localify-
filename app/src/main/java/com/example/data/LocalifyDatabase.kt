package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        MediaItemEntity::class,
        PlaylistEntity::class,
        PlaylistTrackCrossRef::class,
        LinkedFolderEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class LocalifyDatabase : RoomDatabase() {
    abstract fun localifyDao(): LocalifyDao

    companion object {
        @Volatile
        private var INSTANCE: LocalifyDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `linked_folders` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `uriString` TEXT NOT NULL,
                        `label` TEXT NOT NULL,
                        `lastScannedAt` INTEGER NOT NULL,
                        `mediaCount` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_linked_folders_uriString` ON `linked_folders` (`uriString`)"
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `media_items` ADD COLUMN `mediaCategory` TEXT NOT NULL DEFAULT 'MUSIC'")
                db.execSQL("ALTER TABLE `media_items` ADD COLUMN `categoryLocked` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `media_items` ADD COLUMN `lrcContent` TEXT NOT NULL DEFAULT ''")
                // Properly reclassify existing rows using the new smart rule:
                // All video files -> VIDEO; audio-only marked as podcast -> PODCAST; rest -> MUSIC.
                db.execSQL(
                    """
                    UPDATE `media_items`
                    SET `mediaCategory` = CASE
                        WHEN `isVideo` = 1 THEN 'VIDEO'
                        WHEN `isPodcast` = 1 THEN 'PODCAST'
                        ELSE 'MUSIC'
                    END,
                    `isPodcast` = CASE
                        WHEN `isVideo` = 1 THEN 0
                        ELSE `isPodcast`
                    END
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `playlists` ADD COLUMN `coverPath` TEXT")
            }
        }

        fun getInstance(context: Context): LocalifyDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    LocalifyDatabase::class.java,
                    "localify.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
