package com.av.movie.data.mapper

import com.av.movie.data.local.entity.SavedMovieEntity
import com.av.movie.domain.model.SavedMovie

fun SavedMovieEntity.toDomain(): SavedMovie = SavedMovie(
    movieId = movieId,
    title = title,
    posterPath = posterPath,
    backdropPath = backdropPath,
    voteAverage = voteAverage,
    releaseDate = releaseDate,
    savedAtMillis = savedAtMillis
)

fun SavedMovie.toEntity(): SavedMovieEntity = SavedMovieEntity(
    movieId = movieId,
    title = title,
    posterPath = posterPath,
    backdropPath = backdropPath,
    voteAverage = voteAverage,
    releaseDate = releaseDate,
    savedAtMillis = savedAtMillis
)