package com.av.movie.domain.usecase

import com.av.movie.data.model.ResultData
import com.av.movie.domain.model.Cast
import com.av.movie.domain.model.Genre
import com.av.movie.domain.model.Movie
import com.av.movie.domain.model.MovieDetail
import com.av.movie.domain.model.MoviePage
import com.av.movie.domain.model.SearchedMovieHistoryEntry
import com.av.movie.domain.model.Video
import com.av.movie.domain.repository.MovieRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

class GetSearchedMoviesUseCaseTest {

    @Test
    fun invoke_returnsEmptyListWhenEntriesAreEmpty() = runBlocking {
        val repository = FakeMovieRepository { _ ->
            error("Should not be called")
        }

        val result = GetSearchedMoviesUseCase(repository)(emptyList())

        assertTrue(result.isEmpty())
        assertEquals(0, repository.detailCallCount.get())
    }

    @Test
    fun invoke_fetchesInParallelAndPreservesDescendingSelectionOrder() = runBlocking {
        val activeCalls = AtomicInteger(0)
        val maxConcurrentCalls = AtomicInteger(0)

        val repository = FakeMovieRepository { id ->
            val current = activeCalls.incrementAndGet()
            maxConcurrentCalls.updateAndGet { prev -> maxOf(prev, current) }
            try {
                // Newer movie (id = 3) takes longest so response arrival order is reversed
                when (id) {
                    3 -> delay(90L)
                    2 -> delay(45L)
                    1 -> delay(10L)
                }
                ResultData.Success(sampleMovieDetail(id = id, title = "Movie $id"))
            } finally {
                activeCalls.decrementAndGet()
            }
        }

        val entries = listOf(
            SearchedMovieHistoryEntry(movieId = 1, selectedAtMillis = 1_000L),
            SearchedMovieHistoryEntry(movieId = 3, selectedAtMillis = 3_000L),
            SearchedMovieHistoryEntry(movieId = 2, selectedAtMillis = 2_000L)
        )

        val movies = GetSearchedMoviesUseCase(repository)(entries)

        assertEquals(3, maxConcurrentCalls.get())
        assertEquals(listOf(3, 2, 1), movies.map { it.id })
    }

    @Test
    fun invoke_skipsFailedItemsAndKeepsSuccessfulItemsInOrder() = runBlocking {
        val repository = FakeMovieRepository { id ->
            when (id) {
                10 -> ResultData.ApiError("not found")
                20 -> ResultData.Success(sampleMovieDetail(id = 20, title = "Second"))
                30 -> ResultData.OperationError(RuntimeException("timeout"))
                40 -> throw IllegalStateException("unexpected error")
                50 -> ResultData.Success(sampleMovieDetail(id = 50, title = "Fifth"))
                else -> ResultData.ApiError("unknown")
            }
        }

        val entries = listOf(
            SearchedMovieHistoryEntry(movieId = 50, selectedAtMillis = 5_000L),
            SearchedMovieHistoryEntry(movieId = 40, selectedAtMillis = 4_000L),
            SearchedMovieHistoryEntry(movieId = 30, selectedAtMillis = 3_000L),
            SearchedMovieHistoryEntry(movieId = 20, selectedAtMillis = 2_000L),
            SearchedMovieHistoryEntry(movieId = 10, selectedAtMillis = 1_000L)
        )

        val movies = GetSearchedMoviesUseCase(repository)(entries)

        assertEquals(listOf(50, 20), movies.map { it.id })
        assertEquals(listOf("Fifth", "Second"), movies.map { it.title })
    }

    @Test
    fun invoke_returnsEmptyListWhenAllRequestsFail() = runBlocking {
        val repository = FakeMovieRepository { id ->
            when (id) {
                1 -> ResultData.ApiError("error")
                else -> ResultData.OperationError(Exception("network"))
            }
        }

        val entries = listOf(
            SearchedMovieHistoryEntry(movieId = 1, selectedAtMillis = 2_000L),
            SearchedMovieHistoryEntry(movieId = 2, selectedAtMillis = 1_000L)
        )

        val movies = GetSearchedMoviesUseCase(repository)(entries)

        assertTrue(movies.isEmpty())
    }

