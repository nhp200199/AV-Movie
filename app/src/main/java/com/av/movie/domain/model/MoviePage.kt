package com.av.movie.domain.model

data class MoviePage(
    val movies: List<Movie>,
    val page: Int,
    val totalPages: Int
)

sealed interface MovieListingSource {
    data class ByCategory(val category: Category) : MovieListingSource
    data class ByGenre(val genreId: Int) : MovieListingSource
}