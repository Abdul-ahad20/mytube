package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface VideoCacheDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVideos(videos: List<VideoCacheEntity>)

    @Query("SELECT * FROM video_cache WHERE id IN (:ids)")
    suspend fun getVideosByIds(ids: List<String>): List<VideoCacheEntity>

    @Query("SELECT * FROM video_cache WHERE id = :id LIMIT 1")
    suspend fun getVideoById(id: String): VideoCacheEntity?

    @Query("SELECT * FROM video_cache ORDER BY cachedAt DESC LIMIT :limit")
    suspend fun getRecentCachedVideos(limit: Int = 200): List<VideoCacheEntity>

    @Query("SELECT * FROM video_cache ORDER BY cachedAt DESC LIMIT :limit")
    fun observeRecentCachedVideos(limit: Int = 200): Flow<List<VideoCacheEntity>>

    @Query("DELETE FROM video_cache WHERE cachedAt < :olderThanMillis")
    suspend fun pruneOldCache(olderThanMillis: Long)
}

@Dao
interface ApiResponseCacheDao {
    @Query("SELECT * FROM api_response_cache WHERE cacheKey = :key LIMIT 1")
    suspend fun getCache(key: String): ApiResponseCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCache(entry: ApiResponseCacheEntity)

    @Query("DELETE FROM api_response_cache")
    suspend fun clearAll()
}

@Dao
interface WatchHistoryDao {
    @Query("SELECT * FROM watch_history ORDER BY lastWatchedAt DESC")
    fun observeHistory(): Flow<List<WatchHistoryEntity>>

    @Query("SELECT * FROM watch_history ORDER BY lastWatchedAt DESC LIMIT :limit")
    suspend fun getHistorySnapshot(limit: Int = 100): List<WatchHistoryEntity>

    @Query("SELECT * FROM watch_history WHERE videoId = :videoId LIMIT 1")
    suspend fun getEntry(videoId: String): WatchHistoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: WatchHistoryEntity)

    @Query("UPDATE watch_history SET positionSeconds = :positionSeconds, lastWatchedAt = :timestamp WHERE videoId = :videoId")
    suspend fun updatePosition(videoId: String, positionSeconds: Long, timestamp: Long)

    @Query("DELETE FROM watch_history WHERE videoId = :videoId")
    suspend fun deleteById(videoId: String)

    @Query("DELETE FROM watch_history")
    suspend fun clearAll()
}

@Dao
interface SavedVideoDao {
    @Query("SELECT * FROM saved_videos WHERE isSaved = 1 ORDER BY updatedAt DESC")
    fun observeSavedVideos(): Flow<List<SavedVideoEntity>>

    @Query("SELECT * FROM saved_videos WHERE isLiked = 1 ORDER BY updatedAt DESC")
    fun observeLikedVideos(): Flow<List<SavedVideoEntity>>

    @Query("SELECT * FROM saved_videos")
    fun observeAllMarks(): Flow<List<SavedVideoEntity>>

    @Query("SELECT * FROM saved_videos WHERE videoId = :videoId LIMIT 1")
    suspend fun getById(videoId: String): SavedVideoEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: SavedVideoEntity)

    @Query("UPDATE saved_videos SET isSaved = 0 WHERE videoId = :videoId")
    suspend fun removeSaved(videoId: String)

    @Query("DELETE FROM saved_videos WHERE isSaved = 0 AND isLiked = 0")
    suspend fun cleanupUnmarked()

    @Query("DELETE FROM saved_videos")
    suspend fun clearAll()
}

@Dao
interface SearchHistoryDao {
    @Query("SELECT * FROM search_history ORDER BY timestamp DESC LIMIT :limit")
    fun observeRecent(limit: Int = 20): Flow<List<SearchHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: SearchHistoryEntity)

    @Query("DELETE FROM search_history WHERE normalizedQuery = :normalizedQuery")
    suspend fun deleteByNormalizedQuery(normalizedQuery: String)

    @Query("DELETE FROM search_history")
    suspend fun clearAll()
}

@Dao
interface PersonalizationDao {
    @Query("SELECT * FROM interest_signals ORDER BY score DESC")
    fun observeSignals(): Flow<List<InterestSignalEntity>>

    @Query("SELECT * FROM interest_signals ORDER BY score DESC")
    suspend fun getSignalsSnapshot(): List<InterestSignalEntity>

    @Query("SELECT * FROM interest_signals WHERE `key` = :key LIMIT 1")
    suspend fun getSignal(key: String): InterestSignalEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSignal(signal: InterestSignalEntity)

    @Query("DELETE FROM interest_signals")
    suspend fun clearSignals()

    @Query("SELECT * FROM not_interested")
    fun observeNotInterested(): Flow<List<NotInterestedEntity>>

    @Query("SELECT videoId FROM not_interested")
    suspend fun getBlockedVideoIds(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun markNotInterested(entity: NotInterestedEntity)

    @Query("DELETE FROM not_interested")
    suspend fun clearNotInterested()
}
