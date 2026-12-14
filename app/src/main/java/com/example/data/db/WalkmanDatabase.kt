package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        UserPlaylistEntity::class,
        TrackBookmarkEntity::class,
        TrackTagOverrideEntity::class,
        TrackPlayStatEntity::class,
        CachedLyricsEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class WalkmanDatabase : RoomDatabase() {
    abstract fun walkmanDao(): WalkmanDao

    companion object {
        @Volatile
        private var instance: WalkmanDatabase? = null

        fun getInstance(context: Context): WalkmanDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    WalkmanDatabase::class.java,
                    "walkman_library.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
