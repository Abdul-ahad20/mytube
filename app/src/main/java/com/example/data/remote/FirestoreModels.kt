package com.example.data.remote

import androidx.annotation.Keep
import com.example.core.model.AppSettings
import com.example.core.model.InterfaceMode
import com.example.core.model.ThemeMode
import com.example.core.model.VideoItem
import com.example.core.model.WatchHistorySummary
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfileDoc(
    @DocumentId val id: String = "",
    val uid: String = "",
    val displayName: String = "",
    val email: String? = null,
    val photoUrl: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WatchHistoryDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val videoId: String = "",
    val title: String = "",
    val description: String = "",
    val channelId: String = "",
    val channelTitle: String = "",
    val thumbnailUrl: String = "",
    val publishedAt: String = "",
    val viewCount: Long? = null,
    val durationSeconds: Long = 0L,
    val categoryId: String = "",
    val tags: List<String> = emptyList(),
    val positionSeconds: Long = 0L,
    val watchCount: Long = 1L,
    @ServerTimestamp val lastWatchedAt: Timestamp? = null
) {
    fun toSummary(isSaved: Boolean = false, isLiked: Boolean = false): WatchHistorySummary {
        val lastMs = lastWatchedAt?.toDate()?.time ?: System.currentTimeMillis()
        val video = VideoItem(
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
            tags = tags,
            resumePositionSeconds = positionSeconds,
            lastWatchedAt = lastMs,
            isSaved = isSaved,
            isLiked = isLiked
        )
        return WatchHistorySummary(
            video = video,
            watchCount = watchCount.toInt().coerceAtLeast(1),
            positionSeconds = positionSeconds,
            durationSeconds = durationSeconds,
            lastWatchedAt = lastMs
        )
    }
}

@Keep
@IgnoreExtraProperties
data class SavedVideoDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val videoId: String = "",
    val title: String = "",
    val description: String = "",
    val channelId: String = "",
    val channelTitle: String = "",
    val thumbnailUrl: String = "",
    val publishedAt: String = "",
    val viewCount: Long? = null,
    val durationSeconds: Long = 0L,
    val categoryId: String = "",
    val tags: List<String> = emptyList(),
    val isSaved: Boolean = false,
    val isLiked: Boolean = false,
    @ServerTimestamp val savedAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toVideoItem(resumePositionSeconds: Long = 0L, lastWatchedAt: Long = 0L): VideoItem {
        return VideoItem(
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
            tags = tags,
            resumePositionSeconds = resumePositionSeconds,
            lastWatchedAt = lastWatchedAt,
            isSaved = isSaved,
            isLiked = isLiked
        )
    }
}

@Keep
@IgnoreExtraProperties
data class UserPreferencesDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val themeMode: String = ThemeMode.DARK.name,
    val interfaceMode: String = InterfaceMode.AUTO.name,
    val regionCode: String = "US",
    val displayName: String = "MyTube Viewer",
    val selectedInterests: List<String> = emptyList(),
    val autoplayEnabled: Boolean = true,
    val reducedMotion: Boolean = false,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toAppSettings(): AppSettings {
        val theme = runCatching { ThemeMode.valueOf(themeMode) }.getOrDefault(ThemeMode.DARK)
        val iface = runCatching { InterfaceMode.valueOf(interfaceMode) }.getOrDefault(InterfaceMode.AUTO)
        return AppSettings(
            themeMode = theme,
            interfaceMode = iface,
            regionCode = regionCode.ifBlank { "US" },
            displayName = displayName.ifBlank { "MyTube Viewer" },
            selectedInterests = selectedInterests.toSet(),
            autoplayEnabled = autoplayEnabled,
            reducedMotion = reducedMotion
        )
    }
}
