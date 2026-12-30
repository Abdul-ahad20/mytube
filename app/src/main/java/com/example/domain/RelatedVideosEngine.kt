package com.example.domain

import com.example.core.model.VideoCategory
import com.example.core.model.VideoItem
import com.example.data.local.InterestSignalEntity
import com.example.data.local.PersonalizationDao
import com.example.data.remote.ApiResult
import com.example.data.remote.YouTubeRepository
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.ln

class RelatedVideosEngine(
    private val youTubeRepository: YouTubeRepository,
    private val personalizationDao: PersonalizationDao
) {
    private data class CachedRelated(val videos: List<VideoItem>, val cachedAtMs: Long)

    private val relatedCache = ConcurrentHashMap<String, CachedRelated>()

    companion object {
        private const val CACHE_TTL_MS = 20 * 60 * 1000L
        private const val MAX_PER_CHANNEL = 3
    }

    /**
     * Returns instant ranked suggestions strictly from the local cache so the Swipe-Up / TV
     * suggestions shelf is populated immediately while fresh API suggestions load.
     */
    suspend fun getInstantCachedRelated(
        activeVideo: VideoItem,
        regionCode: String = "US",
        maxItems: Int = 20
    ): List<VideoItem> {
        val cacheKey = "${activeVideo.id}:$regionCode"
        relatedCache[cacheKey]?.let { entry ->
            if (System.currentTimeMillis() - entry.cachedAtMs < CACHE_TTL_MS && entry.videos.isNotEmpty()) {
                return entry.videos.take(maxItems)
            }
        }
        val blocked = personalizationDao.getBlockedVideoIds().toSet()
        val signals = personalizationDao.getSignalsSnapshot()
        val localPool = youTubeRepository.getCachedPool(limit = 220)
        return rankRelated(
            activeVideo = activeVideo,
            candidates = localPool,
            blockedIds = blocked,
            userSignals = signals,
            maxItems = maxItems
        )
    }

    suspend fun loadRelatedVideos(
        activeVideo: VideoItem,
        regionCode: String = "US",
        maxItems: Int = 20
    ): List<VideoItem> {
        val cacheKey = "${activeVideo.id}:$regionCode"
        relatedCache[cacheKey]?.let { entry ->
            if (System.currentTimeMillis() - entry.cachedAtMs < CACHE_TTL_MS && entry.videos.size >= 8) {
                return entry.videos.take(maxItems)
            }
        }

        val blocked = personalizationDao.getBlockedVideoIds().toSet()
        val signals = personalizationDao.getSignalsSnapshot()
        val categoryLabel = VideoCategory.fromYoutubeId(activeVideo.categoryId)?.label
        val query = TopicExtractor.buildRelatedSearchQuery(
            title = activeVideo.title,
            tags = activeVideo.tags,
            categoryLabel = categoryLabel
        )

        val primaryRemote = when (
            val result = youTubeRepository.searchVideos(
                query = query,
                categoryId = activeVideo.categoryId.takeIf { it.isNotBlank() },
                regionCode = regionCode,
                maxResults = 24
            )
        ) {
            is ApiResult.Success -> result.data.videos
            is ApiResult.Failure -> emptyList()
        }

        // Secondary pool: if primary topic query returned few embeddable videos, widen by
        // category popular chart or channel title so suggestions are always rich and relevant.
        val secondaryRemote = if (primaryRemote.size < 10) {
            val popularFallback = when (
                val pop = youTubeRepository.getMostPopular(
                    regionCode = regionCode,
                    categoryId = activeVideo.categoryId.takeIf { it.isNotBlank() },
                    maxResults = 20
                )
            ) {
                is ApiResult.Success -> pop.data.videos
                is ApiResult.Failure -> emptyList()
            }
            if (popularFallback.size >= 8 || activeVideo.channelTitle.isBlank()) {
                popularFallback
            } else {
                val byChannel = when (
                    val ch = youTubeRepository.searchVideos(
                        query = activeVideo.channelTitle,
                        regionCode = regionCode,
                        maxResults = 14
                    )
                ) {
                    is ApiResult.Success -> ch.data.videos
                    is ApiResult.Failure -> emptyList()
                }
                (popularFallback + byChannel).distinctBy { it.id }
            }
        } else {
            emptyList()
        }

        val localPool = youTubeRepository.getCachedPool(limit = 220)
        val combined = (primaryRemote + secondaryRemote + localPool).distinctBy { it.id }

        val ranked = rankRelated(
            activeVideo = activeVideo,
            candidates = combined,
            blockedIds = blocked,
            userSignals = signals,
            maxItems = maxItems
        )

        if (ranked.isNotEmpty()) {
            if (relatedCache.size > 60) relatedCache.clear()
            relatedCache[cacheKey] = CachedRelated(ranked, System.currentTimeMillis())
        }
        return ranked
    }

    fun rankRelated(
        activeVideo: VideoItem,
        candidates: List<VideoItem>,
        blockedIds: Set<String> = emptySet(),
        userSignals: List<InterestSignalEntity> = emptyList(),
        maxItems: Int = 20
    ): List<VideoItem> {
        val activeTitleTokens = TopicExtractor.tokenize(activeVideo.title).toSet()
        val activeTitleBigrams = TopicExtractor.extractBigrams(activeVideo.title)
        val activeTags = activeVideo.tags.flatMap { TopicExtractor.tokenize(it) }.toSet()
        val activeDescTokens = TopicExtractor.tokenize(activeVideo.description.take(500)).toSet()
        val signalMap = userSignals.associate { it.key to it.score }

        val scored = candidates
            .distinctBy { it.id }
            .filter {
                it.id != activeVideo.id &&
                    !blockedIds.contains(it.id) &&
                    it.isEmbeddable &&
                    (activeVideo.isShortForm || !it.isShortForm)
            }
            .map { candidate ->
                val candTitleTokens = TopicExtractor.tokenize(candidate.title).toSet()
                val candTitleBigrams = TopicExtractor.extractBigrams(candidate.title)
                val candTags = candidate.tags.flatMap { TopicExtractor.tokenize(it) }.toSet()
                val candDescTokens = TopicExtractor.tokenize(candidate.description.take(500)).toSet()

                val titleOverlap = activeTitleTokens.intersect(candTitleTokens).size
                val bigramOverlap = activeTitleBigrams.intersect(candTitleBigrams).size
                val tagOverlap = activeTags.intersect(candTags).size
                val descOverlap = activeDescTokens.intersect(candDescTokens).size
                val sameCategory = activeVideo.categoryId.isNotBlank() &&
                    candidate.categoryId == activeVideo.categoryId
                val sameChannel = activeVideo.channelId.isNotBlank() &&
                    candidate.channelId == activeVideo.channelId

                // Strong contextual similarity weighting
                var score = 0.0
                score += bigramOverlap * 7.5
                score += titleOverlap * 4.5
                score += tagOverlap * 2.8
                score += descOverlap * 0.7
                if (sameCategory) score += 3.5
                if (sameChannel) score += 4.2

                // Personalization boost based on user's watch/search history
                val userChBoost = (signalMap["ch:${candidate.channelId}"] ?: 0.0).coerceIn(0.0, 6.0) * 0.55
                val userCatBoost = (signalMap["cat:${candidate.categoryId}"] ?: 0.0).coerceIn(0.0, 6.0) * 0.45
                score += userChBoost + userCatBoost

                // Keyword match boost from user search/watch interest signals
                candTitleTokens.take(6).forEach { token ->
                    val kw = signalMap["topic:$token"] ?: signalMap["search:$token"] ?: 0.0
                    if (kw > 0.0) score += kw.coerceAtMost(4.0) * 0.4
                }

                // Gentle popularity/quality tie-breaker
                score += candidate.viewCount?.let { ln((it + 10).toDouble()) * 0.12 } ?: 0.0

                ScoredCandidate(
                    video = candidate,
                    score = score,
                    hasTopicMatch = titleOverlap > 0 || bigramOverlap > 0 || tagOverlap > 0 || sameChannel,
                    sameCategory = sameCategory
                )
            }

        val sortedAll = scored.sortedByDescending { it.score }
        val strictMatches = sortedAll.filter { it.hasTopicMatch || it.sameCategory }
        val orderedPool = when {
            strictMatches.isNotEmpty() -> strictMatches
            else -> sortedAll
        }

        // Enforce channel diversity so users discover fresh creators as well as same-channel videos
        val result = mutableListOf<VideoItem>()
        val perChannel = mutableMapOf<String, Int>()
        for (entry in orderedPool) {
            if (result.size >= maxItems) break
            val ch = entry.video.channelId.ifBlank { entry.video.channelTitle }
            val count = perChannel[ch] ?: 0
            if (count < MAX_PER_CHANNEL) {
                result.add(entry.video)
                perChannel[ch] = count + 1
            }
        }
        // Final fill if channel capping left slots open
        if (result.size < maxItems) {
            val used = result.map { it.id }.toSet()
            for (entry in orderedPool) {
                if (result.size >= maxItems) break
                if (entry.video.id !in used) result.add(entry.video)
            }
        }
        return result
    }

    private data class ScoredCandidate(
        val video: VideoItem,
        val score: Double,
        val hasTopicMatch: Boolean,
        val sameCategory: Boolean
    )
}
