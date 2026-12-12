package com.av.movie.domain.model

/**
 * Lightweight domain model representing the saved playback progress for a movie review video.
 */
data class WatchProgress(
    val movieId: Int,
    val videoId: String,
    val movieTitle: String,
    val movieTitleEn: String = "",
    val backdropPath: String,
    val positionSeconds: Float,
    val durationSeconds: Float,
    val lastWatchedAtMillis: Long
) {
    val progressFraction: Float
        get() = if (durationSeconds > 0f) {
            (positionSeconds / durationSeconds).coerceIn(0f, 1f)
        } else {
            0f
        }

    fun titleFor(language: AppLanguage): String = when (language) {
        AppLanguage.ENGLISH -> movieTitleEn.ifBlank { movieTitle }
        AppLanguage.VIETNAMESE -> movieTitle.ifBlank { movieTitleEn }
    }

    fun toMovie(language: AppLanguage = AppLanguage.DEFAULT): Movie {
        val resolvedTitle = titleFor(language)
        return Movie(
            adult = false,
            backdropPath = backdropPath,
            genreIds = emptyList(),
            id = movieId,
            originalLanguage = "",
            originalTitle = movieTitleEn.ifBlank { resolvedTitle },
            overview = "",
            popularity = 0.0,
            posterPath = "",
            releaseDate = "",
            title = resolvedTitle,
            video = false,
            voteAverage = 0.0,
            voteCount = 0
        )
    }
}