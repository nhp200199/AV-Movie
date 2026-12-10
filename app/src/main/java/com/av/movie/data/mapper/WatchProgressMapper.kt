package com.av.movie.data.mapper

import com.av.movie.data.local.entity.WatchProgressEntity
import com.av.movie.domain.model.WatchProgress

fun WatchProgressEntity.toDomain(): WatchProgress = WatchProgress(
    movieId = movieId,
    videoId = videoId,
    movieTitle = movieTitle,
    movieTitleEn = movieTitleEn,
    backdropPath = backdropPath,
    positionSeconds = positionSeconds,
    durationSeconds = durationSeconds,
    lastWatchedAtMillis = lastWatchedAtMillis
)

fun WatchProgress.toEntity(): WatchProgressEntity = WatchProgressEntity(
    movieId = movieId,
    videoId = videoId,
    movieTitle = movieTitle,
    movieTitleEn = movieTitleEn,
    backdropPath = backdropPath,
    positionSeconds = positionSeconds,
    durationSeconds = durationSeconds,
    lastWatchedAtMillis = lastWatchedAtMillis
)
