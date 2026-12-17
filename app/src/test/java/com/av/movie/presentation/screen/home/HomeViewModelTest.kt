package com.av.movie.presentation.screen.home

import com.av.movie.core.network.DataErrorType
import com.av.movie.core.network.INetworkManager
import com.av.movie.core.network.NoNetworkConnectionException
import com.av.movie.data.model.ResultData
import com.av.movie.domain.model.AppLanguage
import com.av.movie.domain.model.Cast
import com.av.movie.domain.model.Category
import com.av.movie.domain.model.Genre
import com.av.movie.domain.model.Movie
import com.av.movie.domain.model.MovieDetail
import com.av.movie.domain.model.MovieDiscoverFilter
import com.av.movie.domain.model.MoviePage
import com.av.movie.domain.model.Video
import com.av.movie.domain.repository.LanguageRepository
import com.av.movie.domain.repository.MovieRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.SocketTimeoutException

class HomeViewModelTest {

    @Test
    fun languageChange_reloadsHomeDataImmediatelyAfterInitialLoad() = runBlocking {
        val languageRepository = FakeLanguageRepository(AppLanguage.VIETNAMESE)
        val movieRepository = FakeLanguageAwareMovieRepository(languageRepository)
        val networkManager = FakeNetworkManager(initialConnected = true)
        val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

        try {
            val viewModel = HomeViewModel(
                movieRepository = movieRepository,
                languageRepository = languageRepository,
                networkManager = networkManager,
                coroutineScopeOverride = testScope
            )

            // Before getInitialData(), changing language should not trigger API calls
            languageRepository.setLanguage(AppLanguage.ENGLISH)
            assertEquals(0, movieRepository.loadCount)

            // Switch back to VI and perform initial load
            languageRepository.setLanguage(AppLanguage.VIETNAMESE)
            viewModel.getInitialData()

            val viState = viewModel.uiState.first { it is HomeUiState.Success } as HomeUiState.Success
            assertEquals("Phim VI", viState.data.popularMovies.first().title)
            assertEquals(
                Category.discoverCategories,
                viState.data.discoverSections.keys.toList()
            )
            Category.discoverCategories.forEach { category ->
                assertEquals("Phim VI", viState.data.discoverSections[category]?.first()?.title)
            }
            assertEquals("Hành động", viState.data.genres.first().name)
            assertEquals(listOf("vi"), movieRepository.requestedLanguages)

            // Setting same language is a no-op
            languageRepository.setLanguage(AppLanguage.VIETNAMESE)
            assertEquals(listOf("vi"), movieRepository.requestedLanguages)

            // Switching to EN triggers automatic reload with EN data
            languageRepository.setLanguage(AppLanguage.ENGLISH)

            val enState = viewModel.uiState.first {
                it is HomeUiState.Success && it.data.popularMovies.firstOrNull()?.title == "Movie EN"
            } as HomeUiState.Success
            assertEquals("Movie EN", enState.data.popularMovies.first().title)
            Category.discoverCategories.forEach { category ->
                assertEquals("Movie EN", enState.data.discoverSections[category]?.first()?.title)
            }
            assertEquals("Action", enState.data.genres.first().name)
            assertEquals(listOf("vi", "en"), movieRepository.requestedLanguages)
            assertTrue(enState.data.nowPlayingMovies.size <= 5)
        } finally {
            testScope.cancel()
        }
    }

