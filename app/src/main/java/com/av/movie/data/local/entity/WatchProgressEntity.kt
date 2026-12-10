package com.av.movie.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "watch_progress")
data class WatchProgressEntity(
    @PrimaryKey
    @ColumnInfo(name = "movie_id")
    val movieId: Int,
    @ColumnInfo(name = "video_id")
    val videoId: String,
    @ColumnInfo(name = "movie_title")
    val movieTitle: String,
    @ColumnInfo(name = "movie_title_en")
    val movieTitleEn: String = "",
    @ColumnInfo(name = "backdrop_path")
    val backdropPath: String,
    @ColumnInfo(name = "position_seconds")
    val positionSeconds: Float,
    @ColumnInfo(name = "duration_seconds")
    val durationSeconds: Float,
    @ColumnInfo(name = "last_watched_at_millis")
    val lastWatchedAtMillis: Long
)
