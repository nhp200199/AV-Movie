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