    @Test
    fun initialLoadNetworkError_autoRetriesAndClearsErrorOnReconnect() = runBlocking {
        val languageRepository = FakeLanguageRepository(AppLanguage.VIETNAMESE)
        val retryGate = CompletableDeferred<ResultData<List<Movie>, String>>()
        val movieRepository = FakeLanguageAwareMovieRepository(
            languageRepository = languageRepository,
            popularOverride = { attempt ->
                if (attempt == 1) {
                    ResultData.OperationError(NoNetworkConnectionException())
                } else {
                    retryGate.await()
                }
            }
        )
        val networkManager = FakeNetworkManager(initialConnected = false)
        val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

        try {
            val viewModel = HomeViewModel(
                movieRepository = movieRepository,
                languageRepository = languageRepository,
                networkManager = networkManager,
                coroutineScopeOverride = testScope
            )

            viewModel.getInitialData()
            val errorState = viewModel.uiState.first { it is HomeUiState.Error } as HomeUiState.Error
            assertEquals(DataErrorType.NETWORK, errorState.errorType)
            assertEquals(1, movieRepository.loadCount)

            // Network reconnects -> error state is immediately cleared to Loading and auto-retry runs
            networkManager.setConnected(true)
            val loadingState = viewModel.uiState.first { it is HomeUiState.Loading }
            assertTrue(loadingState is HomeUiState.Loading)
            assertEquals(2, movieRepository.loadCount)

            retryGate.complete(ResultData.Success(listOf(movieRepository.localizedMovie(10))))
            val successState = viewModel.uiState.first { it is HomeUiState.Success } as HomeUiState.Success
            assertEquals("Phim VI", successState.data.popularMovies.first().title)

            // Subsequent disconnect + reconnect after success does NOT trigger redundant reload
            networkManager.setConnected(false)
            networkManager.setConnected(true)
            assertEquals(2, movieRepository.loadCount)
        } finally {
            testScope.cancel()
        }
    }

    @Test
    fun initialLoadApiError_doesNotAutoRetryOnReconnect() = runBlocking {
        val languageRepository = FakeLanguageRepository(AppLanguage.VIETNAMESE)
        val movieRepository = FakeLanguageAwareMovieRepository(
            languageRepository = languageRepository,
            failAllWith = { ResultData.ApiError(body = "Server error", statusCode = 503) }
        )
        val networkManager = FakeNetworkManager(initialConnected = false)
        val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

        try {
            val viewModel = HomeViewModel(
                movieRepository = movieRepository,
                languageRepository = languageRepository,
                networkManager = networkManager,
                coroutineScopeOverride = testScope
            )

            viewModel.getInitialData()
            val errorState = viewModel.uiState.first { it is HomeUiState.Error } as HomeUiState.Error
            assertEquals(DataErrorType.API, errorState.errorType)
            assertEquals("503", errorState.errorCode)
            assertEquals(1, movieRepository.loadCount)

            networkManager.setConnected(true)
            assertEquals(1, movieRepository.loadCount)
            assertEquals(
                HomeUiState.Error(DataErrorType.API, errorCode = "503"),
                viewModel.uiState.value
            )
        } finally {
            testScope.cancel()
        }
    }

    @Test
    fun allApisFinishBeforeGraceWindow_emitsSingleBatchSuccess() = runBlocking {
        val languageRepository = FakeLanguageRepository(AppLanguage.VIETNAMESE)
        val popularGate = CompletableDeferred<ResultData<List<Movie>, String>>()
        val topRatedGate = CompletableDeferred<ResultData<List<Movie>, String>>()
        val movieRepository = FakeLanguageAwareMovieRepository(
            languageRepository = languageRepository,
            popularOverride = { popularGate.await() },
            topRatedOverride = { topRatedGate.await() }
        )
        val networkManager = FakeNetworkManager(initialConnected = true)
        val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

        try {
            val viewModel = HomeViewModel(
                movieRepository = movieRepository,
                languageRepository = languageRepository,
                networkManager = networkManager,
                coroutineScopeOverride = testScope,
                progressiveRevealDelayMs = 5_000L
            )

            val observedStates = mutableListOf<HomeUiState>()
            val collector = testScope.launch {
                viewModel.uiState.collect { observedStates += it }
            }

            viewModel.getInitialData()
            assertTrue(viewModel.uiState.value is HomeUiState.Loading)

            popularGate.complete(ResultData.Success(listOf(movieRepository.localizedMovie(10))))
            assertTrue(viewModel.uiState.value is HomeUiState.Loading)

            topRatedGate.complete(ResultData.Success(listOf(movieRepository.localizedMovie(20))))
            val finalState = viewModel.uiState.first { it is HomeUiState.Success } as HomeUiState.Success
            assertEquals(1, observedStates.count { it is HomeUiState.Success })
            assertEquals(1, finalState.data.popularMovies.size)
            assertEquals(1, finalState.data.topRatedMovies.size)
            assertEquals(Category.discoverCategories, finalState.data.discoverSections.keys.toList())

            collector.cancel()
        } finally {
            testScope.cancel()
        }
    }

