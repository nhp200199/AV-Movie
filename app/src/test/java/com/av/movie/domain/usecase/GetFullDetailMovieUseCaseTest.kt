package com.av.movie.domain.usecase

import com.av.movie.data.model.ResultData
import com.av.movie.dataTest.MODEL_CASTS
import com.av.movie.dataTest.MODEL_GLADIATOR_VIDEO
import com.av.movie.dataTest.MODEL_MOVIE_DETAIL
import com.av.movie.dataTest.MODEL_POPULAR_MOVIES
import com.av.movie.domain.model.Cast
import com.av.movie.domain.model.Genre
import com.av.movie.domain.model.Movie
import com.av.movie.domain.model.MovieDetail
import com.av.movie.domain.model.Video
import com.av.movie.domain.repository.MovieRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GetFullDetailMovieUseCaseTest {

    @Test
    fun invoke_returnsSuccessWhenAllRequestsSucceed() = runBlocking {
        val useCase = GetFullDetailMovieUseCase(FakeMovieRepository(shouldFailDetail = false))

        val result = useCase(MODEL_MOVIE_DETAIL.id)

        assertTrue(result is ResultData.Success)
        val data = (result as ResultData.Success).data
        assertEquals(MODEL_MOVIE_DETAIL, data.movieDetail)
        assertEquals(MODEL_CASTS, data.casts)
        assertEquals(MODEL_GLADIATOR_VIDEO, data.videos)
        assertEquals(MODEL_POPULAR_MOVIES, data.recommendations)
    }

    @Test
    fun invoke_returnsOperationErrorWhenAnyRequestFails() = runBlocking {
        val useCase = GetFullDetailMovieUseCase(FakeMovieRepository(shouldFailDetail = true))

        val result = useCase(MODEL_MOVIE_DETAIL.id)

        assertTrue(result is ResultData.OperationError)
    }

    private class FakeMovieRepository(
        private val shouldFailDetail: Boolean
    ) : MovieRepository {
        override suspend fun getNowPlayingMovies(page: Int): ResultData<List<Movie>, String> =
            ResultData.Success(emptyList())

        override suspend fun getPopularMovies(page: Int): ResultData<List<Movie>, String> =
            ResultData.Success(emptyList())

        override suspend fun getTopRatedMovies(page: Int): ResultData<List<Movie>, String> =
            ResultData.Success(emptyList())

        override suspend fun getUpcomingMovies(page: Int): ResultData<List<Movie>, String> =
            ResultData.Success(emptyList())

        override suspend fun searchMovie(query: String): ResultData<List<Movie>, String> =
            ResultData.Success(emptyList())

        override suspend fun getRecommendationsForMovie(id: Int): ResultData<List<Movie>, String> =
            ResultData.Success(MODEL_POPULAR_MOVIES)

        override suspend fun getMovieDetail(id: Int): ResultData<MovieDetail, String> =
            if (shouldFailDetail) ResultData.OperationError(Exception("Network error"))
            else ResultData.Success(MODEL_MOVIE_DETAIL)

        override suspend fun getCastForMovie(id: Int): ResultData<List<Cast>, String> =
            ResultData.Success(MODEL_CASTS)

        override suspend fun getVideoForMovie(id: Int): ResultData<List<Video>, String> =
            ResultData.Success(MODEL_GLADIATOR_VIDEO)

        override suspend fun getMovieGenres(): ResultData<List<Genre>, String> =
            ResultData.Success(emptyList())

        override fun getMoviePreview(id: Int): Movie? = null
    }
}