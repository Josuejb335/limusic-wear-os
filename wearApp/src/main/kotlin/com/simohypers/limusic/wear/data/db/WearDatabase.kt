package com.simohypers.limusic.wear.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        WearPlaylistEntity::class,
        WearSongEntity::class,
        WearPlaylistSongCrossRef::class,
        WearStreamCacheEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class WearDatabase : RoomDatabase() {
    abstract fun wearDao(): WearDao

    companion object {
        @Volatile
        private var instance: WearDatabase? = null

        fun get(context: Context): WearDatabase =
            instance ?: synchronized(this) {
                instance ?: Room
                    .databaseBuilder(context.applicationContext, WearDatabase::class.java, "limusic_wear.db")
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instance = it }
            }
    }
}