    @Test
    fun slowApisAfterGraceWindow_revealsPartialDataAndStreamsRemainingSections() = runBlocking {
        val languageRepository = FakeLanguageRepository(AppLanguage.VIETNAMESE)
        val topRatedGate = CompletableDeferred<ResultData<List<Movie>, String>>()
        val discoverGate = CompletableDeferred<ResultData<MoviePage, String>>()
        lateinit var movieRepository: FakeLanguageAwareMovieRepository
        movieRepository = FakeLanguageAwareMovieRepository(
            languageRepository = languageRepository,
            topRatedOverride = { topRatedGate.await() },
            discoverOverride = { filter, page ->
                if (filter == MovieDiscoverFilter.KOREAN_DRAMA) {
                    discoverGate.await()
                } else {
                    ResultData.Success(MoviePage(listOf(movieRepository.localizedMovie(30)), page, 1))
                }
            }
        )
        val networkManager = FakeNetworkManager(initialConnected = true)
        val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

        try {
            val viewModel = HomeViewModel(
                movieRepository = movieRepository,
                languageRepository = languageRepository,
                networkManager = networkManager,
                coroutineScopeOverride = testScope,
                progressiveRevealDelayMs = 60L
            )

            viewModel.getInitialData()
            assertTrue(viewModel.uiState.value is HomeUiState.Loading)

            // Wait past the 60ms grace window -> partial data should appear without topRated & KOREAN_DRAMA
            val partialState = viewModel.uiState.first { it is HomeUiState.Success } as HomeUiState.Success
            assertTrue(partialState.data.popularMovies.isNotEmpty())
            assertTrue(partialState.data.topRatedMovies.isEmpty())
            assertTrue(partialState.data.discoverSections[Category.KOREAN_DRAMA].isNullOrEmpty())

            // Remaining sections complete after grace window and update UI incrementally
            topRatedGate.complete(ResultData.Success(listOf(movieRepository.localizedMovie(20))))
            val afterTopRated = viewModel.uiState.first {
                it is HomeUiState.Success && it.data.topRatedMovies.isNotEmpty()
            } as HomeUiState.Success
            assertEquals(1, afterTopRated.data.topRatedMovies.size)
            assertTrue(afterTopRated.data.discoverSections[Category.KOREAN_DRAMA].isNullOrEmpty())

            // Even if one late section fails, already loaded sections remain visible
            discoverGate.complete(ResultData.OperationError(SocketTimeoutException("Read timed out")))
            delay(20L)
            val afterLateFailure = viewModel.uiState.value as HomeUiState.Success
            assertEquals(1, afterLateFailure.data.topRatedMovies.size)
            assertTrue(afterLateFailure.data.popularMovies.isNotEmpty())
        } finally {
            testScope.cancel()
        }
    }

