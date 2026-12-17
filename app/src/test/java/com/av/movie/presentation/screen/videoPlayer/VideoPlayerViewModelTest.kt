package com.av.movie.presentation.screen.videoPlayer

import com.av.movie.data.model.ResultData
import com.av.movie.domain.analytics.AnalyticsEvent
import com.av.movie.domain.analytics.AnalyticsTracker
import com.av.movie.domain.model.AppLanguage
import com.av.movie.domain.model.Cast
import com.av.movie.domain.model.Genre
import com.av.movie.domain.model.Movie
import com.av.movie.domain.model.MovieDetail
import com.av.movie.domain.model.MoviePage
import com.av.movie.domain.model.Video
import com.av.movie.domain.model.WatchProgress
import com.av.movie.domain.repository.LanguageRepository
import com.av.movie.domain.repository.MovieRepository
import com.av.movie.domain.repository.WatchProgressRepository
import com.av.movie.domain.usecase.PlaybackState
import com.av.movie.presentation.navigation.VideoFallbackSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoPlayerViewModelTest {

    @Test
    fun initSession_whenTrackProgressEnabledAndMatchingVideoSaved_resumesWithTenSecondOffset() = runBlocking {
        val repository = FakeWatchProgressRepository(
            initial = WatchProgress(
                movieId = 550,
                videoId = "review_vid_1",
                movieTitle = "Fight Club",
                movieTitleEn = "Fight Club",
                backdropPath = "/backdrop.jpg",
                positionSeconds = 135.5f,
                durationSeconds = 600f,
                lastWatchedAtMillis = 1_000L
            )
        )
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val viewModel = createViewModel(repository = repository, scope = scope)

            viewModel.initSession(
                movieId = 550,
                videoId = "review_vid_1",
                movieTitle = "Fight Club",
                movieTitleEn = "Fight Club",
                backdropPath = "/backdrop.jpg",
                routeStartSeconds = 0f,
                trackProgress = true
            )

            assertTrue(viewModel.uiState.value.isInitialPositionReady)
            assertEquals(125.5f, viewModel.uiState.value.initialStartSeconds, 0.001f)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun initSession_whenSavedPositionUnderTenSeconds_clampsResumePositionToZero() = runBlocking {
        val repository = FakeWatchProgressRepository(
            initial = WatchProgress(
                movieId = 550,
                videoId = "review_vid_1",
                movieTitle = "Fight Club",
                movieTitleEn = "Fight Club",
                backdropPath = "/backdrop.jpg",
                positionSeconds = 6.5f,
                durationSeconds = 600f,
                lastWatchedAtMillis = 1_000L
            )
        )
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val viewModel = createViewModel(repository = repository, scope = scope)

            viewModel.initSession(
                movieId = 550,
                videoId = "review_vid_1",
                movieTitle = "Fight Club",
                movieTitleEn = "Fight Club",
                backdropPath = "/backdrop.jpg",
                routeStartSeconds = 0f,
                trackProgress = true
            )

            assertTrue(viewModel.uiState.value.isInitialPositionReady)
            assertEquals(0f, viewModel.uiState.value.initialStartSeconds, 0.001f)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun initSession_whenDifferentVideoIdSavedForSameMovie_startsAtZero() = runBlocking {
        val repository = FakeWatchProgressRepository(
            initial = WatchProgress(
                movieId = 550,
                videoId = "old_review_vid",
                movieTitle = "Fight Club",
                movieTitleEn = "Fight Club",
                backdropPath = "/backdrop.jpg",
                positionSeconds = 135.5f,
                durationSeconds = 600f,
                lastWatchedAtMillis = 1_000L
            )
        )
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val viewModel = createViewModel(repository = repository, scope = scope)

            viewModel.initSession(
                movieId = 550,
                videoId = "new_review_vid",
                movieTitle = "Fight Club",
                movieTitleEn = "Fight Club",
                backdropPath = "/backdrop.jpg",
                routeStartSeconds = 0f,
                trackProgress = true
            )

            assertTrue(viewModel.uiState.value.isInitialPositionReady)
            assertEquals(0f, viewModel.uiState.value.initialStartSeconds, 0.001f)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun initSession_whenTrackProgressFalse_ignoresSavedProgressAndDoesNotPersist() = runBlocking {
        val existing = WatchProgress(
            movieId = 550,
            videoId = "review_vid_1",
            movieTitle = "Fight Club",
            movieTitleEn = "Fight Club",
            backdropPath = "/backdrop.jpg",
            positionSeconds = 120f,
            durationSeconds = 600f,
            lastWatchedAtMillis = 1_000L
        )
        val repository = FakeWatchProgressRepository(initial = existing)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val viewModel = createViewModel(repository = repository, scope = scope)

            viewModel.initSession(
                movieId = 550,
                videoId = "trailer_vid",
                movieTitle = "Fight Club",
                movieTitleEn = "Fight Club",
                backdropPath = "/backdrop.jpg",
                routeStartSeconds = 0f,
                trackProgress = false
            )

            assertTrue(viewModel.uiState.value.isInitialPositionReady)
            assertEquals(0f, viewModel.uiState.value.initialStartSeconds, 0.001f)

            viewModel.onVideoDuration(150f)
            viewModel.onPlaybackStateChanged(PlaybackState.PLAYING)
            viewModel.onCurrentSecond(75f)
            viewModel.persistProgress()

            viewModel.onPlaybackStateChanged(PlaybackState.ENDED)
            viewModel.persistProgress()

            assertEquals(0, repository.saveCalls)
            assertEquals(0, repository.deleteCalls)
            assertEquals(existing, repository.getProgressByMovieId(550))
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun persistProgress_savesOnPauseOrExitAndDeletesOnEndedWithoutSavingReplay() = runBlocking {
        val repository = FakeWatchProgressRepository()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        var currentTime = 5_000L
        try {
            val viewModel = createViewModel(
                repository = repository,
                scope = scope,
                clockMillis = { currentTime }
            )

            viewModel.initSession(
                movieId = 550,
                videoId = "review_vid_1",
                movieTitle = "Sàn Đấu Sinh Tử",
                movieTitleEn = "Fight Club",
                backdropPath = "/backdrop.jpg",
                routeStartSeconds = 0f,
                trackProgress = true
            )

            viewModel.onVideoDuration(300f)
            viewModel.onPlaybackStateChanged(PlaybackState.PLAYING)
            viewModel.onCurrentSecond(85f)
            viewModel.persistProgress()

            assertEquals(1, repository.saveCalls)
            val saved = repository.getProgressByMovieId(550)
            assertEquals(85f, saved?.positionSeconds ?: 0f, 0.001f)
            assertEquals("Sàn Đấu Sinh Tử", saved?.movieTitle)
            assertEquals("Fight Club", saved?.movieTitleEn)

            // Video finishes -> deletes progress immediately
            currentTime = 6_000L
            viewModel.onCurrentSecond(300f)
            viewModel.onPlaybackStateChanged(PlaybackState.ENDED)

            assertEquals(1, repository.deleteCalls)
            assertNull(repository.getProgressByMovieId(550))

            // Replay / seek backward in the same session -> must NOT re-save
            viewModel.onPlaybackStateChanged(PlaybackState.PLAYING)
            viewModel.onCurrentSecond(25f)
            viewModel.persistProgress()

            assertEquals(1, repository.saveCalls)
            assertNull(repository.getProgressByMovieId(550))
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun persistProgress_whenWatchingInVietnameseWithoutEnglishTitle_fetchesAndSavesEnglishTitle() = runBlocking {
        val repository = FakeWatchProgressRepository()
        val movieRepository = FakeMovieRepository(
            titlesByLanguage = mapOf(
                "vi" to "Võ Sĩ Giác Đấu II",
                "en" to "Gladiator II"
            )
        )
        val languageRepository = FakeLanguageRepository(AppLanguage.VIETNAMESE)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val viewModel = createViewModel(
                repository = repository,
                movieRepository = movieRepository,
                languageRepository = languageRepository,
                scope = scope
            )

            viewModel.initSession(
                movieId = 558449,
                videoId = "vid_gladiator",
                movieTitle = "Võ Sĩ Giác Đấu II",
                movieTitleEn = "",
                backdropPath = "/backdrop.jpg",
                routeStartSeconds = 0f,
                trackProgress = true
            )

            viewModel.onVideoDuration(300f)
            viewModel.onPlaybackStateChanged(PlaybackState.PLAYING)
            viewModel.onCurrentSecond(45f)
            viewModel.persistProgress()

            val saved = repository.getProgressByMovieId(558449)
            assertEquals("Võ Sĩ Giác Đấu II", saved?.movieTitle)
            assertEquals("Gladiator II", saved?.movieTitleEn)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun persistProgress_whenWatchingInEnglish_savesEnglishTitleAndFetchesVietnameseTitle() = runBlocking {
        val repository = FakeWatchProgressRepository()
        val movieRepository = FakeMovieRepository(
            titlesByLanguage = mapOf(
                "vi" to "Võ Sĩ Giác Đấu II",
                "en" to "Gladiator II"
            )
        )
        val languageRepository = FakeLanguageRepository(AppLanguage.ENGLISH)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val viewModel = createViewModel(
                repository = repository,
                movieRepository = movieRepository,
                languageRepository = languageRepository,
                scope = scope
            )

            viewModel.initSession(
                movieId = 558449,
                videoId = "vid_gladiator",
                movieTitle = "Gladiator II",
                movieTitleEn = "Gladiator II",
                backdropPath = "/backdrop.jpg",
                routeStartSeconds = 0f,
                trackProgress = true
            )

            viewModel.onVideoDuration(300f)
            viewModel.onPlaybackStateChanged(PlaybackState.PLAYING)
            viewModel.onCurrentSecond(60f)
            viewModel.persistProgress()

            val saved = repository.getProgressByMovieId(558449)
            assertEquals("Võ Sĩ Giác Đấu II", saved?.movieTitle)
            assertEquals("Gladiator II", saved?.movieTitleEn)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun analytics_tracksPlayStartedWatchSessionAndPlayerErrorForReviewAndTrailer() = runBlocking {
        val tracker = FakeAnalyticsTracker()
        val repository = FakeWatchProgressRepository(
            initial = WatchProgress(
                movieId = 550,
                videoId = "review_vid_1",
                movieTitle = "Fight Club",
                movieTitleEn = "Fight Club",
                backdropPath = "/backdrop.jpg",
                positionSeconds = 120f,
                durationSeconds = 300f,
                lastWatchedAtMillis = 1_000L
            )
        )
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        var monoClockMs = 10_000L
        try {
            val viewModel = createViewModel(
                repository = repository,
                analyticsTracker = tracker,
                monotonicClockMillis = { monoClockMs },
                scope = scope
            )

            // Resumed review video from continue_watching
            viewModel.initSession(
                movieId = 550,
                videoId = "review_vid_1",
                movieTitle = "Fight Club",
                movieTitleEn = "Fight Club",
                backdropPath = "/backdrop.jpg",
                routeStartSeconds = 0f,
                trackProgress = true,
                entrySource = "continue_watching"
            )

            assertEquals(
                AnalyticsEvent.VideoPlayStarted(
                    movieId = 550,
                    videoId = "review_vid_1",
                    contentType = "review",
                    entrySource = "continue_watching",
                    isResume = true
                ),
                tracker.events.first()
            )

            viewModel.onVideoDuration(300f)
            viewModel.onPlaybackStateChanged(PlaybackState.PLAYING)
            monoClockMs += 6_000L
            viewModel.onPlaybackStateChanged(PlaybackState.ENDED)

            val sessionEvent = tracker.events.filterIsInstance<AnalyticsEvent.VideoWatchSession>().single()
            assertEquals(6L, sessionEvent.watchedSeconds)
            assertEquals(300L, sessionEvent.durationSeconds)
            assertTrue(sessionEvent.isCompleted)
            assertEquals("review", sessionEvent.contentType)

            // Trailer error tracking
            viewModel.onPlayerError("VIDEO_NOT_FOUND")
            assertEquals(
                AnalyticsEvent.VideoPlayError(
                    movieId = 550,
                    videoId = "review_vid_1",
                    errorCode = "VIDEO_NOT_FOUND"
                ),
                tracker.events.last()
            )
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun analytics_tracksTrailerPlayStartedAndWatchSessionEvenWhenTrackProgressFalse() = runBlocking {
        val tracker = FakeAnalyticsTracker()
        val repository = FakeWatchProgressRepository()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        var monoClockMs = 0L
        try {
            val viewModel = createViewModel(
                repository = repository,
                analyticsTracker = tracker,
                monotonicClockMillis = { monoClockMs },
                scope = scope
            )

            viewModel.initSession(
                movieId = 777,
                videoId = "trailer_vid",
                movieTitle = "Dune",
                movieTitleEn = "Dune",
                backdropPath = "/b.jpg",
                routeStartSeconds = 0f,
                trackProgress = false,
                entrySource = "trailer"
            )

            assertEquals(
                AnalyticsEvent.VideoPlayStarted(
                    movieId = 777,
                    videoId = "trailer_vid",
                    contentType = "trailer",
                    entrySource = "trailer",
                    isResume = false
                ),
                tracker.events.first()
            )

            viewModel.onVideoDuration(90f)
            viewModel.onPlaybackStateChanged(PlaybackState.PLAYING)
            monoClockMs += 4_000L
            viewModel.persistProgress()

            val sessionEvent = tracker.events.filterIsInstance<AnalyticsEvent.VideoWatchSession>().single()
            assertEquals("trailer", sessionEvent.contentType)
            assertEquals(4L, sessionEvent.watchedSeconds)
            assertEquals(90L, sessionEvent.durationSeconds)
            assertEquals(false, sessionEvent.isCompleted)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun onTryAnotherLink_cyclesThroughFallbacksAndHidesButtonWhenExhausted() = runBlocking {
        val tracker = FakeAnalyticsTracker()
        val repository = FakeWatchProgressRepository()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val viewModel = createViewModel(
                repository = repository,
                analyticsTracker = tracker,
                scope = scope
            )

            viewModel.initSession(
                movieId = 550,
                videoId = "link_1",
                title = "Review 1",
                subtitle = "Channel 1",
                movieTitle = "Fight Club",
                movieTitleEn = "Fight Club",
                backdropPath = "/b.jpg",
                routeStartSeconds = 0f,
                trackProgress = true,
                fallbackSources = listOf(
                    VideoFallbackSource("link_2", "Review 2", "Channel 2"),
                    VideoFallbackSource("link_3", "Review 3", "Channel 3")
                )
            )

            assertEquals("link_1", viewModel.uiState.value.activeVideoId)
            assertTrue(viewModel.uiState.value.hasNextLink)

            viewModel.onTryAnotherLink()
            assertEquals("link_2", viewModel.uiState.value.activeVideoId)
            assertEquals("Review 2", viewModel.uiState.value.activeTitle)
            assertEquals("Channel 2", viewModel.uiState.value.activeSubtitle)
            assertTrue(viewModel.uiState.value.hasNextLink)

            viewModel.onTryAnotherLink()
            assertEquals("link_3", viewModel.uiState.value.activeVideoId)
            assertFalse(viewModel.uiState.value.hasNextLink)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun persistProgress_whenPlayerErrorsBeforePlaying_doesNotSaveContinueWatching() = runBlocking {
        val repository = FakeWatchProgressRepository()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val viewModel = createViewModel(
                repository = repository,
                scope = scope
            )

            viewModel.initSession(
                movieId = 550,
                videoId = "broken_review",
                title = "Broken Review",
                subtitle = "Ch 1",
                movieTitle = "Fight Club",
                movieTitleEn = "Fight Club",
                backdropPath = "/b.jpg",
                routeStartSeconds = 0f,
                trackProgress = true,
                fallbackSources = listOf(
                    VideoFallbackSource("working_review", "Working Review", "Ch 2")
                )
            )

            viewModel.onVideoDuration(240f)
            viewModel.onCurrentSecond(10f)
            viewModel.onPlayerError("VIDEO_NOT_PLAYABLE_IN_EMBEDDED_PLAYER")
            viewModel.persistProgress()

            assertEquals(0, repository.saveCalls)
            assertNull(repository.getProgressByMovieId(550))

            // Switching to fallback and actually playing saves only the working link
            viewModel.onTryAnotherLink()
            viewModel.onVideoDuration(180f)
            viewModel.onPlaybackStateChanged(PlaybackState.PLAYING)
            viewModel.onCurrentSecond(25f)
            viewModel.persistProgress()

            assertEquals(1, repository.saveCalls)
            assertEquals("working_review", repository.getProgressByMovieId(550)?.videoId)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun initSession_whenNoFallbackSourcesProvided_hasNextLinkIsFalse() = runBlocking {
        val repository = FakeWatchProgressRepository()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val viewModel = createViewModel(
                repository = repository,
                scope = scope
            )

            viewModel.initSession(
                movieId = 550,
                videoId = "trailer_1",
                title = "Official Trailer",
                subtitle = "Trailer",
                movieTitle = "Fight Club",
                movieTitleEn = "Fight Club",
                backdropPath = "/b.jpg",
                routeStartSeconds = 0f,
                trackProgress = false,
                entrySource = "trailer"
            )
            assertFalse(viewModel.uiState.value.hasNextLink)

            viewModel.initSession(
                movieId = 550,
                videoId = "review_1",
                title = "Fight Club",
                subtitle = "",
                movieTitle = "Fight Club",
                movieTitleEn = "Fight Club",
                backdropPath = "/b.jpg",
                routeStartSeconds = 30f,
                trackProgress = true,
                entrySource = "continue_watching"
            )
            assertFalse(viewModel.uiState.value.hasNextLink)
        } finally {
            scope.cancel()
        }
    }

    private fun createViewModel(
        repository: WatchProgressRepository,
        movieRepository: MovieRepository = FakeMovieRepository(),
        languageRepository: LanguageRepository = FakeLanguageRepository(AppLanguage.VIETNAMESE),
        analyticsTracker: AnalyticsTracker = FakeAnalyticsTracker(),
        scope: CoroutineScope,
        clockMillis: () -> Long = { 1_000L },
        monotonicClockMillis: () -> Long = { 1_000L }
    ) = VideoPlayerViewModel(
        watchProgressRepository = repository,
        movieRepository = movieRepository,
        languageRepository = languageRepository,
        analyticsTracker = analyticsTracker,
        applicationScope = scope,
        coroutineScopeOverride = scope,
        clockMillis = clockMillis,
        monotonicClockMillis = monotonicClockMillis
    )

    private class FakeAnalyticsTracker : AnalyticsTracker {
        val events = mutableListOf<AnalyticsEvent>()
        override fun track(event: AnalyticsEvent) {
            events += event
        }
        override fun setUserProperty(name: String, value: String) = Unit
    }

    private class FakeLanguageRepository(initial: AppLanguage) : LanguageRepository {
        private val _currentLanguage = MutableStateFlow(initial)
        override val currentLanguage: StateFlow<AppLanguage> = _currentLanguage.asStateFlow()

        override fun setLanguage(language: AppLanguage) {
            _currentLanguage.value = language
        }
    }

    private class FakeMovieRepository(
        private val titlesByLanguage: Map<String, String> = emptyMap()
    ) : MovieRepository {
        override suspend fun getMovieDetail(
            id: Int,
            languageCode: String
        ): ResultData<MovieDetail, String> {
            val resolvedTitle = titlesByLanguage[languageCode]
                ?: return ResultData.ApiError("missing")
            return ResultData.Success(
                MovieDetail(
                    adult = false,
                    backdropPath = "/backdrop.jpg",
                    genres = emptyList(),
                    id = id,
                    originalLanguage = "en",
                    originalTitle = titlesByLanguage["en"] ?: resolvedTitle,
                    overview = "",
                    popularity = 100.0,
                    posterPath = "/poster.jpg",
                    releaseDate = "2024-01-01",
                    title = resolvedTitle,
                    video = false,
                    voteAverage = 8.0,
                    voteCount = 100,
                    duration = 120
                )
            )
        }

        override suspend fun getMovieDetail(id: Int): ResultData<MovieDetail, String> =
            getMovieDetail(id, "en")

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

    private class FakeWatchProgressRepository(
        initial: WatchProgress? = null
    ) : WatchProgressRepository {
        private val items = MutableStateFlow(
            if (initial != null) mapOf(initial.movieId to initial) else emptyMap()
        )
        var saveCalls: Int = 0
            private set
        var deleteCalls: Int = 0
            private set

        override fun observeContinueWatching(limit: Int): Flow<List<WatchProgress>> =
            items.map { map ->
                map.values.sortedByDescending { it.lastWatchedAtMillis }.take(limit)
            }

        override fun observeProgressByMovieId(movieId: Int): Flow<WatchProgress?> =
            items.map { it[movieId] }

        override suspend fun getProgressByMovieId(movieId: Int): WatchProgress? =
            items.value[movieId]

        override suspend fun saveProgress(progress: WatchProgress) {
            saveCalls++
            items.value = items.value + (progress.movieId to progress)
        }

        override suspend fun deleteProgress(movieId: Int) {
            deleteCalls++
            items.value = items.value - movieId
        }
    }
}