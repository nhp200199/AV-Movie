package com.av.movie.data.repository

import com.av.movie.data.api.MovieApi
import com.av.movie.data.mapper.Mapper
import com.av.movie.data.model.CastListDTO
import com.av.movie.data.model.GenreDTO
import com.av.movie.data.model.MovieDetailDTO
import com.av.movie.data.model.MoviePreviewDTO
import com.av.movie.data.model.PagingDTO
import com.av.movie.data.model.ResultData
import com.av.movie.data.model.VideoListDTO
import com.av.movie.data.model.map
import com.av.movie.domain.model.Cast
import com.av.movie.domain.model.Genre
import com.av.movie.domain.model.Movie
import com.av.movie.domain.model.MovieDetail
import com.av.movie.domain.model.MovieDiscoverFilter
import com.av.movie.domain.model.MoviePage
import com.av.movie.domain.model.Video
import com.av.movie.domain.repository.LanguageRepository
import com.av.movie.domain.repository.MovieRepository
import javax.inject.Inject

class MovieRepositoryImp @Inject constructor(
    private val movieApi: MovieApi,
    private val moviePreviewMapper: Mapper<MoviePreviewDTO, Movie>,
    private val movieDetailMapper: Mapper<MovieDetailDTO, MovieDetail>,
    private val castMapper: Mapper<CastListDTO, @JvmSuppressWildcards List<Cast>>,
    private val videoMapper: Mapper<VideoListDTO, @JvmSuppressWildcards List<Video>>,
    private val genreMapper: Mapper<GenreDTO, @JvmSuppressWildcards List<Genre>>,
    private val languageRepository: LanguageRepository
) : MovieRepository {

    private val currentLanguageCode: String
        get() = languageRepository.currentLanguage.value.code

    override suspend fun getNowPlayingMovies(page: Int): ResultData<List<Movie>, String> =
        fetchMovies { movieApi.getNowPlayingMovies(page = page, language = currentLanguageCode) }

    override suspend fun getPopularMovies(page: Int): ResultData<List<Movie>, String> =
        fetchMovies { movieApi.getPopularMovies(page = page, language = currentLanguageCode) }

    override suspend fun getTopRatedMovies(page: Int): ResultData<List<Movie>, String> =
        fetchMovies { movieApi.getTopRatedMovies(page = page, language = currentLanguageCode) }

    override suspend fun getUpcomingMovies(page: Int): ResultData<List<Movie>, String> =
        fetchMovies { movieApi.getUpcomingMovies(page = page, language = currentLanguageCode) }

    override suspend fun getMoviesByGenre(genreId: Int, page: Int): ResultData<MoviePage, String> =
        movieApi.getMoviesByGenre(
            genreId = genreId,
            page = page,
            language = currentLanguageCode
        ).mapPagingToMoviePage()

    override suspend fun discoverMovies(filter: MovieDiscoverFilter, page: Int): ResultData<MoviePage, String> =
        movieApi.discoverMovies(
            page = page,
            language = currentLanguageCode,
            withGenres = filter.withGenres,
            withOriginalLanguage = filter.withOriginalLanguage,
            withOriginCountry = filter.withOriginCountry,
            withKeywords = filter.withKeywords,
            sortBy = filter.sortBy,
            minVoteCount = filter.minVoteCount,
            minVoteAverage = filter.minVoteAverage
        ).mapPagingToMoviePage()

    override suspend fun searchMovie(query: String): ResultData<List<Movie>, String> =
        fetchMovies { movieApi.searchMovie(query = query, language = currentLanguageCode) }

    override suspend fun getRecommendationsForMovie(id: Int): ResultData<List<Movie>, String> =
        fetchMovies { movieApi.getRecommendations(id = id, language = currentLanguageCode) }

    override suspend fun getMovieDetail(id: Int): ResultData<MovieDetail, String> =
        getMovieDetail(id = id, languageCode = currentLanguageCode)

    override suspend fun getMovieDetail(
        id: Int,
        languageCode: String
    ): ResultData<MovieDetail, String> =
        movieApi.getDetail(id = id, language = languageCode).map(movieDetailMapper::map)

    override suspend fun getCastForMovie(id: Int): ResultData<List<Cast>, String> =
        movieApi.getCasts(id).map(castMapper::map)

    override suspend fun getVideoForMovie(id: Int): ResultData<List<Video>, String> =
        movieApi.getVideosForMovie(id = id, language = currentLanguageCode).map(videoMapper::map)

    override suspend fun getMovieGenres(): ResultData<List<Genre>, String> =
        movieApi.getAllGenres(language = currentLanguageCode).map(genreMapper::map)

    private suspend fun fetchMovies(
        apiCall: suspend () -> ResultData<PagingDTO<MoviePreviewDTO>, String>
    ): ResultData<List<Movie>, String> {
        return apiCall().map { paging ->
            paging.results.orEmpty().map(moviePreviewMapper::map)
        }
    }

    private fun ResultData<PagingDTO<MoviePreviewDTO>, String>.mapPagingToMoviePage(): ResultData<MoviePage, String> =
        map { paging ->
            MoviePage(
                movies = paging.results.orEmpty().map(moviePreviewMapper::map),
                page = paging.page,
                totalPages = paging.totalPages
            )
        }
}