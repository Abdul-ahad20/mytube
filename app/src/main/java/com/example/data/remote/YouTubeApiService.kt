package com.example.data.remote

import retrofit2.http.GET
import retrofit2.http.Query

interface YouTubeApiService {
    @GET("videos")
    suspend fun getVideos(
        @Query("part") part: String = "snippet,contentDetails,statistics,status",
        @Query("chart") chart: String? = null,
        @Query("id") id: String? = null,
        @Query("videoCategoryId") videoCategoryId: String? = null,
        @Query("regionCode") regionCode: String? = null,
        @Query("maxResults") maxResults: Int = 20,
        @Query("pageToken") pageToken: String? = null,
        @Query("key") apiKey: String
    ): YouTubeVideosResponse

    @GET("search")
    suspend fun searchVideos(
        @Query("part") part: String = "snippet",
        @Query("q") query: String,
        @Query("type") type: String = "video",
        @Query("order") order: String = "relevance",
        @Query("videoDuration") videoDuration: String? = null,
        @Query("videoCategoryId") videoCategoryId: String? = null,
        @Query("safeSearch") safeSearch: String = "moderate",
        @Query("regionCode") regionCode: String? = null,
        @Query("maxResults") maxResults: Int = 20,
        @Query("pageToken") pageToken: String? = null,
        @Query("key") apiKey: String
    ): YouTubeSearchResponse

    @GET("channels")
    suspend fun getChannels(
        @Query("part") part: String = "snippet,statistics",
        @Query("id") id: String,
        @Query("key") apiKey: String
    ): YouTubeChannelsResponse
}
