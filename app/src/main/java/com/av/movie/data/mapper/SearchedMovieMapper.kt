package com.av.movie.data.mapper

import com.av.movie.data.local.entity.SearchedMovieEntity
import com.av.movie.domain.model.SearchedMovie

fun SearchedMovieEntity.toDomain(): SearchedMovie = SearchedMovie(
    movieId = movieId,
    title = title,
    posterPath = posterPath,
    backdropPath = backdropPath,
    voteAverage = voteAverage,
    releaseDate = releaseDate,
    selectedAtMillis = selectedAtMillis
)

fun SearchedMovie.toEntity(): SearchedMovieEntity = SearchedMovieEntity(
    movieId = movieId,
    title = title,
    posterPath = posterPath,
    backdropPath = backdropPath,
    voteAverage = voteAverage,
    releaseDate = releaseDate,
    selectedAtMillis = selectedAtMillis
)