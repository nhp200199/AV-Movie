package com.av.movie.presentation.navigation

import com.av.movie.domain.model.Category
import kotlinx.serialization.Serializable

@Serializable
object Main

@Serializable
object Home
@Serializable
object Explore
@Serializable
object Search
@Serializable
object ExploreFilter
@Serializable
object GenreFilter
@Serializable
object YearFilter
@Serializable
object CountryFilter
@Serializable
object Setting
@Serializable
object Favourites
@Serializable
object Download

@Serializable
data class CategoryDetail(val category: Category)

@Serializable
data class GenreDetail(val genreId: Int, val genreName: String)

@Serializable
object NestedHome
@Serializable
object ExploreNested
@Serializable
object FavouritesNested

@Serializable
data class MovieDetail(val movie: MovieNavPayload)

@Serializable
data class VideoPlayer(
    val videoId: String,
    val title: String = "",
    val subtitle: String = "",
    val movieId: Int = -1,
    val movieTitle: String = "",
    val movieTitleEn: String = "",
    val backdropPath: String = "",
    val startSeconds: Float = 0f,
    val trackProgress: Boolean = false,
    val entrySource: String = "movie_detail"
)