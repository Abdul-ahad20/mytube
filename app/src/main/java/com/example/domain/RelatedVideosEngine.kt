package com.example.domain

import com.example.core.model.VideoCategory
import com.example.core.model.VideoItem
import com.example.data.local.InterestSignalEntity
import com.example.data.local.PersonalizationDao
import com.example.data.remote.ApiResult
import com.example.data.remote.YouTubeRepository
import kotlin.math.ln

class RelatedVideosEngine(
    private val youTubeRepository: YouTubeRepository,
    private val personalizationDao: PersonalizationDao
) {
    suspend fun loadRelatedVideos(
        activeVideo: VideoItem,
        regionCode: String = "US",
        maxItems: Int = 18
    ): List<VideoItem> {
        val blocked = personalizationDao.getBlockedVideoIds().toSet()
        val signals = personalizationDao.getSignalsSnapshot()
        val categoryLabel = VideoCategory.fromYoutubeId(activeVideo.categoryId)?.label
        val query = TopicExtractor.buildRelatedSearchQuery(
            title = activeVideo.title,
            tags = activeVideo.tags,
            categoryLabel = categoryLabel
        )

        val remoteCandidates = when (
            val result = youTubeRepository.searchVideos(
                query = query,
                categoryId = activeVideo.categoryId.takeIf { it.isNotBlank() },
                regionCode = regionCode,
                maxResults = 20
            )
        ) {
            is ApiResult.Success -> result.data.videos
            is ApiResult.Failure -> emptyList()
        }

        val localPool = youTubeRepository.getCachedPool(limit = 160)
        val combined = (remoteCandidates + localPool).distinctBy { it.id }

        return rankRelated(
            activeVideo = activeVideo,
            candidates = combined,
            blockedIds = blocked,
            userSignals = signals,
            maxItems = maxItems
        )
    }

    fun rankRelated(
        activeVideo: VideoItem,
        candidates: List<VideoItem>,
        blockedIds: Set<String> = emptySet(),
        userSignals: List<InterestSignalEntity> = emptyList(),
        maxItems: Int = 18
    ): List<VideoItem> {
        val activeTitleTokens = TopicExtractor.tokenize(activeVideo.title).toSet()
        val activeTitleBigrams = TopicExtractor.extractBigrams(activeVideo.title)
        val activeTags = activeVideo.tags.flatMap { TopicExtractor.tokenize(it) }.toSet()
        val activeDescTokens = TopicExtractor.tokenize(activeVideo.description.take(500)).toSet()
        val signalMap = userSignals.associate { it.key to it.score }

        val scored = candidates
            .distinctBy { it.id }
            .filter { it.id != activeVideo.id && !blockedIds.contains(it.id) }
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

                // Base contextual similarity score
                var score = 0.0
                score += bigramOverlap * 6.0
                score += titleOverlap * 3.8
                score += tagOverlap * 2.2
                score += descOverlap * 0.6
                if (sameCategory) score += 2.8
                if (sameChannel) score += 3.5

                // Subtle personalization tie-breaker (never overrides context!)
                val userChBoost = (signalMap["ch:${candidate.channelId}"] ?: 0.0).coerceIn(0.0, 4.0) * 0.3
                val userCatBoost = (signalMap["cat:${candidate.categoryId}"] ?: 0.0).coerceIn(0.0, 4.0) * 0.25
                score += userChBoost + userCatBoost

                // Gentle quality/view tie-breaker
                score += candidate.viewCount?.let { ln((it + 10).toDouble()) * 0.08 } ?: 0.0

                ScoredCandidate(
                    video = candidate,
                    score = score,
                    hasTopicMatch = titleOverlap > 0 || bigramOverlap > 0 || tagOverlap > 0 || sameChannel
                )
            }

        // Strict context filtering: prefer videos that actually share topic/title/tags/channel
        // and reject unrelated categories (e.g., cooking/beauty during a GTA gaming session)
        val strictlyRelated = scored
            .filter { item ->
                val sameCat = activeVideo.categoryId.isNotBlank() &&
                    item.video.categoryId == activeVideo.categoryId
                item.hasTopicMatch || sameCat
            }
            .sortedByDescending { it.score }

        val finalPool = if (strictlyRelated.size >= 4) {
            strictlyRelated
        } else {
            scored.filter { it.hasTopicMatch }.sortedByDescending { it.score }
        }

        // Cap same-channel videos so users discover similar creators too
        val result = mutableListOf<VideoItem>()
        val perChannel = mutableMapOf<String, Int>()
        for (entry in finalPool) {
            if (result.size >= maxItems) break
            val ch = entry.video.channelId
            val count = perChannel[ch] ?: 0
            if (count < 4) {
                result.add(entry.video)
                perChannel[ch] = count + 1
            }
        }
        return result
    }

    private data class ScoredCandidate(
        val video: VideoItem,
        val score: Double,
        val hasTopicMatch: Boolean
    )
}