    @Test
    fun graceWindowWithZeroLoadedSections_staysLoadingUntilFirstSectionArrives() = runBlocking {
        val languageRepository = FakeLanguageRepository(AppLanguage.VIETNAMESE)
        val popularGate = CompletableDeferred<ResultData<List<Movie>, String>>()
        val remainingGate = CompletableDeferred<ResultData<List<Movie>, String>>()
        val movieRepository = FakeLanguageAwareMovieRepository(
            languageRepository = languageRepository,
            failAllWith = { ResultData.OperationError(SocketTimeoutException("timeout")) },
            popularOverride = { popularGate.await() },
            topRatedOverride = { remainingGate.await() }
        )
        val networkManager = FakeNetworkManager(initialConnected = true)
        val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

        try {
            val viewModel = HomeViewModel(
                movieRepository = movieRepository,
                languageRepository = languageRepository,
                networkManager = networkManager,
                coroutineScopeOverride = testScope,
                progressiveRevealDelayMs = 40L
            )

            viewModel.getInitialData()
            delay(80L)
            assertTrue(viewModel.uiState.value is HomeUiState.Loading)

            popularGate.complete(ResultData.Success(listOf(movieRepository.localizedMovie(10))))
            val partialSuccess = viewModel.uiState.first { it is HomeUiState.Success } as HomeUiState.Success
            assertEquals(1, partialSuccess.data.popularMovies.size)

            remainingGate.complete(ResultData.OperationError(SocketTimeoutException("timeout")))
            assertTrue(viewModel.uiState.value is HomeUiState.Success)
        } finally {
            testScope.cancel()
        }
    }

    @Test
    fun allApisTimeout_emitsApiErrorWithTimeoutCodeWithoutAutoRetry() = runBlocking {
        val languageRepository = FakeLanguageRepository(AppLanguage.VIETNAMESE)
        val movieRepository = FakeLanguageAwareMovieRepository(
            languageRepository = languageRepository,
            failAllWith = { ResultData.OperationError(SocketTimeoutException("timeout")) }
        )
        val networkManager = FakeNetworkManager(initialConnected = true)
        val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

        try {
            val viewModel = HomeViewModel(
                movieRepository = movieRepository,
                languageRepository = languageRepository,
                networkManager = networkManager,
                coroutineScopeOverride = testScope,
                progressiveRevealDelayMs = 5_000L
            )

            viewModel.getInitialData()
            val errorState = viewModel.uiState.first { it is HomeUiState.Error } as HomeUiState.Error
            assertEquals(DataErrorType.API, errorState.errorType)
            assertEquals("TIMEOUT", errorState.errorCode)
        } finally {
            testScope.cancel()
        }
    }

    @Test
    fun homeData_isEmptyReflectsDiscoverSections() {
        val emptyData = HomeData()
        assertTrue(emptyData.isEmpty)

        val emptyMapListData = HomeData(
            discoverSections = mapOf(Category.ANIME_HOT to emptyList())
        )
        assertTrue(emptyMapListData.isEmpty)

        val discoverOnlyData = HomeData(
            discoverSections = mapOf(
                Category.KOREAN_DRAMA to listOf(
                    Movie(
                        adult = false,
                        backdropPath = "/backdrop.jpg",
                        genreIds = listOf(18),
                        id = 999,
                        originalLanguage = "ko",
                        originalTitle = "Parasite",
                        overview = "",
                        popularity = 120.0,
                        posterPath = "/poster.jpg",
                        releaseDate = "2019-05-30",
                        title = "Parasite",
                        video = false,
                        voteAverage = 8.5,
                        voteCount = 15000
                    )
                )
            )
        )
        assertEquals(false, discoverOnlyData.isEmpty)
    }

    private class FakeNetworkManager(initialConnected: Boolean) : INetworkManager {
        private val connected = MutableStateFlow(initialConnected)

        override fun isNetworkConnected(): Boolean = connected.value

        override fun observeIsNetworkConnected(): Flow<Boolean> = connected

        fun setConnected(isConnected: Boolean) {
            connected.value = isConnected
        }
    }

    private class FakeLanguageRepository(initial: AppLanguage) : LanguageRepository {
        private val _currentLanguage = MutableStateFlow(initial)
        override val currentLanguage: StateFlow<AppLanguage> = _currentLanguage.asStateFlow()

        override fun setLanguage(language: AppLanguage) {
            _currentLanguage.value = language
        }
    }

