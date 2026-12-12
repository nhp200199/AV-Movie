package com.av.movie.domain.model

data class ReviewSource(
    val id: String,
    val title: String,
    val channelName: String,
    val youtubeUrl: String,
    val videoId: String,
    val thumbnailUrl: String = "",
    val durationSeconds: Int = 0,
    val isEmbeddable: Boolean = true
)

/**
 * Places in-app playable (embeddable) review sources first while preserving the relative
 * backend ranking within both playable and non-playable groups.
 */
fun List<ReviewSource>.prioritizePlayable(): List<ReviewSource> =
    sortedByDescending { it.isEmbeddable }