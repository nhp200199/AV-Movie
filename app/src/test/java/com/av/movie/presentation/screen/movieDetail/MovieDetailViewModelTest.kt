package com.av.movie.presentation.screen.movieDetail

import com.av.movie.core.network.DataErrorType
import com.av.movie.core.network.INetworkManager
import com.av.movie.core.network.NoNetworkConnectionException
import com.av.movie.data.model.ResultData
import com.av.movie.domain.analytics.AnalyticsEvent
import com.av.movie.domain.analytics.AnalyticsTracker
import com.av.movie.domain.model.AppLanguage
import com.av.movie.domain.model.Cast
import com.av.movie.domain.model.Genre
import com.av.movie.domain.model.Movie
import com.av.movie.domain.model.MovieDetail
import com.av.movie.domain.model.MoviePage
import com.av.movie.domain.model.ReviewLanguageMode
import com.av.movie.domain.model.ReviewSource
import com.av.movie.domain.model.SavedMovie
import com.av.movie.domain.model.Video
import com.av.movie.domain.model.WatchProgress
import com.av.movie.domain.repository.LanguageRepository
import com.av.movie.domain.repository.MovieRepository
import com.av.movie.domain.repository.ReviewLanguageRepository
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
import kotlinx.coroutines.flow.StateFlow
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

    @Test
    fun initialDetailAndReviewNetworkErrors_autoRetryAndClearErrorOnReconnect() = runBlocking {
        var detailCalls = 0
        var reviewCalls = 0
        val detailRetryGate = CompletableDeferred<ResultData<MovieDetail, String>>()
        val reviewRetryGate = CompletableDeferred<ResultData<List<ReviewSource>, String>>()
        val movieRepo = FakeMovieRepository(
            detailResponse = { id ->
                detailCalls++
                if (detailCalls == 1) {
                    ResultData.OperationError(NoNetworkConnectionException())
                } else {
                    detailRetryGate.await()
                }
            }
        )
        val reviewRepo = FakeReviewRepository(
            responseHandler = {
                reviewCalls++
                if (reviewCalls == 1) {
                    ResultData.OperationError(NoNetworkConnectionException())
                } else {
                    reviewRetryGate.await()
                }
            }
        )
        val networkManager = FakeNetworkManager(initialConnected = false)
        val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

        try {
            val viewModel = createViewModel(
                movieRepo = movieRepo,
                reviewRepo = reviewRepo,
                networkManager = networkManager,
                testScope = testScope
            )

            viewModel.loadMovieDetail(sampleMovie(id = 558449))
            val errorState = viewModel.detailMovieState.first {
                it is MovieDetailUiState.Error
            } as MovieDetailUiState.Error
            assertEquals(DataErrorType.NETWORK, errorState.errorType)
            assertEquals(DataErrorType.NETWORK, viewModel.reviewSourcesState.value.errorType)
            assertEquals(1, detailCalls)
            assertEquals(1, reviewCalls)

            // Network reconnects -> error states cleared immediately to Loading & auto-retried
            networkManager.setConnected(true)
            assertTrue(viewModel.detailMovieState.value is MovieDetailUiState.Loading)
            assertTrue(viewModel.reviewSourcesState.value.isLoading)
            assertEquals(null, viewModel.reviewSourcesState.value.errorMessage)
            assertEquals(null, viewModel.reviewSourcesState.value.errorType)
            assertEquals(2, detailCalls)
            assertEquals(2, reviewCalls)

            detailRetryGate.complete(ResultData.Success(sampleMovieDetail(558449)))
            reviewRetryGate.complete(
                ResultData.Success(
                    listOf(
                        ReviewSource(
                            id = "rev_1",
                            title = "Review",
                            channelName = "Channel",
                            youtubeUrl = "https://youtube.com/watch?v=abc",
                            videoId = "abc"
                        )
                    )
                )
            )
            assertTrue(viewModel.detailMovieState.first { it is MovieDetailUiState.Success } is MovieDetailUiState.Success)
            assertEquals(1, viewModel.reviewSourcesState.value.sources.size)

            // Subsequent disconnect + reconnect after success does NOT trigger redundant calls
            networkManager.setConnected(false)
            networkManager.setConnected(true)
            assertEquals(2, detailCalls)
            assertEquals(2, reviewCalls)
        } finally {
            testScope.cancel()
        }
    }

    @Test
    fun initialApiError_doesNotAutoRetryOnReconnect() = runBlocking {
        var detailCalls = 0
        val movieRepo = FakeMovieRepository(
            detailResponse = {
                detailCalls++
                ResultData.ApiError("404 not found")
            }
        )
        val networkManager = FakeNetworkManager(initialConnected = false)
        val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

        try {
            val viewModel = createViewModel(
                movieRepo = movieRepo,
                networkManager = networkManager,
                testScope = testScope
            )

            viewModel.loadMovieDetail(sampleMovie(id = 404))
            val errorState = viewModel.detailMovieState.first {
                it is MovieDetailUiState.Error
            } as MovieDetailUiState.Error
            assertEquals(DataErrorType.API, errorState.errorType)
            assertEquals(1, detailCalls)

            networkManager.setConnected(true)
            assertEquals(1, detailCalls)
            assertTrue(viewModel.detailMovieState.value is MovieDetailUiState.Error)
        } finally {
            testScope.cancel()
        }
    }

    @Test
    fun analytics_tracksSaveToggleReviewSourceSwitchAndEmptySources() = runBlocking {
        val tracker = FakeAnalyticsTracker()
        val reviewRepo = FakeReviewRepository {
            ResultData.Success(
                listOf(
                    ReviewSource(
                        id = "r1",
                        title = "Review 1",
                        channelName = "Channel A",
                        youtubeUrl = "https://youtu.be/aaa111",
                        videoId = "aaa111",
                        isEmbeddable = true
                    ),
                    ReviewSource(
                        id = "r2",
                        title = "Review 2",
                        channelName = "Channel B",
                        youtubeUrl = "https://youtu.be/bbb222",
                        videoId = "bbb222",
                        isEmbeddable = false
                    )
                )
            )
        }
        val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val viewModel = createViewModel(
                reviewRepo = reviewRepo,
                analyticsTracker = tracker,
                testScope = testScope
            )
            val collector = testScope.launch { viewModel.isSaved.collect {} }

            viewModel.loadMovieDetail(sampleMovie(id = 558449))
            viewModel.detailMovieState.first { it is MovieDetailUiState.Success }

            assertEquals("r1", viewModel.reviewSourcesState.value.selectedSourceId)

            viewModel.selectReviewSource("r2")
            viewModel.toggleSave()

            assertTrue(
                tracker.events.contains(
                    AnalyticsEvent.ReviewSourceSwitched(
                        movieId = 558449,
                        channelName = "Channel B",
                        isEmbeddable = false,
                        position = 1
                    )
                )
            )
            assertTrue(
                tracker.events.contains(
                    AnalyticsEvent.MovieSaveToggled(
                        movieId = 558449,
                        isSaved = true,
                        source = "movie_detail"
                    )
                )
            )

            // Empty review sources
            val emptyTracker = FakeAnalyticsTracker()
            val emptyVm = createViewModel(
                reviewRepo = FakeReviewRepository { ResultData.Success(emptyList()) },
                analyticsTracker = emptyTracker,
                testScope = testScope
            )
            emptyVm.loadMovieDetail(sampleMovie(id = 999, title = "No Reviews"))
            assertTrue(
                emptyTracker.events.contains(
                    AnalyticsEvent.ReviewSourcesEmpty(
                        movieId = 999,
                        movieTitle = "No Reviews"
                    )
                )
            )

            collector.cancel()
        } finally {
            testScope.cancel()
        }
    }

    @Test
    fun selectReviewSourceByVideoId_switchesSelectedReviewToWorkingLinkWhenReturningFromPlayer() = runBlocking {
        val reviewRepo = FakeReviewRepository {
            ResultData.Success(
                listOf(
                    ReviewSource(
                        id = "r1",
                        title = "Broken Review",
                        channelName = "Channel A",
                        youtubeUrl = "https://youtu.be/aaa111",
                        videoId = "aaa111",
                        isEmbeddable = true
                    ),
                    ReviewSource(
                        id = "r2",
                        title = "Working Review",
                        channelName = "Channel B",
                        youtubeUrl = "https://youtu.be/bbb222",
                        videoId = "bbb222",
                        isEmbeddable = true
                    )
                )
            )
        }
        val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val viewModel = createViewModel(
                reviewRepo = reviewRepo,
                testScope = testScope
            )
            viewModel.loadMovieDetail(sampleMovie(id = 558449))
            viewModel.detailMovieState.first { it is MovieDetailUiState.Success }

            assertEquals("r1", viewModel.reviewSourcesState.value.selectedSourceId)

            // User switched from broken aaa111 to working bbb222 in VideoPlayer
            viewModel.selectReviewSourceByVideoId("bbb222")

            assertEquals("r2", viewModel.reviewSourcesState.value.selectedSourceId)
            assertEquals("Working Review", viewModel.reviewSourcesState.value.selectedSource?.title)

            // Preserved across language change / reload
            viewModel.loadMovieDetail(sampleMovie(id = 558449), forceRefresh = true)
            assertEquals("r2", viewModel.reviewSourcesState.value.selectedSourceId)
        } finally {
            testScope.cancel()
        }
    }

    @Test
    fun otherLanguageReviewFallback_showsOneTimePopupAndRespectsUserChoice() = runBlocking {
        val languageRepo = FakeLanguageRepository(AppLanguage.VIETNAMESE)
        val reviewLanguageRepo = FakeReviewLanguageRepository(ReviewLanguageMode.APP_LANGUAGE)
        val tracker = FakeAnalyticsTracker()
        val reviewRepo = FakeReviewRepository {
            ResultData.Success(
                listOf(
                    ReviewSource(
                        id = "en_1",
                        title = "English Review",
                        channelName = "EN Channel",
                        youtubeUrl = "https://youtu.be/en111",
                        videoId = "en111",
                        isEmbeddable = true,
                        language = "en"
                    )
                )
            )
        }
        val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val viewModel = createViewModel(
                reviewRepo = reviewRepo,
                languageRepo = languageRepo,
                reviewLanguageRepo = reviewLanguageRepo,
                analyticsTracker = tracker,
                testScope = testScope
            )

            // Movie 1: no VI review -> shows fallback prompt, no selected source yet
            viewModel.loadMovieDetail(sampleMovie(id = 101))
            assertTrue(viewModel.reviewSourcesState.value.sources.isEmpty())
            assertTrue(viewModel.reviewSourcesState.value.hasOtherLanguageSources)
            assertFalse(viewModel.showAllLanguagesSuggestionPopup.value)

            // First time tapping "Show other languages" -> immediately shows EN source + opens one-time popup
            viewModel.onShowOtherLanguageReviewsClick()
            assertEquals(listOf("en_1"), viewModel.reviewSourcesState.value.sources.map { it.id })
            assertFalse(viewModel.reviewSourcesState.value.hasOtherLanguageSources)
            assertTrue(viewModel.showAllLanguagesSuggestionPopup.value)
            assertTrue(reviewLanguageRepo.hasShownAllLanguagesPrompt())

            // Dismissing popup keeps APP_LANGUAGE setting while keeping EN source visible for Movie 1
            viewModel.onDismissAllLanguagesSuggestion()
            assertFalse(viewModel.showAllLanguagesSuggestionPopup.value)
            assertEquals(ReviewLanguageMode.APP_LANGUAGE, reviewLanguageRepo.reviewLanguageMode.value)
            assertEquals(listOf("en_1"), viewModel.reviewSourcesState.value.sources.map { it.id })

            // Movie 2: still APP_LANGUAGE -> shows fallback prompt again; tapping it does NOT show popup a second time
            viewModel.loadMovieDetail(sampleMovie(id = 202))
            assertTrue(viewModel.reviewSourcesState.value.hasOtherLanguageSources)
            viewModel.onShowOtherLanguageReviewsClick()
            assertEquals(listOf("en_1"), viewModel.reviewSourcesState.value.sources.map { it.id })
            assertFalse(viewModel.showAllLanguagesSuggestionPopup.value)

            // Accepting suggestion (or switching in Settings) switches mode to ALL_LANGUAGES and tracks analytics
            viewModel.onAcceptAllLanguagesSuggestion()
            assertEquals(ReviewLanguageMode.ALL_LANGUAGES, reviewLanguageRepo.reviewLanguageMode.value)
            assertTrue(
                tracker.events.contains(
                    AnalyticsEvent.SettingChanged(settingKey = "review_language", newValue = "all_languages")
                )
            )

            // Movie 3: in ALL_LANGUAGES mode -> immediately displays EN source without fallback prompt
            viewModel.loadMovieDetail(sampleMovie(id = 303))
            assertFalse(viewModel.reviewSourcesState.value.hasOtherLanguageSources)
            assertEquals(listOf("en_1"), viewModel.reviewSourcesState.value.sources.map { it.id })
        } finally {
            testScope.cancel()
        }
    }

    private fun createViewModel(
        movieRepo: MovieRepository = FakeMovieRepository(),
        reviewRepo: ReviewRepository = FakeReviewRepository(),
        savedRepo: SavedMovieRepository = FakeSavedMovieRepository(),
        networkManager: INetworkManager = FakeNetworkManager(initialConnected = true),
        languageRepo: LanguageRepository = FakeLanguageRepository(AppLanguage.VIETNAMESE),
        reviewLanguageRepo: ReviewLanguageRepository = FakeReviewLanguageRepository(ReviewLanguageMode.APP_LANGUAGE),
        analyticsTracker: AnalyticsTracker = FakeAnalyticsTracker(),
        clock: () -> Long = { 1_000L },
        testScope: CoroutineScope
    ): MovieDetailViewModel = MovieDetailViewModel(
        getFullDetailMovieUseCase = GetFullDetailMovieUseCase(movieRepo),
        reviewRepository = reviewRepo,
        watchProgressRepository = FakeWatchProgressRepository(),
        savedMovieRepository = savedRepo,
        networkManager = networkManager,
        languageRepository = languageRepo,
        reviewLanguageRepository = reviewLanguageRepo,
        analyticsTracker = analyticsTracker,
        clock = clock,
        coroutineScopeOverride = testScope
    )

    private class FakeLanguageRepository(initial: AppLanguage) : LanguageRepository {
        private val _currentLanguage = MutableStateFlow(initial)
        override val currentLanguage: StateFlow<AppLanguage> = _currentLanguage
        override fun setLanguage(language: AppLanguage) {
            _currentLanguage.value = language
        }
    }

    private class FakeReviewLanguageRepository(initial: ReviewLanguageMode) : ReviewLanguageRepository {
        private val _mode = MutableStateFlow(initial)
        override val reviewLanguageMode: StateFlow<ReviewLanguageMode> = _mode
        private var shown = false
        override fun setReviewLanguageMode(mode: ReviewLanguageMode) {
            _mode.value = mode
        }
        override fun hasShownAllLanguagesPrompt(): Boolean = shown
        override fun markAllLanguagesPromptShown() {
            shown = true
        }
    }

    private class FakeAnalyticsTracker : AnalyticsTracker {
        val events = mutableListOf<AnalyticsEvent>()
        override fun track(event: AnalyticsEvent) {
            events += event
        }
        override fun setUserProperty(name: String, value: String) = Unit
    }

    private fun sampleMovieDetail(id: Int) = MovieDetail(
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

    private class FakeNetworkManager(initialConnected: Boolean) : INetworkManager {
        private val connected = MutableStateFlow(initialConnected)
        override fun isNetworkConnected(): Boolean = connected.value
        override fun observeIsNetworkConnected(): Flow<Boolean> = connected
        fun setConnected(isConnected: Boolean) {
            connected.value = isConnected
        }
    }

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

    private class FakeReviewRepository(
        private val responseHandler: suspend () -> ResultData<List<ReviewSource>, String> = {
            ResultData.Success(emptyList())
        }
    ) : ReviewRepository {
        override suspend fun getReviewSources(
            movieId: Int,
            movieTitle: String
        ): ResultData<List<ReviewSource>, String> = responseHandler()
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