    private class FakeLanguageAwareMovieRepository(
        private val languageRepository: LanguageRepository,
        private val failAllWith: (suspend () -> ResultData<Nothing, String>)? = null,
        private val popularOverride: (suspend (Int) -> ResultData<List<Movie>, String>)? = null,
        private val topRatedOverride: (suspend () -> ResultData<List<Movie>, String>)? = null,
        private val discoverOverride: (suspend (MovieDiscoverFilter, Int) -> ResultData<MoviePage, String>)? = null
    ) : MovieRepository {
        val requestedLanguages = mutableListOf<String>()
        var loadCount: Int = 0
            private set

        fun localizedMovie(id: Int): Movie {
            val lang = languageRepository.currentLanguage.value
            val title = if (lang == AppLanguage.VIETNAMESE) "Phim VI" else "Movie EN"
            return Movie(
                adult = false,
                backdropPath = "/backdrop.jpg",
                genreIds = listOf(28),
                id = id,
                originalLanguage = "en",
                originalTitle = title,
                overview = "Overview",
                popularity = 100.0,
                posterPath = "/poster.jpg",
                releaseDate = "2024-01-01",
                title = title,
                video = false,
                voteAverage = 8.0,
                voteCount = 100
            )
        }

        override suspend fun getNowPlayingMovies(page: Int): ResultData<List<Movie>, String> {
            failAllWith?.let { return it() }
            return ResultData.Success((1..6).map { localizedMovie(it) })
        }

        override suspend fun getPopularMovies(page: Int): ResultData<List<Movie>, String> {
            loadCount++
            requestedLanguages += languageRepository.currentLanguage.value.code
            popularOverride?.let { return it(loadCount) }
            failAllWith?.let { return it() }
            return ResultData.Success(listOf(localizedMovie(10)))
        }

        override suspend fun getTopRatedMovies(page: Int): ResultData<List<Movie>, String> {
            topRatedOverride?.let { return it() }
            failAllWith?.let { return it() }
            return ResultData.Success(listOf(localizedMovie(20)))
        }

        override suspend fun getUpcomingMovies(page: Int): ResultData<List<Movie>, String> =
            ResultData.Success(emptyList())

        override suspend fun getMoviesByGenre(genreId: Int, page: Int): ResultData<MoviePage, String> =
            ResultData.Success(MoviePage(emptyList(), page, 1))

        override suspend fun discoverMovies(filter: MovieDiscoverFilter, page: Int): ResultData<MoviePage, String> {
            discoverOverride?.let { return it(filter, page) }
            failAllWith?.let { return it() }
            val movieId = when (filter) {
                MovieDiscoverFilter.ANIME_HOT -> 30
                MovieDiscoverFilter.VIETNAMESE_CINEMA -> 31
                MovieDiscoverFilter.CHINESE_HISTORICAL -> 32
                MovieDiscoverFilter.KOREAN_DRAMA -> 33
                else -> 39
            }
            return ResultData.Success(MoviePage(listOf(localizedMovie(movieId)), page, 1))
        }

        override suspend fun searchMovie(query: String): ResultData<List<Movie>, String> =
            ResultData.Success(emptyList())

        override suspend fun getRecommendationsForMovie(id: Int): ResultData<List<Movie>, String> =
            ResultData.Success(emptyList())

        override suspend fun getMovieDetail(id: Int): ResultData<MovieDetail, String> =
            ResultData.ApiError("unused")

        override suspend fun getCastForMovie(id: Int): ResultData<List<Cast>, String> =
            ResultData.Success(emptyList())

        override suspend fun getVideoForMovie(id: Int): ResultData<List<Video>, String> =
            ResultData.Success(emptyList())

        override suspend fun getMovieGenres(): ResultData<List<Genre>, String> {
            failAllWith?.let { return it() }
            val name = if (languageRepository.currentLanguage.value == AppLanguage.VIETNAMESE) {
                "Hành động"
            } else {
                "Action"
            }
            return ResultData.Success(listOf(Genre(28, name)))
        }
    }
}