package com.av.movie.domain.model

data class SearchedMovieHistoryEntry(
    val movieId: Int,
    val selectedAtMillis: Long
)
