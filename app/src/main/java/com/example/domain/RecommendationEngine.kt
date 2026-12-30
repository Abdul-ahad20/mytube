package com.example.domain

import com.example.core.model.PersonalizationSummary
import com.example.core.model.VideoCategory
import com.example.core.model.VideoItem
import com.example.data.local.InterestSignalEntity
import com.example.data.local.PersonalizationDao
import com.example.data.local.WatchHistoryDao
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlin.math.exp
import kotlin.math.ln

class RecommendationEngine(
    private val personalizationDao: PersonalizationDao,
    private val watchHistoryDao: WatchHistoryDao
) {
    companion object {
        private const val HALF_LIFE_DAYS = 14.0
        private const val MS_PER_DAY = 86_400_000.0
        private const val WEIGHT_WATCH_START = 1.4
        private const val WEIGHT_COMPLETION_MAX = 2.2
        private const val WEIGHT_LIKE = 3.0
        private const val WEIGHT_SAVE = 2.2
        private const val WEIGHT_SEARCH_TOPIC = 1.4
        private const val WEIGHT_SELECTED_INTEREST = 6.5
        private const val WEIGHT_NOT_INTERESTED = -4.5
    }

    val summaryFlow: Flow<PersonalizationSummary> = combine(
        personalizationDao.observeSignals(),
        personalizationDao.observeNotInterested(),
        watchHistoryDao.observeHistory()
    ) { signals, blocked, history ->
        val topCategories = signals
            .filter { it.type == "category" && it.score > 0.1 }
            .sortedByDescending { it.score }
            .take(5)
            .map { it.label to it.score }
        val topChannels = signals
            .filter { it.type == "channel" && it.score > 0.1 }
            .sortedByDescending { it.score }
            .take(5)
            .map { it.label to it.score }
        val searchCount = signals.count { it.type == "search_topic" && it.score > 0.1 }
        PersonalizationSummary(
            topCategories = topCategories,
            topChannels = topChannels,
            blockedVideosCount = blocked.size,
            totalWatchEvents = history.sumOf { it.watchCount },
            searchSignalsCount = searchCount
        )
    }

    suspend fun recordVideoWatched(video: VideoItem, completionRatio: Float = 0f) {
        val delta = WEIGHT_WATCH_START + (completionRatio.coerceIn(0f, 1f) * WEIGHT_COMPLETION_MAX)
        applySignals(video, delta)
    }

    suspend fun recordVideoLiked(video: VideoItem, liked: Boolean) {
        applySignals(video, if (liked) WEIGHT_LIKE else -WEIGHT_LIKE * 0.5)
    }

    suspend fun recordVideoSaved(video: VideoItem, saved: Boolean) {
        applySignals(video, if (saved) WEIGHT_SAVE else -WEIGHT_SAVE * 0.4)
    }

    suspend fun recordSearchQuery(query: String) {
        val now = System.currentTimeMillis()
        TopicExtractor.tokenize(query).distinct().take(5).forEach { token ->
            upsertDecayed("search:$token", "search_topic", token, WEIGHT_SEARCH_TOPIC, now)
            upsertDecayed("topic:$token", "topic", token, WEIGHT_SEARCH_TOPIC * 0.65, now)
        }
    }

    suspend fun recordNotInterested(video: VideoItem) {
        applySignals(video, WEIGHT_NOT_INTERESTED)
    }

    suspend fun resetPersonalization() {
        personalizationDao.clearSignals()
        personalizationDao.clearNotInterested()
    }

    suspend fun rankForHome(
        candidates: List<VideoItem>,
        recentlyWatchedIds: Set<String>,
        selectedInterestIds: Set<String> = emptySet(),
        maxItems: Int = 18
    ): List<VideoItem> {
        val signals = personalizationDao.getSignalsSnapshot()
        val blocked = personalizationDao.getBlockedVideoIds().toSet()
        return rankCandidates(
            candidates = candidates,
            signals = signals,
            blockedIds = blocked,
            recentlyWatchedIds = recentlyWatchedIds,
            selectedInterestIds = selectedInterestIds,
            maxItems = maxItems
        )
    }

    suspend fun rankShortsForUser(
        candidates: List<VideoItem>,
        seenShortIds: Set<String>,
        recentlyWatchedIds: Set<String>,
        selectedInterestIds: Set<String> = emptySet(),
        maxItems: Int = 30
    ): List<VideoItem> {
        val signals = personalizationDao.getSignalsSnapshot()
        val blocked = personalizationDao.getBlockedVideoIds().toSet()
        return rankShortsCandidates(
            candidates = candidates,
            signals = signals,
            blockedIds = blocked,
            seenShortIds = seenShortIds,
            recentlyWatchedIds = recentlyWatchedIds,
            selectedInterestIds = selectedInterestIds,
            maxItems = maxItems
        )
    }

    fun rankShortsCandidates(
        candidates: List<VideoItem>,
        signals: List<InterestSignalEntity>,
        blockedIds: Set<String>,
        seenShortIds: Set<String>,
        recentlyWatchedIds: Set<String>,
        selectedInterestIds: Set<String> = emptySet(),
        maxItems: Int = 30,
        nowMillis: Long = System.currentTimeMillis()
    ): List<VideoItem> {
        val eligible = candidates
            .distinctBy { it.id }
            .filter { it.isShortForm && it.isEmbeddable && !blockedIds.contains(it.id) }
        if (eligible.isEmpty()) return emptyList()

        val catWeights = mutableMapOf<String, Double>()
        val channelWeights = mutableMapOf<String, Double>()
        val topicWeights = mutableMapOf<String, Double>()
        signals.forEach { sig ->
            val decayed = decayedScore(sig.score, sig.updatedAt, nowMillis)
            when (sig.type) {
                "category" -> catWeights[sig.key.removePrefix("cat:")] = decayed
                "channel" -> channelWeights[sig.key.removePrefix("ch:")] = decayed
                "topic", "search_topic" -> {
                    val clean = sig.key.removePrefix("topic:").removePrefix("search:")
                    topicWeights[clean] = (topicWeights[clean] ?: 0.0) + decayed
                }
            }
        }
        val selectedYoutubeCatIds = selectedInterestIds
            .mapNotNull { id -> VideoCategory.entries.firstOrNull { it.id == id }?.youtubeCategoryId }
            .toSet()

        val scored = eligible.map { video ->
            val catScore = (catWeights[video.categoryId] ?: 0.0) * 4.2
            val chScore = (channelWeights[video.channelId] ?: 0.0) * 3.5
            val interestBonus = if (selectedYoutubeCatIds.contains(video.categoryId)) 7.0 else 0.0
            val topics = TopicExtractor.extractKeyTopics(video.title, video.tags, video.description, maxTopics = 8)
            val topicScore = topics.sumOf { topicWeights[it] ?: 0.0 } * 2.2
            val popularityBonus = video.viewCount?.let { ln((it + 10).toDouble()) * 0.14 } ?: 0.0
            val seenPenalty = if (seenShortIds.contains(video.id)) -14.0 else 0.0
            val watchedPenalty = if (recentlyWatchedIds.contains(video.id)) -7.0 else 0.0
            video to (catScore + chScore + interestBonus + topicScore + popularityBonus + seenPenalty + watchedPenalty)
        }.sortedByDescending { it.second }

        val result = mutableListOf<VideoItem>()
        val channelCounts = mutableMapOf<String, Int>()
        val remaining = scored.toMutableList()
        while (result.size < maxItems && remaining.isNotEmpty()) {
            val pickIdx = remaining.indexOfFirst { (v, _) ->
                (channelCounts[v.channelId] ?: 0) < 2
            }.takeIf { it >= 0 } ?: 0
            val picked = remaining.removeAt(pickIdx).first
            result.add(picked)
            channelCounts[picked.channelId] = (channelCounts[picked.channelId] ?: 0) + 1
        }
        return result
    }

    fun rankCandidates(
        candidates: List<VideoItem>,
        signals: List<InterestSignalEntity>,
        blockedIds: Set<String>,
        recentlyWatchedIds: Set<String>,
        selectedInterestIds: Set<String> = emptySet(),
        maxItems: Int = 18,
        nowMillis: Long = System.currentTimeMillis()
    ): List<VideoItem> {
        val uniqueCandidates = candidates
            .distinctBy { it.id }
            .filterNot { blockedIds.contains(it.id) || it.isShortForm }

        if (uniqueCandidates.isEmpty()) return emptyList()

        val catWeights = mutableMapOf<String, Double>()
        val channelWeights = mutableMapOf<String, Double>()
        val topicWeights = mutableMapOf<String, Double>()

        signals.forEach { sig ->
            val decayed = decayedScore(sig.score, sig.updatedAt, nowMillis)
            when (sig.type) {
                "category" -> catWeights[sig.key.removePrefix("cat:")] = decayed
                "channel" -> channelWeights[sig.key.removePrefix("ch:")] = decayed
                "topic", "search_topic" -> {
                    val clean = sig.key.removePrefix("topic:").removePrefix("search:")
                    topicWeights[clean] = (topicWeights[clean] ?: 0.0) + decayed
                }
            }
        }

        // Apply explicit user-selected interests from Profile
        val selectedYoutubeCatIds = selectedInterestIds
            .mapNotNull { id -> VideoCategory.entries.firstOrNull { it.id == id }?.youtubeCategoryId }
            .toSet()

        val hasPersonalization = catWeights.values.any { it > 0.2 } ||
            channelWeights.values.any { it > 0.2 } ||
            topicWeights.values.any { it > 0.2 } ||
            selectedYoutubeCatIds.isNotEmpty()

        val hasStrongSignals = catWeights.values.any { it >= 2.0 } ||
            channelWeights.values.any { it >= 2.0 } ||
            selectedYoutubeCatIds.isNotEmpty()

        val scored = uniqueCandidates.map { video ->
            val catScore = (catWeights[video.categoryId] ?: 0.0) * 3.8
            val interestBonus = if (selectedYoutubeCatIds.contains(video.categoryId)) WEIGHT_SELECTED_INTEREST else 0.0
            val chScore = (channelWeights[video.channelId] ?: 0.0) * 3.2
            val topics = TopicExtractor.extractKeyTopics(video.title, video.tags, video.description, maxTopics = 8)
            val topicScore = topics.sumOf { (topicWeights[it] ?: 0.0) } * 1.8
            val popularityBonus = video.viewCount?.let { ln((it + 10).toDouble()) * 0.14 } ?: 0.0
            val repeatPenalty = if (recentlyWatchedIds.contains(video.id)) -2.8 else 0.0
            val affinityTotal = catScore + interestBonus + chScore + topicScore
            val total = if (hasPersonalization) {
                affinityTotal + popularityBonus + repeatPenalty
            } else {
                popularityBonus + repeatPenalty
            }
            Triple(video, total, affinityTotal > 0.25)
        }.sortedByDescending { it.second }

        // When user has strong watch/interest signals, strictly prioritize matching content first
        val prioritizedPool = if (hasStrongSignals) {
            val matched = scored.filter { it.third }
            if (matched.isNotEmpty()) matched + scored.filterNot { it.third } else scored
        } else {
            scored
        }

        val result = mutableListOf<VideoItem>()
        val channelCounts = mutableMapOf<String, Int>()
        val remaining = prioritizedPool.toMutableList()

        while (result.size < maxItems && remaining.isNotEmpty()) {
            val pickIndex = remaining.indexOfFirst { (video, _, _) ->
                (channelCounts[video.channelId] ?: 0) < 2
            }.takeIf { it >= 0 } ?: 0
            val picked = remaining.removeAt(pickIndex).first
            result.add(picked)
            channelCounts[picked.channelId] = (channelCounts[picked.channelId] ?: 0) + 1
        }
        return result
    }

    private suspend fun applySignals(video: VideoItem, delta: Double) {
        val now = System.currentTimeMillis()
        if (video.categoryId.isNotBlank()) {
            val catLabel = VideoCategory.fromYoutubeId(video.categoryId)?.label ?: "Category ${video.categoryId}"
            upsertDecayed("cat:${video.categoryId}", "category", catLabel, delta, now)
        }
        if (video.channelId.isNotBlank() && video.channelTitle.isNotBlank()) {
            upsertDecayed("ch:${video.channelId}", "channel", video.channelTitle, delta * 0.9, now)
        }
        val topics = TopicExtractor.extractKeyTopics(video.title, video.tags, video.description, maxTopics = 5)
        topics.forEach { topic ->
            upsertDecayed("topic:$topic", "topic", topic, delta * 0.55, now)
        }
    }

    private suspend fun upsertDecayed(key: String, type: String, label: String, delta: Double, now: Long) {
        val existing = personalizationDao.getSignal(key)
        val base = existing?.let { decayedScore(it.score, it.updatedAt, now) } ?: 0.0
        val updated = (base + delta).coerceIn(-10.0, 50.0)
        personalizationDao.upsertSignal(
            InterestSignalEntity(
                key = key,
                type = type,
                label = label,
                score = updated,
                updatedAt = now
            )
        )
    }

    private fun decayedScore(score: Double, updatedAtMillis: Long, nowMillis: Long): Double {
        val ageDays = ((nowMillis - updatedAtMillis).coerceAtLeast(0L)) / MS_PER_DAY
        return score * exp(-ln(2.0) * ageDays / HALF_LIFE_DAYS)
    }
}
