package com.av.movie.core.utils

import com.av.movie.domain.model.ReviewSource
import java.net.URI

private val YOUTUBE_VIDEO_ID_REGEX = Regex("^[A-Za-z0-9_-]{11}$")
private val SAFE_YOUTUBE_ID_CHARS_REGEX = Regex("^[A-Za-z0-9_-]+$")

private val YOUTUBE_HOSTS = setOf(
    "youtube.com",
    "www.youtube.com",
    "m.youtube.com",
    "music.youtube.com",
    "youtube-nocookie.com",
    "www.youtube-nocookie.com"
)

private val YOUTUBE_WATCH_HOSTS = YOUTUBE_HOSTS + "youtu.be"

private val YOUTUBE_PATH_PREFIXES = setOf("embed", "shorts", "live", "v")

fun extractYouTubeVideoId(urlOrId: String): String? {
    val trimmed = urlOrId.trim()
    if (trimmed.isEmpty()) return null
    if (YOUTUBE_VIDEO_ID_REGEX.matches(trimmed)) return trimmed

    val normalizedUrl = if ("://" in trimmed) trimmed else "https://$trimmed"
    val uri = runCatching { URI(normalizedUrl) }.getOrNull() ?: return null
    val host = uri.host?.lowercase() ?: return null
    val pathSegments = uri.path
        ?.split('/')
        ?.filter { it.isNotEmpty() }
        .orEmpty()

    if (host == "youtu.be") {
        val candidate = pathSegments.firstOrNull()?.takeIf { YOUTUBE_VIDEO_ID_REGEX.matches(it) }
        return candidate
    }

    if (host !in YOUTUBE_HOSTS) return null

    if (pathSegments.firstOrNull() in YOUTUBE_PATH_PREFIXES) {
        val candidate = pathSegments.getOrNull(1)?.takeIf { YOUTUBE_VIDEO_ID_REGEX.matches(it) }
        if (candidate != null) return candidate
    }

    val queryVideoId = uri.rawQuery
        ?.split('&')
        ?.asSequence()
        ?.mapNotNull { param ->
            val parts = param.split('=', limit = 2)
            if (parts.size == 2 && parts[0] == "v") parts[1] else null
        }
        ?.firstOrNull { YOUTUBE_VIDEO_ID_REGEX.matches(it) }

    return queryVideoId
}

fun getYouTubeThumbnailUrl(videoId: String): String {
    val trimmedId = videoId.trim()
    if (trimmedId.isEmpty()) return ""
    return "https://img.youtube.com/vi/$trimmedId/hqdefault.jpg"
}

fun resolveMovieHeroImageUrl(
    selectedReview: ReviewSource?,
    posterPath: String,
    backdropPath: String
): String {
    val explicitThumbnail = selectedReview?.thumbnailUrl?.trim().orEmpty()
    if (explicitThumbnail.isNotEmpty()) {
        return explicitThumbnail
    }

    val reviewVideoId = selectedReview?.let { source ->
        source.videoId.trim().takeIf { it.isNotEmpty() } ?: extractYouTubeVideoId(source.youtubeUrl)
    }
    if (!reviewVideoId.isNullOrBlank()) {
        return getYouTubeThumbnailUrl(reviewVideoId)
    }

    val fallbackPath = posterPath.ifBlank { backdropPath }.trim()
    return if (fallbackPath.isEmpty()) "" else getFullPosterPath(fallbackPath)
}

fun isValidYouTubeWatchUrl(url: String): Boolean {
    val trimmed = url.trim()
    if (trimmed.isEmpty()) return false
    val uri = runCatching { URI(trimmed) }.getOrNull() ?: return false
    if (!uri.scheme.equals("https", ignoreCase = true)) return false
    if (!uri.userInfo.isNullOrEmpty()) return false
    val host = uri.host?.lowercase() ?: return false
    return host in YOUTUBE_WATCH_HOSTS
}

fun buildYouTubeWatchUrl(videoId: String, youtubeUrl: String = ""): String {
    val explicitUrl = youtubeUrl.trim()
    if (isValidYouTubeWatchUrl(explicitUrl)) return explicitUrl
    val trimmedId = videoId.trim()
    if (trimmedId.isEmpty() || !SAFE_YOUTUBE_ID_CHARS_REGEX.matches(trimmedId)) return ""
    return "https://www.youtube.com/watch?v=$trimmedId"
}

fun isPlayableYouTubeVideo(site: String, key: String): Boolean =
    site.trim().equals("YouTube", ignoreCase = true) && key.isNotBlank()