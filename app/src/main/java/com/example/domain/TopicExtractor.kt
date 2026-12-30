package com.example.domain

import java.util.Locale

object TopicExtractor {
    private val STOP_WORDS = setOf(
        "the", "and", "for", "that", "this", "with", "from", "your", "have", "are",
        "was", "were", "will", "would", "could", "should", "what", "when", "where",
        "which", "while", "who", "how", "why", "you", "our", "out", "all", "new",
        "official", "video", "videos", "full", "watch", "live", "part", "ep", "episode",
        "hd", "4k", "1080p", "2024", "2025", "2026", "feat", "ft", "vs", "via", "into",
        "about", "more", "most", "some", "best", "top", "just", "now", "here", "there",
        "only", "very", "can", "get", "got", "one", "two", "its", "not", "but", "been",
        "than", "then", "also", "like", "make", "made", "using", "real", "first", "last"
    )

    private val NON_ALNUM = Regex("[^a-z0-9\\s]+")
    private val WHITESPACE = Regex("\\s+")
    private val URL_REGEX = Regex("https?://\\S+")

    fun tokenize(text: String): List<String> {
        if (text.isBlank()) return emptyList()
        val cleaned = text.lowercase(Locale.US)
            .replace(URL_REGEX, " ")
            .replace(NON_ALNUM, " ")
            .replace(WHITESPACE, " ")
            .trim()
        if (cleaned.isEmpty()) return emptyList()
        return cleaned.split(" ")
            .filter { token ->
                token.length >= 2 &&
                    !STOP_WORDS.contains(token) &&
                    !token.all { it.isDigit() }
            }
    }

    fun extractKeyTopics(title: String, tags: List<String>, description: String, maxTopics: Int = 10): List<String> {
        val weighted = mutableMapOf<String, Int>()
        tokenize(title).forEach { weighted[it] = (weighted[it] ?: 0) + 4 }
        tags.take(12).flatMap { tokenize(it) }.forEach { weighted[it] = (weighted[it] ?: 0) + 3 }
        tokenize(description.take(400)).take(30).forEach { weighted[it] = (weighted[it] ?: 0) + 1 }
        return weighted.entries
            .sortedByDescending { it.value }
            .take(maxTopics)
            .map { it.key }
    }

    fun extractBigrams(text: String): Set<String> {
        val tokens = tokenize(text)
        if (tokens.size < 2) return emptySet()
        return buildSet {
            for (i in 0 until tokens.size - 1) {
                add("${tokens[i]} ${tokens[i + 1]}")
            }
        }
    }

    fun buildRelatedSearchQuery(title: String, tags: List<String>, categoryLabel: String?): String {
        val titleTokens = tokenize(title).distinct()
        val prioritized = mutableListOf<String>()
        titleTokens.take(4).forEach { prioritized.add(it) }
        if (prioritized.size < 3) {
            tags.flatMap { tokenize(it) }.distinct().forEach {
                if (prioritized.size < 4 && !prioritized.contains(it)) prioritized.add(it)
            }
        }
        if (!categoryLabel.isNullOrBlank() && prioritized.size < 4) {
            val catToken = categoryLabel.lowercase(Locale.US)
            if (prioritized.none { it.contains(catToken) }) prioritized.add(catToken)
        }
        return prioritized.joinToString(" ").ifBlank { title.take(50) }
    }
}
