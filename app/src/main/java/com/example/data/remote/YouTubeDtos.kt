package com.example.data.remote

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class YouTubeSearchResponse(
    val nextPageToken: String? = null,
    val items: List<YouTubeSearchItem> = emptyList()
)

@JsonClass(generateAdapter = true)
data class YouTubeSearchItem(
    val id: YouTubeSearchId? = null,
    val snippet: YouTubeSnippet? = null
)

@JsonClass(generateAdapter = true)
data class YouTubeSearchId(
    val kind: String? = null,
    val videoId: String? = null
)

@JsonClass(generateAdapter = true)
data class YouTubeVideosResponse(
    val nextPageToken: String? = null,
    val items: List<YouTubeVideoDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class YouTubeVideoDto(
    val id: String,
    val snippet: YouTubeSnippet? = null,
    val contentDetails: YouTubeContentDetails? = null,
    val statistics: YouTubeStatistics? = null,
    val status: YouTubeVideoStatus? = null
)

@JsonClass(generateAdapter = true)
data class YouTubeSnippet(
    val publishedAt: String? = null,
    val channelId: String? = null,
    val title: String? = null,
    val description: String? = null,
    val thumbnails: YouTubeThumbnails? = null,
    val channelTitle: String? = null,
    val tags: List<String>? = null,
    val categoryId: String? = null,
    val liveBroadcastContent: String? = null
)

@JsonClass(generateAdapter = true)
data class YouTubeThumbnails(
    val default: YouTubeThumbnail? = null,
    val medium: YouTubeThumbnail? = null,
    val high: YouTubeThumbnail? = null,
    val standard: YouTubeThumbnail? = null,
    val maxres: YouTubeThumbnail? = null
) {
    fun bestUrl(): String =
        high?.url ?: medium?.url ?: standard?.url ?: maxres?.url ?: default?.url ?: ""
}

@JsonClass(generateAdapter = true)
data class YouTubeThumbnail(
    val url: String? = null,
    val width: Int? = null,
    val height: Int? = null
)

@JsonClass(generateAdapter = true)
data class YouTubeContentDetails(
    val duration: String? = null
)

@JsonClass(generateAdapter = true)
data class YouTubeStatistics(
    val viewCount: String? = null,
    val likeCount: String? = null
)

@JsonClass(generateAdapter = true)
data class YouTubeVideoStatus(
    val embeddable: Boolean? = null
)

@JsonClass(generateAdapter = true)
data class YouTubeChannelsResponse(
    val items: List<YouTubeChannelDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class YouTubeChannelDto(
    val id: String,
    val snippet: YouTubeChannelSnippet? = null,
    val statistics: YouTubeChannelStats? = null
)

@JsonClass(generateAdapter = true)
data class YouTubeChannelSnippet(
    val title: String? = null,
    val thumbnails: YouTubeThumbnails? = null
)

@JsonClass(generateAdapter = true)
data class YouTubeChannelStats(
    val subscriberCount: String? = null
)

@JsonClass(generateAdapter = true)
data class YouTubeErrorEnvelope(
    val error: YouTubeErrorBody? = null
)

@JsonClass(generateAdapter = true)
data class YouTubeErrorBody(
    val code: Int? = null,
    val message: String? = null,
    val errors: List<YouTubeErrorDetail>? = null
)

@JsonClass(generateAdapter = true)
data class YouTubeErrorDetail(
    val reason: String? = null,
    val message: String? = null
)
