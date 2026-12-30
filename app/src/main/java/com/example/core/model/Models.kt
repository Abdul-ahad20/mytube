package com.example.core.model

import androidx.compose.runtime.Immutable

@Immutable
data class VideoItem(
    val id: String,
    val title: String,
    val description: String,
    val channelId: String,
    val channelTitle: String,
    val thumbnailUrl: String,
    val publishedAt: String,
    val viewCount: Long? = null,
    val likeCount: Long? = null,
    val durationIso: String = "",
    val durationSeconds: Long = 0L,
    val categoryId: String = "",
    val tags: List<String> = emptyList(),
    val isLive: Boolean = false,
    val channelAvatarUrl: String = "",
    val isChannelVerified: Boolean = false,
    val resumePositionSeconds: Long = 0L,
    val lastWatchedAt: Long = 0L,
    val isSaved: Boolean = false,
    val isLiked: Boolean = false,
    val isEmbeddable: Boolean = true
) {
    val watchProgress: Float
        get() = if (durationSeconds > 0L && resumePositionSeconds > 0L) {
            (resumePositionSeconds.toFloat() / durationSeconds.toFloat()).coerceIn(0f, 1f)
        } else 0f

    val isShortForm: Boolean
        get() = !isLive && durationSeconds in 1L until LONG_FORM_MIN_SECONDS

    val isLongForm: Boolean
        get() = isLive || durationSeconds == 0L || durationSeconds >= LONG_FORM_MIN_SECONDS

    companion object {
        const val LONG_FORM_MIN_SECONDS = 300L
    }
}

@Immutable
data class HomeShelf(
    val id: String,
    val title: String,
    val subtitle: String? = null,
    val category: VideoCategory? = null,
    val videos: List<VideoItem>,
    val isPersonalized: Boolean = false
)

enum class VideoCategory(
    val id: String,
    val label: String,
    val youtubeCategoryId: String?,
    val searchSeed: String
) {
    ALL("all", "All", null, "trending"),
    MUSIC("music", "Music", "10", "music official video"),
    GAMING("gaming", "Gaming", "20", "gaming gameplay"),
    TECHNOLOGY("tech", "Technology", "28", "technology review"),
    ENTERTAINMENT("entertainment", "Entertainment", "24", "entertainment"),
    SPORTS("sports", "Sports", "17", "sports highlights"),
    EDUCATION("education", "Education", "27", "education documentary"),
    NEWS("news", "News", "25", "latest world news"),
    SCIENCE("science", "Science", "28", "science innovation"),
    FILM("film", "Film & Animation", "1", "film animation short");

    companion object {
        fun fromYoutubeId(youtubeId: String?): VideoCategory? =
            entries.firstOrNull { it.youtubeCategoryId == youtubeId && it != SCIENCE }

        val selectableInterests: List<VideoCategory>
            get() = entries.filter { it != ALL }
    }
}

enum class LibraryTab(val label: String) {
    HISTORY("Watch History"),
    CONTINUE("Continue Watching"),
    SAVED("Saved Videos"),
    RECENT("Recently Viewed")
}

enum class ThemeMode(val label: String) {
    DARK("Dark"),
    LIGHT("Light"),
    SYSTEM("System")
}

enum class InterfaceMode(val label: String) {
    AUTO("Auto Detect"),
    PHONE("Phone"),
    TV("Android TV")
}

enum class ContentRegionOption(
    val code: String,
    val label: String,
    val languageHint: String
) {
    US("US", "United States", "English"),
    GB("GB", "United Kingdom", "English"),
    CA("CA", "Canada", "English / Français"),
    AU("AU", "Australia", "English"),
    DE("DE", "Germany", "Deutsch"),
    FR("FR", "France", "Français"),
    IN("IN", "India", "English / Hindi"),
    JP("JP", "Japan", "日本語"),
    BR("BR", "Brazil", "Português"),
    ID("ID", "Indonesia", "Bahasa Indonesia");

    companion object {
        fun fromCode(code: String): ContentRegionOption =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: US
    }
}

enum class SearchSortOrder(val apiValue: String, val label: String) {
    RELEVANCE("relevance", "Relevance"),
    DATE("date", "Newest"),
    VIEW_COUNT("viewCount", "Most Viewed"),
    RATING("rating", "Top Rated")
}

enum class SearchDurationFilter(val apiValue: String, val label: String) {
    ANY("any", "Any length"),
    SHORT("short", "Under 4 min"),
    MEDIUM("medium", "4–20 min"),
    LONG("long", "Over 20 min")
}

@Immutable
data class SearchFilters(
    val order: SearchSortOrder = SearchSortOrder.RELEVANCE,
    val duration: SearchDurationFilter = SearchDurationFilter.ANY
)

@Immutable
data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val autoplayEnabled: Boolean = true,
    val reducedMotion: Boolean = false,
    val interfaceMode: InterfaceMode = InterfaceMode.AUTO,
    val regionCode: String = "US",
    val displayName: String = "MyTube Viewer",
    val selectedInterests: Set<String> = emptySet()
)

@Immutable
data class QuotaSnapshot(
    val unitsUsedToday: Int = 0,
    val dailyLimit: Int = 10_000,
    val requestsServedFromCache: Int = 0,
    val lastResetDateUtc: String = ""
)

@Immutable
data class SearchHistoryItem(
    val query: String,
    val timestamp: Long
)

@Immutable
data class WatchHistorySummary(
    val video: VideoItem,
    val watchCount: Int,
    val positionSeconds: Long,
    val durationSeconds: Long,
    val lastWatchedAt: Long
)

@Immutable
data class PersonalizationSummary(
    val topCategories: List<Pair<String, Double>>,
    val topChannels: List<Pair<String, Double>>,
    val blockedVideosCount: Int,
    val totalWatchEvents: Int,
    val searchSignalsCount: Int = 0,
    val selectedInterestsCount: Int = 0
)

@Immutable
data class SearchPageResult(
    val videos: List<VideoItem>,
    val nextPageToken: String?,
    val fromCache: Boolean = false
)

sealed interface AppError {
    data object ServiceUnavailable : AppError
    data object NoInternet : AppError
    data object QuotaExceeded : AppError
    data class ApiFailure(val message: String, val code: Int? = null) : AppError
    data object EmptyResults : AppError
}

sealed interface UiState<out T> {
    data object Idle : UiState<Nothing>
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T, val isRefreshing: Boolean = false, val fromCache: Boolean = false) : UiState<T>
    data class Error(val error: AppError) : UiState<Nothing>
}
