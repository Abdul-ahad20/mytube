package com.example.data.remote

import android.util.Log
import com.example.core.model.AppError
import com.example.core.model.SearchDurationFilter
import com.example.core.model.SearchFilters
import com.example.core.model.SearchPageResult
import com.example.core.model.VideoItem
import com.example.core.util.FormatUtils
import com.example.data.local.ApiResponseCacheDao
import com.example.data.local.ApiResponseCacheEntity
import com.example.data.local.PreferencesRepository
import com.example.data.local.VideoCacheDao
import com.example.data.local.VideoCacheEntity
import com.squareup.moshi.Moshi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import retrofit2.HttpException
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.URLEncoder
import java.net.UnknownHostException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

sealed interface ApiResult<out T> {
    data class Success<T>(val data: T, val fromCache: Boolean = false) : ApiResult<T>
    data class Failure(val error: AppError) : ApiResult<Nothing>
}

class YouTubeRepository(
    private val apiService: YouTubeApiService,
    private val apiKeyProvider: ApiKeyProvider,
    private val videoCacheDao: VideoCacheDao,
    private val apiResponseCacheDao: ApiResponseCacheDao,
    private val preferencesRepository: PreferencesRepository,
    private val moshi: Moshi,
    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .build()
) {
    private val requestScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val inFlightRequests = ConcurrentHashMap<String, Deferred<ApiResult<SearchPageResult>>>()
    private val channelAvatars = ConcurrentHashMap<String, String>()
    private val suggestionCache = ConcurrentHashMap<String, List<String>>()
    private val suggestClient: OkHttpClient by lazy {
        okHttpClient.newBuilder()
            .connectTimeout(4, TimeUnit.SECONDS)
            .readTimeout(4, TimeUnit.SECONDS)
            .build()
    }

    companion object {
        private const val TAG = "MyTubeApi"
        private const val SHELF_CACHE_TTL_MS = 30 * 60 * 1000L
        private const val SEARCH_CACHE_TTL_MS = 15 * 60 * 1000L
        private const val VIDEO_CACHE_RETENTION_MS = 7 * 24 * 60 * 60 * 1000L
        private const val COST_SEARCH = 100
        private const val COST_VIDEOS = 1
        private const val COST_CHANNELS = 1
    }

    fun hasConfiguredApiKey(): Boolean = apiKeyProvider.isConfigured()

    /**
     * Fetches real-time YouTube search autocomplete suggestions over HTTPS without spending
     * YouTube Data API v3 quota. Returns an empty list safely on network errors.
     */
    suspend fun getSearchSuggestions(
        query: String,
        regionCode: String = "US",
        maxResults: Int = 8
    ): List<String> = withContext(Dispatchers.IO) {
        val cleaned = query.trim()
        if (cleaned.length < 2) return@withContext emptyList()
        val safeRegion = regionCode.trim().uppercase().takeIf { it.matches(Regex("^[A-Z]{2}$")) } ?: "US"
        val cacheKey = "$safeRegion:${cleaned.lowercase()}"
        suggestionCache[cacheKey]?.let { return@withContext it }

        val encoded = runCatching { URLEncoder.encode(cleaned, "UTF-8") }.getOrNull()
            ?: return@withContext emptyList()
        val url = "https://suggestqueries.google.com/complete/search?client=firefox&ds=yt&gl=$safeRegion&q=$encoded"
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .build()

        val parsed = runCatching {
            suggestClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use emptyList()
                val body = response.body?.string().orEmpty()
                if (body.isBlank() || body.length > 32_768) return@use emptyList()
                val root = JSONArray(body)
                if (root.length() < 2) return@use emptyList()
                val arr = root.optJSONArray(1) ?: return@use emptyList()
                buildList {
                    for (i in 0 until arr.length()) {
                        val item = arr.optString(i).trim()
                        if (item.isNotEmpty() && item.length <= 100) {
                            add(item)
                        }
                        if (size >= maxResults) break
                    }
                }
            }
        }.getOrDefault(emptyList())

        if (parsed.isNotEmpty()) {
            if (suggestionCache.size > 120) suggestionCache.clear()
            suggestionCache[cacheKey] = parsed
        }
        parsed
    }

    suspend fun getMostPopular(
        regionCode: String,
        categoryId: String? = null,
        maxResults: Int = 16,
        forceRefresh: Boolean = false
    ): ApiResult<SearchPageResult> {
        val cacheKey = "popular:$regionCode:${categoryId ?: "all"}:$maxResults"
        return executeDeduplicated(cacheKey) {
            fetchWithCache(
                cacheKey = cacheKey,
                ttlMillis = SHELF_CACHE_TTL_MS,
                forceRefresh = forceRefresh
            ) { apiKey ->
                val response = apiService.getVideos(
                    chart = "mostPopular",
                    videoCategoryId = categoryId,
                    regionCode = regionCode,
                    maxResults = maxResults,
                    apiKey = apiKey
                )
                preferencesRepository.recordQuotaUsage(COST_VIDEOS)
                val mapped = response.items
                    .mapNotNull { it.toDomain() }
                    .filter { it.isEmbeddable }
                    .distinctBy { it.id }
                val enriched = enrichChannelAvatars(mapped, apiKey)
                SearchPageResult(enriched, response.nextPageToken, fromCache = false)
            }
        }
    }

    suspend fun getRecentlyUploaded(
        regionCode: String,
        topicSeed: String = "new video",
        maxResults: Int = 14,
        forceRefresh: Boolean = false
    ): ApiResult<SearchPageResult> {
        val normalizedSeed = topicSeed.trim().lowercase().ifBlank { "new video" }
        val cacheKey = "recent:$regionCode:$normalizedSeed:$maxResults"
        return executeDeduplicated(cacheKey) {
            fetchWithCache(
                cacheKey = cacheKey,
                ttlMillis = SHELF_CACHE_TTL_MS,
                forceRefresh = forceRefresh
            ) { apiKey ->
                val searchResponse = apiService.searchVideos(
                    query = normalizedSeed,
                    order = "date",
                    regionCode = regionCode,
                    maxResults = maxResults,
                    apiKey = apiKey
                )
                preferencesRepository.recordQuotaUsage(COST_SEARCH)
                val ids = searchResponse.items
                    .mapNotNull { it.id?.videoId }
                    .filter { FormatUtils.isValidVideoId(it) }
                    .distinct()
                if (ids.isEmpty()) return@fetchWithCache SearchPageResult(emptyList(), null, fromCache = false)
                val details = apiService.getVideos(id = ids.joinToString(","), maxResults = ids.size, apiKey = apiKey)
                preferencesRepository.recordQuotaUsage(COST_VIDEOS)
                val map = details.items
                    .mapNotNull { it.toDomain() }
                    .filter { it.isEmbeddable }
                    .associateBy { it.id }
                val enriched = enrichChannelAvatars(ids.mapNotNull { map[it] }.distinctBy { it.id }, apiKey)
                SearchPageResult(enriched, searchResponse.nextPageToken, fromCache = false)
            }
        }
    }

    suspend fun searchVideos(
        query: String,
        filters: SearchFilters = SearchFilters(),
        categoryId: String? = null,
        regionCode: String = "US",
        pageToken: String? = null,
        maxResults: Int = 20,
        forceRefresh: Boolean = false
    ): ApiResult<SearchPageResult> {
        val normalized = query.trim().lowercase()
        if (normalized.isEmpty()) return ApiResult.Failure(AppError.EmptyResults)
        val cacheKey = "search:$normalized:${filters.order.apiValue}:${filters.duration.apiValue}:${categoryId ?: "all"}:$regionCode:${pageToken ?: "first"}:$maxResults"
        return executeDeduplicated(cacheKey) {
            fetchWithCache(
                cacheKey = cacheKey,
                ttlMillis = SEARCH_CACHE_TTL_MS,
                forceRefresh = forceRefresh
            ) { apiKey ->
                val durationParam = if (filters.duration == SearchDurationFilter.ANY) null else filters.duration.apiValue
                val searchResponse = apiService.searchVideos(
                    query = query.trim(),
                    order = filters.order.apiValue,
                    videoDuration = durationParam,
                    videoCategoryId = categoryId,
                    regionCode = regionCode,
                    maxResults = maxResults,
                    pageToken = pageToken,
                    apiKey = apiKey
                )
                preferencesRepository.recordQuotaUsage(COST_SEARCH)

                val ids = searchResponse.items
                    .mapNotNull { it.id?.videoId }
                    .filter { FormatUtils.isValidVideoId(it) }
                    .distinct()

                if (ids.isEmpty()) {
                    return@fetchWithCache SearchPageResult(emptyList(), null, fromCache = false)
                }

                val detailsResponse = apiService.getVideos(
                    id = ids.joinToString(","),
                    maxResults = ids.size,
                    apiKey = apiKey
                )
                preferencesRepository.recordQuotaUsage(COST_VIDEOS)
                val detailsMap = detailsResponse.items
                    .mapNotNull { it.toDomain() }
                    .filter { it.isEmbeddable }
                    .associateBy { it.id }
                val ordered = ids.mapNotNull { id -> detailsMap[id] }.distinctBy { it.id }
                val enriched = enrichChannelAvatars(ordered, apiKey)
                SearchPageResult(enriched, searchResponse.nextPageToken, fromCache = false)
            }
        }
    }

    suspend fun getVideoById(videoId: String): ApiResult<VideoItem> = withContext(Dispatchers.IO) {
        if (!FormatUtils.isValidVideoId(videoId)) {
            return@withContext ApiResult.Failure(AppError.ApiFailure("This video couldn't be loaded."))
        }
        val cached = videoCacheDao.getVideoById(videoId)
        if (cached != null && (System.currentTimeMillis() - cached.cachedAt) < SHELF_CACHE_TTL_MS) {
            preferencesRepository.recordCacheHit()
            return@withContext ApiResult.Success(cached.toDomain(), fromCache = true)
        }
        val apiKey = apiKeyProvider.getConfiguredKey()
        if (apiKey == null) {
            Log.w(TAG, "YOUTUBE_API_KEY is not configured in .env / Secrets panel.")
            return@withContext if (cached != null) {
                ApiResult.Success(cached.toDomain(), fromCache = true)
            } else {
                ApiResult.Failure(AppError.ServiceUnavailable)
            }
        }
        return@withContext try {
            val response = apiService.getVideos(id = videoId, maxResults = 1, apiKey = apiKey)
            preferencesRepository.recordQuotaUsage(COST_VIDEOS)
            val video = response.items.firstOrNull()?.toDomain()
                ?: return@withContext ApiResult.Failure(AppError.ApiFailure("This video is unavailable or has been removed."))
            val enriched = enrichChannelAvatars(listOf(video), apiKey).first()
            videoCacheDao.upsertVideos(listOf(VideoCacheEntity.fromDomain(enriched)))
            ApiResult.Success(enriched, fromCache = false)
        } catch (t: Throwable) {
            if (cached != null) ApiResult.Success(cached.toDomain(), fromCache = true)
            else ApiResult.Failure(mapThrowable(t))
        }
    }

    suspend fun getCachedPool(limit: Int = 220): List<VideoItem> = withContext(Dispatchers.IO) {
        videoCacheDao.getRecentCachedVideos(limit).map { it.toDomain() }
    }

    suspend fun clearExpiredAndOldCache() = withContext(Dispatchers.IO) {
        videoCacheDao.pruneOldCache(System.currentTimeMillis() - VIDEO_CACHE_RETENTION_MS)
    }

    suspend fun clearApiResponseCache() = withContext(Dispatchers.IO) {
        apiResponseCacheDao.clearAll()
    }

    private suspend fun executeDeduplicated(
        key: String,
        block: suspend () -> ApiResult<SearchPageResult>
    ): ApiResult<SearchPageResult> {
        val existing = inFlightRequests[key]
        if (existing != null && existing.isActive) {
            return existing.await()
        }
        val deferred = requestScope.async {
            try {
                block()
            } finally {
                inFlightRequests.remove(key)
            }
        }
        inFlightRequests[key] = deferred
        return deferred.await()
    }

    private suspend fun fetchWithCache(
        cacheKey: String,
        ttlMillis: Long,
        forceRefresh: Boolean,
        networkCall: suspend (apiKey: String) -> SearchPageResult
    ): ApiResult<SearchPageResult> = withContext(Dispatchers.IO) {
        val cachedEntry = apiResponseCacheDao.getCache(cacheKey)
        if (!forceRefresh && cachedEntry != null && !cachedEntry.isExpired()) {
            val ids = cachedEntry.videoIds()
            if (ids.isNotEmpty()) {
                val videos = loadOrderedFromVideoCache(ids)
                if (videos.isNotEmpty()) {
                    preferencesRepository.recordCacheHit()
                    return@withContext ApiResult.Success(
                        SearchPageResult(videos, cachedEntry.nextPageToken, fromCache = true),
                        fromCache = true
                    )
                }
            }
        }

        val apiKey = apiKeyProvider.getConfiguredKey()
        if (apiKey == null) {
            Log.w(TAG, "Missing developer YOUTUBE_API_KEY in BuildConfig (set via .env / Secrets panel).")
            if (cachedEntry != null && cachedEntry.videoIds().isNotEmpty()) {
                val stale = loadOrderedFromVideoCache(cachedEntry.videoIds())
                if (stale.isNotEmpty()) {
                    return@withContext ApiResult.Success(
                        SearchPageResult(stale, cachedEntry.nextPageToken, fromCache = true),
                        fromCache = true
                    )
                }
            }
            return@withContext ApiResult.Failure(AppError.ServiceUnavailable)
        }

        return@withContext try {
            val result = networkCall(apiKey)
            if (result.videos.isNotEmpty()) {
                val now = System.currentTimeMillis()
                videoCacheDao.upsertVideos(result.videos.map { VideoCacheEntity.fromDomain(it, now) })
                apiResponseCacheDao.upsertCache(
                    ApiResponseCacheEntity(
                        cacheKey = cacheKey,
                        videoIdsJoined = result.videos.joinToString(",") { it.id },
                        nextPageToken = result.nextPageToken,
                        fetchedAt = now,
                        ttlMillis = ttlMillis
                    )
                )
            }
            ApiResult.Success(result, fromCache = false)
        } catch (t: Throwable) {
            if (cachedEntry != null && cachedEntry.videoIds().isNotEmpty()) {
                val stale = loadOrderedFromVideoCache(cachedEntry.videoIds())
                if (stale.isNotEmpty()) {
                    return@withContext ApiResult.Success(
                        SearchPageResult(stale, cachedEntry.nextPageToken, fromCache = true),
                        fromCache = true
                    )
                }
            }
            ApiResult.Failure(mapThrowable(t))
        }
    }

    private suspend fun loadOrderedFromVideoCache(ids: List<String>): List<VideoItem> {
        val map = videoCacheDao.getVideosByIds(ids).associateBy { it.id }
        return ids.mapNotNull { map[it]?.toDomain() }
    }

    private suspend fun enrichChannelAvatars(videos: List<VideoItem>, apiKey: String): List<VideoItem> {
        val missingIds = videos
            .map { it.channelId }
            .filter { it.isNotBlank() && !channelAvatars.containsKey(it) }
            .distinct()
            .take(50)

        if (missingIds.isNotEmpty()) {
            runCatching {
                val response = apiService.getChannels(id = missingIds.joinToString(","), apiKey = apiKey)
                preferencesRepository.recordQuotaUsage(COST_CHANNELS)
                response.items.forEach { ch ->
                    val url = ch.snippet?.thumbnails?.default?.url
                        ?: ch.snippet?.thumbnails?.medium?.url
                        ?: ""
                    if (url.isNotBlank()) channelAvatars[ch.id] = url
                }
            }
        }
        return videos.map { v ->
            val avatar = channelAvatars[v.channelId].orEmpty()
            if (avatar.isNotBlank()) v.copy(channelAvatarUrl = avatar) else v
        }
    }

    private fun YouTubeVideoDto.toDomain(): VideoItem? {
        if (!FormatUtils.isValidVideoId(id)) return null
        val s = snippet ?: return null
        val durationIso = contentDetails?.duration.orEmpty()
        return VideoItem(
            id = id,
            title = FormatUtils.decodeHtmlEntities(s.title.orEmpty()),
            description = FormatUtils.decodeHtmlEntities(s.description.orEmpty()),
            channelId = s.channelId.orEmpty(),
            channelTitle = FormatUtils.decodeHtmlEntities(s.channelTitle.orEmpty()),
            thumbnailUrl = s.thumbnails?.bestUrl().orEmpty(),
            publishedAt = s.publishedAt.orEmpty(),
            viewCount = statistics?.viewCount?.toLongOrNull(),
            likeCount = statistics?.likeCount?.toLongOrNull(),
            durationIso = durationIso,
            durationSeconds = FormatUtils.parseIsoDurationSeconds(durationIso),
            categoryId = s.categoryId.orEmpty(),
            tags = s.tags.orEmpty().take(20),
            isLive = s.liveBroadcastContent == "live",
            isEmbeddable = status?.embeddable ?: true
        )
    }

    private fun mapThrowable(t: Throwable): AppError {
        return when (t) {
            is UnknownHostException -> AppError.NoInternet
            is SocketTimeoutException -> AppError.ApiFailure("Connection timed out. Please try again.")
            is HttpException -> {
                val rawBody = runCatching { t.response()?.errorBody()?.string() }.getOrNull()
                val parsed = rawBody?.let {
                    runCatching { moshi.adapter(YouTubeErrorEnvelope::class.java).fromJson(it) }.getOrNull()
                }
                val reason = parsed?.error?.errors?.firstOrNull()?.reason.orEmpty()
                val msg = parsed?.error?.message ?: t.message()
                Log.w(TAG, "YouTube API HTTP ${t.code()} reason=$reason")
                when {
                    reason.contains("quota", ignoreCase = true) ||
                        reason.contains("dailyLimit", ignoreCase = true) -> AppError.QuotaExceeded
                    reason.contains("keyInvalid", ignoreCase = true) ||
                        reason.contains("accessNotConfigured", ignoreCase = true) ||
                        reason.contains("ipRefererBlocked", ignoreCase = true) -> AppError.ServiceUnavailable
                    t.code() == 403 && msg.contains("quota", ignoreCase = true) -> AppError.QuotaExceeded
                    t.code() == 400 || t.code() == 403 -> AppError.ServiceUnavailable
                    else -> AppError.ApiFailure("Couldn't load fresh videos right now. Please try again.", t.code())
                }
            }
            is IOException -> AppError.NoInternet
            else -> AppError.ApiFailure("Something went wrong. Please try again.")
        }
    }
}
