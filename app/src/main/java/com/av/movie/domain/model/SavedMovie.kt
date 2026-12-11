package com.av.movie.domain.model

/**
 * Pure Kotlin domain model representing a movie saved by the user.
 */
data class SavedMovie(
    val movieId: Int,
    val title: String,
    val posterPath: String,
    val backdropPath: String,
    val voteAverage: Double,
    val releaseDate: String,
    val savedAtMillis: Long
) {
    /**
     * Converts this saved movie record into a [Movie] for grid rendering and navigation.
     */
    fun toMovie(): Movie = Movie(
        adult = false,
        backdropPath = backdropPath,
        genreIds = emptyList(),
        id = movieId,
        originalLanguage = "",
        originalTitle = title,
        overview = "",
        popularity = 0.0,
        posterPath = posterPath,
        releaseDate = releaseDate,
        title = title,
        video = false,
        voteAverage = voteAverage,
        voteCount = 0,
        isFavorite = true
    )
}