    @Test
    fun invoke_mapsMovieDetailFieldsToMovie() = runBlocking {
        val detail = MovieDetail(
            adult = true,
            backdropPath = "/backdrop_550.jpg",
            genres = listOf(Genre(18, "Drama"), Genre(53, "Thriller")),
            id = 550,
            originalLanguage = "en",
            originalTitle = "Fight Club Original",
            overview = "An insomniac office worker...",
            popularity = 99.5,
            posterPath = "/poster_550.jpg",
            releaseDate = "1999-10-15",
            title = "Fight Club",
            video = false,
            voteAverage = 8.4,
            voteCount = 29000,
            duration = 139,
            isFavorite = true,
            country = "United States"
        )
        val repository = FakeMovieRepository { ResultData.Success(detail) }

        val movies = GetSearchedMoviesUseCase(repository)(
            listOf(SearchedMovieHistoryEntry(movieId = 550, selectedAtMillis = 1_000L))
        )

        assertEquals(1, movies.size)
        val movie = movies.first()
        assertEquals(550, movie.id)
        assertEquals("Fight Club", movie.title)
        assertEquals("/backdrop_550.jpg", movie.backdropPath)
        assertEquals("/poster_550.jpg", movie.posterPath)
        assertEquals(listOf(18, 53), movie.genreIds)
        assertEquals(8.4, movie.voteAverage, 0.001)
        assertEquals(true, movie.isFavorite)
    }

    @Test(expected = CancellationException::class)
    fun invoke_rethrowsCancellationException() {
        runBlocking {
            val repository = FakeMovieRepository {
                throw CancellationException("cancelled")
            }

            GetSearchedMoviesUseCase(repository)(
                listOf(SearchedMovieHistoryEntry(movieId = 1, selectedAtMillis = 1_000L))
            )
        }
    }

    private class FakeMovieRepository(
        private val onGetDetail: suspend (Int) -> ResultData<MovieDetail, String>
    ) : MovieRepository {
        val detailCallCount = AtomicInteger(0)

        override suspend fun getMovieDetail(id: Int): ResultData<MovieDetail, String> {
            detailCallCount.incrementAndGet()
            return onGetDetail(id)
        }

        override suspend fun getNowPlayingMovies(page: Int) = ResultData.Success(emptyList<Movie>())
        override suspend fun getPopularMovies(page: Int) = ResultData.Success(emptyList<Movie>())
        override suspend fun getTopRatedMovies(page: Int) = ResultData.Success(emptyList<Movie>())
        override suspend fun getUpcomingMovies(page: Int) = ResultData.Success(emptyList<Movie>())
        override suspend fun getMoviesByGenre(genreId: Int, page: Int) =
            ResultData.Success(MoviePage(emptyList(), page, 1))
        override suspend fun searchMovie(query: String) = ResultData.Success(emptyList<Movie>())
        override suspend fun getRecommendationsForMovie(id: Int) = ResultData.Success(emptyList<Movie>())
        override suspend fun getCastForMovie(id: Int) = ResultData.Success(emptyList<Cast>())
        override suspend fun getVideoForMovie(id: Int) = ResultData.Success(emptyList<Video>())
        override suspend fun getMovieGenres() = ResultData.Success(emptyList<Genre>())
    }

    private fun sampleMovieDetail(id: Int, title: String) = MovieDetail(
        adult = false,
        backdropPath = "/backdrop_$id.jpg",
        genres = listOf(Genre(28, "Action")),
        id = id,
        originalLanguage = "en",
        originalTitle = title,
        overview = "Overview $id",
        popularity = 100.0,
        posterPath = "/poster_$id.jpg",
        releaseDate = "2024-01-01",
        title = title,
        video = false,
        voteAverage = 8.0,
        voteCount = 100,
        duration = 120
    )
}
