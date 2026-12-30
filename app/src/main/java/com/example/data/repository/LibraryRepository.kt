package com.example.data.repository

import com.example.core.model.SearchHistoryItem
import com.example.core.model.VideoItem
import com.example.core.model.WatchHistorySummary
import com.example.data.local.NotInterestedEntity
import com.example.data.local.PersonalizationDao
import com.example.data.local.SavedVideoDao
import com.example.data.local.SavedVideoEntity
import com.example.data.local.SearchHistoryDao
import com.example.data.local.SearchHistoryEntity
import com.example.data.local.WatchHistoryDao
import com.example.data.local.WatchHistoryEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

class LibraryRepository(
    private val watchHistoryDao: WatchHistoryDao,
    private val savedVideoDao: SavedVideoDao,
    private val searchHistoryDao: SearchHistoryDao,
    private val personalizationDao: PersonalizationDao
) {
    val searchHistoryFlow: Flow<List<SearchHistoryItem>> = searchHistoryDao.observeRecent(25).map { list ->
        list.map { SearchHistoryItem(it.query, it.timestamp) }
    }

    val watchHistoryFlow: Flow<List<WatchHistorySummary>> = combine(
        watchHistoryDao.observeHistory(),
        savedVideoDao.observeAllMarks()
    ) { history, marks ->
        val marksMap = marks.associateBy { it.videoId }
        history.map { h ->
            val m = marksMap[h.videoId]
            WatchHistorySummary(
                video = h.toDomain(
                    isSaved = m?.isSaved ?: false,
                    isLiked = m?.isLiked ?: false
                ),
                watchCount = h.watchCount,
                positionSeconds = h.positionSeconds,
                durationSeconds = h.durationSeconds,
                lastWatchedAt = h.lastWatchedAt
            )
        }
    }

    val continueWatchingFlow: Flow<List<VideoItem>> = watchHistoryFlow.map { summaries ->
        summaries.filter { s ->
            val dur = s.durationSeconds
            val pos = s.positionSeconds
            dur > 30L && pos >= 10L && (pos.toFloat() / dur.toFloat()) < 0.92f
        }.map { it.video }
    }

    val savedVideosFlow: Flow<List<VideoItem>> = combine(
        savedVideoDao.observeSavedVideos(),
        watchHistoryDao.observeHistory()
    ) { saved, history ->
        val historyMap = history.associateBy { it.videoId }
        saved.map { s ->
            val h = historyMap[s.videoId]
            s.toDomain(
                resumePositionSeconds = h?.positionSeconds ?: 0L,
                lastWatchedAt = h?.lastWatchedAt ?: 0L
            )
        }
    }

    val savedIdsFlow: Flow<Set<String>> = savedVideoDao.observeSavedVideos().map { list ->
        list.map { it.videoId }.toSet()
    }

    val likedIdsFlow: Flow<Set<String>> = savedVideoDao.observeLikedVideos().map { list ->
        list.map { it.videoId }.toSet()
    }

    val blockedIdsFlow: Flow<Set<String>> = personalizationDao.observeNotInterested().map { list ->
        list.map { it.videoId }.toSet()
    }

    suspend fun recordWatchStart(video: VideoItem) {
        val now = System.currentTimeMillis()
        val existing = watchHistoryDao.getEntry(video.id)
        watchHistoryDao.upsert(
            WatchHistoryEntity(
                videoId = video.id,
                title = video.title,
                description = video.description,
                channelId = video.channelId,
                channelTitle = video.channelTitle,
                thumbnailUrl = video.thumbnailUrl,
                publishedAt = video.publishedAt,
                viewCount = video.viewCount,
                durationSeconds = if (video.durationSeconds > 0L) video.durationSeconds else (existing?.durationSeconds ?: 0L),
                categoryId = video.categoryId,
                tagsJoined = video.tags.joinToString("\u001F"),
                positionSeconds = existing?.positionSeconds ?: video.resumePositionSeconds,
                watchCount = (existing?.watchCount ?: 0) + 1,
                lastWatchedAt = now
            )
        )
    }

    suspend fun updateWatchProgress(videoId: String, positionSeconds: Long, durationSeconds: Long) {
        val existing = watchHistoryDao.getEntry(videoId) ?: return
        val updatedDuration = if (durationSeconds > 0L) durationSeconds else existing.durationSeconds
        watchHistoryDao.upsert(
            existing.copy(
                positionSeconds = positionSeconds.coerceAtLeast(0L),
                durationSeconds = updatedDuration,
                lastWatchedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun removeHistoryItem(videoId: String) = watchHistoryDao.deleteById(videoId)

    suspend fun clearWatchHistory() = watchHistoryDao.clearAll()

    suspend fun toggleSaved(video: VideoItem): Boolean {
        val existing = savedVideoDao.getById(video.id)
        val newSaved = !(existing?.isSaved ?: false)
        savedVideoDao.upsert(
            SavedVideoEntity(
                videoId = video.id,
                title = video.title,
                description = video.description,
                channelId = video.channelId,
                channelTitle = video.channelTitle,
                thumbnailUrl = video.thumbnailUrl,
                publishedAt = video.publishedAt,
                viewCount = video.viewCount,
                durationSeconds = video.durationSeconds,
                categoryId = video.categoryId,
                tagsJoined = video.tags.joinToString("\u001F"),
                isSaved = newSaved,
                isLiked = existing?.isLiked ?: false,
                updatedAt = System.currentTimeMillis()
            )
        )
        savedVideoDao.cleanupUnmarked()
        return newSaved
    }

    suspend fun toggleLiked(video: VideoItem): Boolean {
        val existing = savedVideoDao.getById(video.id)
        val newLiked = !(existing?.isLiked ?: false)
        savedVideoDao.upsert(
            SavedVideoEntity(
                videoId = video.id,
                title = video.title,
                description = video.description,
                channelId = video.channelId,
                channelTitle = video.channelTitle,
                thumbnailUrl = video.thumbnailUrl,
                publishedAt = video.publishedAt,
                viewCount = video.viewCount,
                durationSeconds = video.durationSeconds,
                categoryId = video.categoryId,
                tagsJoined = video.tags.joinToString("\u001F"),
                isSaved = existing?.isSaved ?: false,
                isLiked = newLiked,
                updatedAt = System.currentTimeMillis()
            )
        )
        savedVideoDao.cleanupUnmarked()
        return newLiked
    }

    suspend fun removeSaved(videoId: String) {
        savedVideoDao.removeSaved(videoId)
        savedVideoDao.cleanupUnmarked()
    }

    suspend fun addSearchQuery(rawQuery: String) {
        val trimmed = rawQuery.trim()
        if (trimmed.isEmpty()) return
        searchHistoryDao.upsert(
            SearchHistoryEntity(
                normalizedQuery = trimmed.lowercase(),
                query = trimmed,
                timestamp = System.currentTimeMillis()
            )
        )
    }

    suspend fun removeSearchQuery(query: String) {
        searchHistoryDao.deleteByNormalizedQuery(query.trim().lowercase())
    }

    suspend fun clearSearchHistory() = searchHistoryDao.clearAll()

    suspend fun markNotInterested(video: VideoItem) {
        personalizationDao.markNotInterested(
            NotInterestedEntity(
                videoId = video.id,
                channelId = video.channelId,
                createdAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun clearAllLocalUserData() {
        watchHistoryDao.clearAll()
        savedVideoDao.clearAll()
        searchHistoryDao.clearAll()
        personalizationDao.clearSignals()
        personalizationDao.clearNotInterested()
    }
}
