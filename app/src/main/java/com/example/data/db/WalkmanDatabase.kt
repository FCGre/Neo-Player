package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        UserPlaylistEntity::class,
        TrackBookmarkEntity::class,
        TrackTagOverrideEntity::class,
        TrackPlayStatEntity::class,
        CachedLyricsEntity::class,
        CachedTrackEntity::class,
        CachedTrackFtsEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class WalkmanDatabase : RoomDatabase() {
    abstract fun walkmanDao(): WalkmanDao

    companion object {
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `cached_tracks` (
                        `id` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `artist` TEXT NOT NULL,
                        `album` TEXT NOT NULL,
                        `uri` TEXT NOT NULL,
                        `durationMs` INTEGER NOT NULL,
                        `formatLabel` TEXT NOT NULL,
                        `sampleRateHz` INTEGER NOT NULL,
                        `bitDepth` INTEGER NOT NULL,
                        `bitrateKbps` INTEGER NOT NULL,
                        `channels` INTEGER NOT NULL,
                        `isLossless` INTEGER NOT NULL,
                        `artworkUri` TEXT,
                        `folderName` TEXT NOT NULL,
                        `replayGainDb` REAL,
                        `albumArtist` TEXT NOT NULL,
                        `genre` TEXT NOT NULL,
                        `year` TEXT NOT NULL,
                        `trackNumber` TEXT NOT NULL,
                        `composer` TEXT NOT NULL,
                        `comment` TEXT NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE VIRTUAL TABLE IF NOT EXISTS `cached_tracks_fts`
                    USING FTS4(
                        `title` TEXT NOT NULL,
                        `artist` TEXT NOT NULL,
                        `album` TEXT NOT NULL,
                        `genre` TEXT NOT NULL,
                        `folderName` TEXT NOT NULL,
                        content=`cached_tracks`
                    )
                    """.trimIndent()
                )
            }
        }

        @Volatile
        private var instance: WalkmanDatabase? = null

        fun getInstance(context: Context): WalkmanDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    WalkmanDatabase::class.java,
                    "walkman_library.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
