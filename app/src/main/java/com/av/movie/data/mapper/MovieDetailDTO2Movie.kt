package com.av.movie.data.mapper

import com.av.movie.data.model.MovieDetailDTO
import com.av.movie.domain.model.Genre
import com.av.movie.domain.model.MovieDetail
import java.util.Locale
import javax.inject.Inject

class MovieDetailDTO2Movie @Inject constructor() : Mapper<MovieDetailDTO, MovieDetail> {
    override fun map(input: MovieDetailDTO): MovieDetail {
        val originalLanguage = input.originalLanguage.orEmpty()
        val countryCode = input.productionCountries
            .orEmpty()
            .firstOrNull { !it.iso31661.isNullOrBlank() }
            ?.iso31661
            ?.trim()
            ?.uppercase(Locale.ENGLISH)
            ?: input.originCountry.orEmpty().firstOrNull { it.isNotBlank() }?.trim()?.uppercase(Locale.ENGLISH)
            ?: ""
        val country = input.productionCountries
            .orEmpty()
            .firstOrNull { !it.name.isNullOrBlank() }
            ?.name
            ?.trim()
            ?: input.originCountry.orEmpty().firstOrNull { it.isNotBlank() }
            ?: originalLanguage

        return MovieDetail(
            adult = input.adult ?: false,
            genres = input.genres.orEmpty().map {
                Genre(id = it.id, name = normalizeGenreName(it.name))
            },
            id = input.id,
            originalTitle = input.originalTitle.orEmpty(),
            overview = input.overview.orEmpty(),
            popularity = input.popularity ?: 0.0,
            releaseDate = input.releaseDate.orEmpty(),
            title = input.title.orEmpty(),
            video = input.video ?: false,
            voteAverage = input.voteAverage ?: 0.0,
            voteCount = input.voteCount ?: 0,
            backdropPath = input.backdropPath.orEmpty(),
            originalLanguage = originalLanguage,
            posterPath = input.posterPath.orEmpty(),
            duration = input.runtime ?: 0,
            isFavorite = false,
            country = country,
            countryCode = countryCode
        )
    }
}