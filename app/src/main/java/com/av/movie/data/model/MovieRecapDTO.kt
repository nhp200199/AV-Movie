package com.av.movie.data.model

import com.google.gson.annotations.SerializedName

data class ResolveMovieRecapRequestDTO(
    @SerializedName("tmdb_id") val tmdbId: Int
)

data class MovieRecapResponseDTO(
    @SerializedName("tmdb_id") val tmdbId: Int = 0,
    @SerializedName("status") val status: String = "",
    @SerializedName("resolved_language") val resolvedLanguage: String? = null,
    @SerializedName("next_retry_at") val nextRetryAt: String? = null,
    @SerializedName("videos") val videos: List<MovieRecapVideoDTO>? = null
)

data class MovieRecapVideoDTO(
    @SerializedName("rank") val rank: Int = 0,
    @SerializedName("youtube_video_id") val youtubeVideoId: String = "",
    @SerializedName("youtube_url") val youtubeUrl: String = "",
    @SerializedName("title") val title: String = "",
    @SerializedName("channel_title") val channelTitle: String = "",
    @SerializedName("thumbnail_url") val thumbnailUrl: String = "",
    @SerializedName("duration_seconds") val durationSeconds: Int = 0,
    @SerializedName("language") val language: String = "",
    @SerializedName("view_count") val viewCount: Long = 0L,
    @SerializedName("comment_count") val commentCount: Long = 0L,
    @SerializedName("is_embeddable") val isEmbeddable: Boolean = true
)