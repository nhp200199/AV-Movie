package com.av.movie.data.paging

import androidx.paging.PagingSource
import androidx.paging.PagingState
import com.av.movie.core.network.ApiHttpException
import com.av.movie.data.model.ResultData
import com.av.movie.domain.model.Category
import com.av.movie.domain.model.Movie
import com.av.movie.domain.model.MovieDiscoverFilter
import com.av.movie.domain.model.MovieListingSource
import com.av.movie.domain.model.MoviePage
import com.av.movie.domain.repository.MovieRepository

class MoviePagingSource(
    private val movieRepository: MovieRepository,
    private val source: MovieListingSource = MovieListingSource.ByCategory(Category.POPULAR)
) : PagingSource<Int, Movie>() {
    override fun getRefreshKey(state: PagingState<Int, Movie>): Int? {
        return state.anchorPosition?.let { anchorPosition ->
            val anchorPage = state.closestPageToPosition(anchorPosition)
            anchorPage?.prevKey?.plus(1) ?: anchorPage?.nextKey?.minus(1)
        }
    }

    override suspend fun load(params: LoadParams<Int>): LoadResult<Int, Movie> {
        val currentPage = params.key ?: 1
        val prevKey = if (currentPage == 1) null else currentPage - 1

        return when (source) {
            is MovieListingSource.ByCategory -> when (val category = source.category) {
                Category.POPULAR -> movieRepository.getPopularMovies(currentPage)
                    .toListLoadResult(prevKey = prevKey, currentPage = currentPage)

                Category.TOP_RATED -> movieRepository.getTopRatedMovies(currentPage)
                    .toListLoadResult(prevKey = prevKey, currentPage = currentPage)

                Category.ANIME_HOT,
                Category.VIETNAMESE_CINEMA,
                Category.CHINESE_HISTORICAL,
                Category.KOREAN_DRAMA -> {
                    val filter = requireNotNull(category.discoverFilter)
                    movieRepository.discoverMovies(filter, currentPage)
                        .toPageLoadResult(prevKey = prevKey, currentPage = currentPage)
                }
            }

            is MovieListingSource.ByGenre -> {
                movieRepository.getMoviesByGenre(source.genreId, currentPage)
                    .toPageLoadResult(prevKey = prevKey, currentPage = currentPage)
            }
        }
    }

    private fun ResultData<List<Movie>, String>.toListLoadResult(
        prevKey: Int?,
        currentPage: Int
    ): LoadResult<Int, Movie> = when (this) {
        is ResultData.ApiError -> LoadResult.Error(ApiHttpException(statusCode = statusCode, errorBody = body))
        is ResultData.OperationError -> LoadResult.Error(exception)
        is ResultData.Success -> LoadResult.Page(
            data = data,
            prevKey = prevKey,
            nextKey = if (data.isEmpty()) null else currentPage + 1
        )
    }

    private fun ResultData<MoviePage, String>.toPageLoadResult(
        prevKey: Int?,
        currentPage: Int
    ): LoadResult<Int, Movie> = when (this) {
        is ResultData.ApiError -> LoadResult.Error(ApiHttpException(statusCode = statusCode, errorBody = body))
        is ResultData.OperationError -> LoadResult.Error(exception)
        is ResultData.Success -> {
            val moviePage = data
            val reachedEnd = moviePage.movies.isEmpty() || moviePage.page >= moviePage.totalPages
            LoadResult.Page(
                data = moviePage.movies,
                prevKey = prevKey,
                nextKey = if (reachedEnd) null else currentPage + 1
            )
        }
    }
}