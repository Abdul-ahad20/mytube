package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.core.model.VideoItem

@Entity(
    tableName = "video_cache",
    indices = [
        Index(value = ["categoryId"]),
        Index(value = ["durationSeconds"]),
        Index(value = ["cachedAt"]),
        Index(value = ["channelId"])
    ]
)
data class VideoCacheEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String,
    val channelId: String,
    val channelTitle: String,
    val thumbnailUrl: String,
    val publishedAt: String,
    val viewCount: Long?,
    val likeCount: Long?,
    val durationIso: String,
    val durationSeconds: Long,
    val categoryId: String,
    val tagsJoined: String,
    val isLive: Boolean,
    val channelAvatarUrl: String,
    val isChannelVerified: Boolean,
    val isEmbeddable: Boolean,
    val cachedAt: Long
) {
    fun toDomain(
        resumePositionSeconds: Long = 0L,
        lastWatchedAt: Long = 0L,
        isSaved: Boolean = false,
        isLiked: Boolean = false
    ): VideoItem = VideoItem(
        id = id,
        title = title,
        description = description,
        channelId = channelId,
        channelTitle = channelTitle,
        thumbnailUrl = thumbnailUrl,
        publishedAt = publishedAt,
        viewCount = viewCount,
        likeCount = likeCount,
        durationIso = durationIso,
        durationSeconds = durationSeconds,
        categoryId = categoryId,
        tags = if (tagsJoined.isBlank()) emptyList() else tagsJoined.split("\u001F"),
        isLive = isLive,
        channelAvatarUrl = channelAvatarUrl,
        isChannelVerified = isChannelVerified,
        resumePositionSeconds = resumePositionSeconds,
        lastWatchedAt = lastWatchedAt,
        isSaved = isSaved,
        isLiked = isLiked,
        isEmbeddable = isEmbeddable
    )

    companion object {
        fun fromDomain(video: VideoItem, cachedAt: Long = System.currentTimeMillis()): VideoCacheEntity =
            VideoCacheEntity(
                id = video.id,
                title = video.title,
                description = video.description,
                channelId = video.channelId,
                channelTitle = video.channelTitle,
                thumbnailUrl = video.thumbnailUrl,
                publishedAt = video.publishedAt,
                viewCount = video.viewCount,
                likeCount = video.likeCount,
                durationIso = video.durationIso,
                durationSeconds = video.durationSeconds,
                categoryId = video.categoryId,
                tagsJoined = video.tags.joinToString("\u001F"),
                isLive = video.isLive,
                channelAvatarUrl = video.channelAvatarUrl,
                isChannelVerified = video.isChannelVerified,
                isEmbeddable = video.isEmbeddable,
                cachedAt = cachedAt
            )
    }
}

@Entity(
    tableName = "api_response_cache",
    indices = [Index(value = ["fetchedAt"])]
)
data class ApiResponseCacheEntity(
    @PrimaryKey val cacheKey: String,
    val videoIdsJoined: String,
    val nextPageToken: String?,
    val fetchedAt: Long,
    val ttlMillis: Long
) {
    fun isExpired(nowMillis: Long = System.currentTimeMillis()): Boolean =
        (nowMillis - fetchedAt) > ttlMillis

    fun videoIds(): List<String> =
        if (videoIdsJoined.isBlank()) emptyList() else videoIdsJoined.split(",")
}

@Entity(
    tableName = "watch_history",
    indices = [
        Index(value = ["lastWatchedAt"]),
        Index(value = ["categoryId"])
    ]
)
data class WatchHistoryEntity(
    @PrimaryKey val videoId: String,
    val title: String,
    val description: String,
    val channelId: String,
    val channelTitle: String,
    val thumbnailUrl: String,
    val publishedAt: String,
    val viewCount: Long?,
    val durationSeconds: Long,
    val categoryId: String,
    val tagsJoined: String,
    val positionSeconds: Long,
    val watchCount: Int,
    val lastWatchedAt: Long
) {
    fun toDomain(isSaved: Boolean = false, isLiked: Boolean = false): VideoItem = VideoItem(
        id = videoId,
        title = title,
        description = description,
        channelId = channelId,
        channelTitle = channelTitle,
        thumbnailUrl = thumbnailUrl,
        publishedAt = publishedAt,
        viewCount = viewCount,
        durationSeconds = durationSeconds,
        categoryId = categoryId,
        tags = if (tagsJoined.isBlank()) emptyList() else tagsJoined.split("\u001F"),
        resumePositionSeconds = positionSeconds,
        lastWatchedAt = lastWatchedAt,
        isSaved = isSaved,
        isLiked = isLiked
    )
}

@Entity(
    tableName = "saved_videos",
    indices = [
        Index(value = ["isSaved", "updatedAt"]),
        Index(value = ["isLiked", "updatedAt"])
    ]
)
data class SavedVideoEntity(
    @PrimaryKey val videoId: String,
    val title: String,
    val description: String,
    val channelId: String,
    val channelTitle: String,
    val thumbnailUrl: String,
    val publishedAt: String,
    val viewCount: Long?,
    val durationSeconds: Long,
    val categoryId: String,
    val tagsJoined: String,
    val isSaved: Boolean,
    val isLiked: Boolean,
    val updatedAt: Long
) {
    fun toDomain(resumePositionSeconds: Long = 0L, lastWatchedAt: Long = 0L): VideoItem = VideoItem(
        id = videoId,
        title = title,
        description = description,
        channelId = channelId,
        channelTitle = channelTitle,
        thumbnailUrl = thumbnailUrl,
        publishedAt = publishedAt,
        viewCount = viewCount,
        durationSeconds = durationSeconds,
        categoryId = categoryId,
        tags = if (tagsJoined.isBlank()) emptyList() else tagsJoined.split("\u001F"),
        resumePositionSeconds = resumePositionSeconds,
        lastWatchedAt = lastWatchedAt,
        isSaved = isSaved,
        isLiked = isLiked
    )
}

@Entity(
    tableName = "search_history",
    indices = [Index(value = ["timestamp"])]
)
data class SearchHistoryEntity(
    @PrimaryKey val normalizedQuery: String,
    val query: String,
    val timestamp: Long
)

@Entity(
    tableName = "interest_signals",
    indices = [Index(value = ["type", "score"])]
)
data class InterestSignalEntity(
    @PrimaryKey val key: String, // e.g., "cat:20", "ch:UC...", "topic:gta"
    val type: String, // "category", "channel", "topic"
    val label: String,
    val score: Double,
    val updatedAt: Long
)

@Entity(
    tableName = "not_interested",
    indices = [Index(value = ["channelId"])]
)
data class NotInterestedEntity(
    @PrimaryKey val videoId: String,
    val channelId: String,
    val createdAt: Long
)
