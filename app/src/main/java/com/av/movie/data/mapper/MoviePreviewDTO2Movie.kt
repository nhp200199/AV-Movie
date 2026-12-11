package com.av.movie.data.mapper

import com.av.movie.data.model.MoviePreviewDTO
import com.av.movie.domain.model.Movie
import javax.inject.Inject

class MoviePreviewDTO2Movie @Inject constructor() : Mapper<MoviePreviewDTO, Movie> {
    override fun map(input: MoviePreviewDTO): Movie {
        return Movie(
            adult = input.adult ?: false,
            backdropPath = input.backdropPath.orEmpty(),
            genreIds = input.genreIds.orEmpty(),
            id = input.id,
            originalLanguage = input.originalLanguage.orEmpty(),
            originalTitle = input.originalTitle.orEmpty(),
            overview = input.overview.orEmpty(),
            popularity = input.popularity ?: 0.0,
            posterPath = input.posterPath.orEmpty(),
            title = input.title.orEmpty(),
            releaseDate = input.releaseDate.orEmpty(),
            video = input.video ?: false,
            voteAverage = input.voteAverage ?: 0.0,
            voteCount = input.voteCount ?: 0
        )
    }
}