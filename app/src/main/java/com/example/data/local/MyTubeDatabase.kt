package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        VideoCacheEntity::class,
        ApiResponseCacheEntity::class,
        WatchHistoryEntity::class,
        SavedVideoEntity::class,
        SearchHistoryEntity::class,
        InterestSignalEntity::class,
        NotInterestedEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class MyTubeDatabase : RoomDatabase() {
    abstract fun videoCacheDao(): VideoCacheDao
    abstract fun apiResponseCacheDao(): ApiResponseCacheDao
    abstract fun watchHistoryDao(): WatchHistoryDao
    abstract fun savedVideoDao(): SavedVideoDao
    abstract fun searchHistoryDao(): SearchHistoryDao
    abstract fun personalizationDao(): PersonalizationDao

    companion object {
        @Volatile
        private var INSTANCE: MyTubeDatabase? = null

        fun getInstance(context: Context): MyTubeDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    MyTubeDatabase::class.java,
                    "mytube_local.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
