package com.example.data.remote

import com.example.BuildConfig

/**
 * Developer-side API key provider.
 *
 * Configure YOUTUBE_API_KEY in `.env` (or via the AI Studio Secrets panel),
 * using `.env.example` as the template. The Secrets Gradle Plugin injects it
 * into `BuildConfig.YOUTUBE_API_KEY` at compile time.
 *
 * Normal end users are never asked to supply an API key.
 */
class ApiKeyProvider {

    private fun isValidCandidate(raw: String?): Boolean {
        if (raw.isNullOrBlank()) return false
        val trimmed = raw.trim()
        if (trimmed == "MY_YOUTUBE_API_KEY" || trimmed == "YOUR_API_KEY") return false
        return trimmed.length >= 20
    }

    fun getConfiguredKey(): String? {
        val buildKey = runCatching { BuildConfig.YOUTUBE_API_KEY }.getOrNull()
        return if (isValidCandidate(buildKey)) buildKey!!.trim() else null
    }

    fun isConfigured(): Boolean = getConfiguredKey() != null
}
