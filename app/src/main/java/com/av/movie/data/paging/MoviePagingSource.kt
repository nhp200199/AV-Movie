package com.av.movie.data.paging

import androidx.paging.PagingSource
import androidx.paging.PagingState
import com.av.movie.data.model.ResultData
import com.av.movie.domain.model.Category
import com.av.movie.domain.model.Movie
import com.av.movie.domain.model.MovieListingSource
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
            is MovieListingSource.ByCategory -> {
                val response = when (source.category) {
                    Category.POPULAR -> movieRepository.getPopularMovies(currentPage)
                    Category.TOP_RATED -> movieRepository.getTopRatedMovies(currentPage)
                }
                when (response) {
                    is ResultData.ApiError -> LoadResult.Error(Exception(response.body.ifBlank { "API ERROR" }))
                    is ResultData.OperationError -> LoadResult.Error(response.exception)
                    is ResultData.Success -> LoadResult.Page(
                        data = response.data,
                        prevKey = prevKey,
                        nextKey = if (response.data.isEmpty()) null else currentPage + 1
                    )
                }
            }

            is MovieListingSource.ByGenre -> {
                when (val response = movieRepository.getMoviesByGenre(source.genreId, currentPage)) {
                    is ResultData.ApiError -> LoadResult.Error(Exception(response.body.ifBlank { "API ERROR" }))
                    is ResultData.OperationError -> LoadResult.Error(response.exception)
                    is ResultData.Success -> {
                        val moviePage = response.data
                        val reachedEnd = moviePage.movies.isEmpty() || moviePage.page >= moviePage.totalPages
                        LoadResult.Page(
                            data = moviePage.movies,
                            prevKey = prevKey,
                            nextKey = if (reachedEnd) null else currentPage + 1
                        )
                    }
                }
            }
        }
    }
}