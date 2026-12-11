package com.av.movie.domain.model

/**
 * Pure Kotlin domain model representing a movie selected from search results.
 */
data class SearchedMovie(
    val movieId: Int,
    val title: String,
    val posterPath: String,
    val backdropPath: String,
    val voteAverage: Double,
    val releaseDate: String,
    val selectedAtMillis: Long
) {
    /**
     * Converts this searched movie record into a [Movie] for row rendering and navigation.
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
        isFavorite = false
    )
}