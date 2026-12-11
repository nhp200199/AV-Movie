package com.av.movie.presentation.screen.movieDetail

import com.av.movie.data.model.ResultData
import com.av.movie.domain.model.Cast
import com.av.movie.domain.model.Genre
import com.av.movie.domain.model.Movie
import com.av.movie.domain.model.MovieDetail
import com.av.movie.domain.model.MoviePage
import com.av.movie.domain.model.ReviewSource
import com.av.movie.domain.model.SavedMovie
import com.av.movie.domain.model.Video
import com.av.movie.domain.model.WatchProgress
import com.av.movie.domain.repository.MovieRepository
import com.av.movie.domain.repository.ReviewRepository
import com.av.movie.domain.repository.SavedMovieRepository
import com.av.movie.domain.repository.WatchProgressRepository
import com.av.movie.domain.usecase.GetFullDetailMovieUseCase
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MovieDetailViewModelTest {

    @Test
    fun isSaved_reflectsExistingDbStateWhenOpeningDetail() = runBlocking {
        val savedRepo = FakeSavedMovieRepository()
        savedRepo.saveMovie(
            SavedMovie(
                movieId = 558449,
                title = "Gladiator II",
                posterPath = "/poster.jpg",
                backdropPath = "/backdrop.jpg",
                voteAverage = 7.8,
                releaseDate = "2024-11-13",
                savedAtMillis = 1_000L
            )
        )
        val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val viewModel = createViewModel(savedRepo = savedRepo, testScope = testScope)
            val collector = testScope.launch { viewModel.isSaved.collect {} }

            assertFalse(viewModel.isSaved.value)

            viewModel.loadMovieDetail(sampleMovie(id = 558449))
            assertTrue(viewModel.isSaved.first { it })

            viewModel.loadMovieDetail(sampleMovie(id = 999))
            assertFalse(viewModel.isSaved.first { !it })

            collector.cancel()
        } finally {
            testScope.cancel()
        }
    }

    @Test
    fun toggleSave_savesDetailFieldsUnsavesAndUpdatesTimestampOnResave() = runBlocking {
        val savedRepo = FakeSavedMovieRepository()
        var now = 10_000L
        val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val viewModel = createViewModel(
                savedRepo = savedRepo,
                clock = { now },
                testScope = testScope
            )
            val collector = testScope.launch { viewModel.isSaved.collect {} }

            viewModel.loadMovieDetail(sampleMovie(id = 558449))
            viewModel.detailMovieState.first { it is MovieDetailUiState.Success }

            // Save
            viewModel.toggleSave()
            assertTrue(viewModel.isSaved.first { it })
            val firstSaved = savedRepo.observeSavedMovies().first().single()
            assertEquals(558449, firstSaved.movieId)
            assertEquals("Gladiator II Detail", firstSaved.title)
            assertEquals("/detail_poster.jpg", firstSaved.posterPath)
            assertEquals("/detail_backdrop.jpg", firstSaved.backdropPath)
            assertEquals(8.2, firstSaved.voteAverage, 0.001)
            assertEquals("2024-11-15", firstSaved.releaseDate)
            assertEquals(10_000L, firstSaved.savedAtMillis)

            // Unsave
            viewModel.toggleSave()
            assertFalse(viewModel.isSaved.first { !it })
            assertTrue(savedRepo.observeSavedMovies().first().isEmpty())

            // Re-save with newer timestamp
            now = 25_000L
            viewModel.toggleSave()
            assertTrue(viewModel.isSaved.first { it })
            val resaved = savedRepo.observeSavedMovies().first().single()
            assertEquals(25_000L, resaved.savedAtMillis)

            collector.cancel()
        } finally {
            testScope.cancel()
        }
    }

    @Test
    fun toggleSave_whileDetailLoadingOrError_fallsBackToPreviewMovie() = runBlocking {
        val savedRepo = FakeSavedMovieRepository()
        val detailGate = CompletableDeferred<ResultData<MovieDetail, String>>()
        val movieRepo = FakeMovieRepository(detailResponse = { detailGate.await() })
        val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val viewModel = createViewModel(
                movieRepo = movieRepo,
                savedRepo = savedRepo,
                clock = { 5_000L },
                testScope = testScope
            )
            val collector = testScope.launch { viewModel.isSaved.collect {} }

            viewModel.loadMovieDetail(sampleMovie(id = 777, title = "Preview Title"))
            assertTrue(viewModel.detailMovieState.value is MovieDetailUiState.Loading)

            // Save while still Loading
            viewModel.toggleSave()
            assertTrue(viewModel.isSaved.first { it })
            val savedWhileLoading = savedRepo.observeSavedMovies().first().single()
            assertEquals(777, savedWhileLoading.movieId)
            assertEquals("Preview Title", savedWhileLoading.title)
            assertEquals("/preview_poster.jpg", savedWhileLoading.posterPath)

            // Complete with API error -> state becomes Error, saved state remains true, can unsave
            detailGate.complete(ResultData.ApiError("network error"))
            viewModel.detailMovieState.first { it is MovieDetailUiState.Error }
            assertTrue(viewModel.isSaved.value)

            viewModel.toggleSave()
            assertFalse(viewModel.isSaved.first { !it })
            assertTrue(savedRepo.observeSavedMovies().first().isEmpty())

            collector.cancel()
        } finally {
            testScope.cancel()
        }
    }

    private fun createViewModel(
        movieRepo: MovieRepository = FakeMovieRepository(),
        savedRepo: SavedMovieRepository = FakeSavedMovieRepository(),
        clock: () -> Long = { 1_000L },
        testScope: CoroutineScope
    ): MovieDetailViewModel = MovieDetailViewModel(
        getFullDetailMovieUseCase = GetFullDetailMovieUseCase(movieRepo),
        reviewRepository = FakeReviewRepository(),
        watchProgressRepository = FakeWatchProgressRepository(),
        savedMovieRepository = savedRepo,
        clock = clock,
        coroutineScopeOverride = testScope
    )

    private fun sampleMovie(
        id: Int,
        title: String = "Gladiator II"
    ) = Movie(
        adult = false,
        backdropPath = "/preview_backdrop.jpg",
        genreIds = listOf(28),
        id = id,
        originalLanguage = "en",
        originalTitle = title,
        overview = "Preview overview",
        popularity = 100.0,
        posterPath = "/preview_poster.jpg",
        releaseDate = "2024-11-13",
        title = title,
        video = false,
        voteAverage = 7.5,
        voteCount = 100
    )

    private class FakeSavedMovieRepository : SavedMovieRepository {
        private val items = MutableStateFlow<Map<Int, SavedMovie>>(emptyMap())

        override fun observeSavedMovies(): Flow<List<SavedMovie>> =
            items.map { map -> map.values.sortedByDescending { it.savedAtMillis } }

        override fun observeIsSaved(movieId: Int): Flow<Boolean> =
            items.map { it.containsKey(movieId) }

        override suspend fun saveMovie(movie: SavedMovie) {
            items.value = items.value + (movie.movieId to movie)
        }

        override suspend fun unsaveMovie(movieId: Int) {
            items.value = items.value - movieId
        }
    }

    private class FakeMovieRepository(
        private val detailResponse: suspend (Int) -> ResultData<MovieDetail, String> = { id ->
            ResultData.Success(
                MovieDetail(
                    adult = false,
                    backdropPath = "/detail_backdrop.jpg",
                    genres = listOf(Genre(28, "Action")),
                    id = id,
                    originalLanguage = "en",
                    originalTitle = "Gladiator II Detail",
                    overview = "Detail overview",
                    popularity = 200.0,
                    posterPath = "/detail_poster.jpg",
                    releaseDate = "2024-11-15",
                    title = "Gladiator II Detail",
                    video = false,
                    voteAverage = 8.2,
                    voteCount = 250,
                    duration = 148,
                    isFavorite = false,
                    country = "US"
                )
            )
        }
    ) : MovieRepository {
        override suspend fun getNowPlayingMovies(page: Int): ResultData<List<Movie>, String> =
            ResultData.Success(emptyList())

        override suspend fun getPopularMovies(page: Int): ResultData<List<Movie>, String> =
            ResultData.Success(emptyList())

        override suspend fun getTopRatedMovies(page: Int): ResultData<List<Movie>, String> =
            ResultData.Success(emptyList())

        override suspend fun getUpcomingMovies(page: Int): ResultData<List<Movie>, String> =
            ResultData.Success(emptyList())

        override suspend fun getMoviesByGenre(genreId: Int, page: Int): ResultData<MoviePage, String> =
            ResultData.Success(MoviePage(emptyList(), page, 1))

        override suspend fun searchMovie(query: String): ResultData<List<Movie>, String> =
            ResultData.Success(emptyList())

        override suspend fun getRecommendationsForMovie(id: Int): ResultData<List<Movie>, String> =
            ResultData.Success(emptyList())

        override suspend fun getMovieDetail(id: Int): ResultData<MovieDetail, String> =
            detailResponse(id)

        override suspend fun getCastForMovie(id: Int): ResultData<List<Cast>, String> =
            ResultData.Success(emptyList())

        override suspend fun getVideoForMovie(id: Int): ResultData<List<Video>, String> =
            ResultData.Success(emptyList())

        override suspend fun getMovieGenres(): ResultData<List<Genre>, String> =
            ResultData.Success(emptyList())
    }

    private class FakeReviewRepository : ReviewRepository {
        override suspend fun getReviewSources(
            movieId: Int,
            movieTitle: String
        ): ResultData<List<ReviewSource>, String> = ResultData.Success(emptyList())
    }

    private class FakeWatchProgressRepository : WatchProgressRepository {
        override fun observeContinueWatching(limit: Int): Flow<List<WatchProgress>> =
            MutableStateFlow(emptyList())

        override fun observeProgressByMovieId(movieId: Int): Flow<WatchProgress?> =
            MutableStateFlow(null)

        override suspend fun getProgressByMovieId(movieId: Int): WatchProgress? = null
        override suspend fun saveProgress(progress: WatchProgress) = Unit
        override suspend fun deleteProgress(movieId: Int) = Unit
    }
}