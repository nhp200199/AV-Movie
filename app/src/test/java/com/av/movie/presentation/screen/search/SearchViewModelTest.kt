package com.av.movie.presentation.screen.search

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
import com.av.movie.domain.model.SearchMovieFilter
import com.av.movie.domain.model.SearchSortOption
import com.av.movie.domain.model.SearchedMovie
import com.av.movie.domain.model.Video
import com.av.movie.domain.repository.LanguageRepository
import com.av.movie.domain.repository.MovieRepository
import com.av.movie.domain.repository.SearchHistoryRepository
import com.av.movie.domain.usecase.FilterAndSortSearchMoviesUseCase
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchViewModelTest {

    @Test
    fun initialSearchNetworkError_autoRetriesAndClearsErrorOnReconnect() = runBlocking {
        val retryGate = CompletableDeferred<ResultData<List<Movie>, String>>()
        val movieRepository = FakeSearchMovieRepository(
            searchHandler = { _, attempt ->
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
            val viewModel = createViewModel(
                movieRepository = movieRepository,
                networkManager = networkManager,
                testScope = testScope
            )

            viewModel.onQueryChange("Avatar")
            viewModel.onSearchSubmit()

            val errorState = viewModel.uiState.first {
                it.resultState is SearchResultState.Error
            }.resultState as SearchResultState.Error
            assertEquals(DataErrorType.NETWORK, errorState.errorType)
            assertEquals(1, movieRepository.searchCallCount)

            // Reconnect clears Error -> Loading and auto-retries search
            networkManager.setConnected(true)
            assertTrue(viewModel.uiState.value.resultState is SearchResultState.Loading)
            assertEquals(2, movieRepository.searchCallCount)

            retryGate.complete(ResultData.Success(listOf(sampleMovie(1, "Avatar"))))
            val successState = viewModel.uiState.first {
                it.resultState is SearchResultState.Success
            }.resultState as SearchResultState.Success
            assertEquals(listOf("Avatar"), successState.movies.map { it.title })

            // Later disconnect + reconnect does NOT re-search already loaded results
            networkManager.setConnected(false)
            networkManager.setConnected(true)
            assertEquals(2, movieRepository.searchCallCount)
        } finally {
            testScope.cancel()
        }
    }

    @Test
    fun searchApiError_doesNotAutoRetryOnReconnect() = runBlocking {
        val movieRepository = FakeSearchMovieRepository(
            searchHandler = { _, _ -> ResultData.ApiError("500") }
        )
        val networkManager = FakeNetworkManager(initialConnected = false)
        val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

        try {
            val viewModel = createViewModel(
                movieRepository = movieRepository,
                networkManager = networkManager,
                testScope = testScope
            )

            viewModel.onQueryChange("Dune")
            viewModel.onSearchSubmit()

            val errorState = viewModel.uiState.first {
                it.resultState is SearchResultState.Error
            }.resultState as SearchResultState.Error
            assertEquals(DataErrorType.API, errorState.errorType)
            assertEquals("500", errorState.errorCode)
            assertEquals(1, movieRepository.searchCallCount)

            networkManager.setConnected(true)
            assertEquals(1, movieRepository.searchCallCount)
            assertEquals(
                SearchResultState.Error(DataErrorType.API, errorCode = "500"),
                viewModel.uiState.value.resultState
            )
        } finally {
            testScope.cancel()
        }
    }

    @Test
    fun clearedQuery_doesNotAutoRetryOnReconnect() = runBlocking {
        val movieRepository = FakeSearchMovieRepository(
            searchHandler = { _, _ -> ResultData.OperationError(NoNetworkConnectionException()) }
        )
        val networkManager = FakeNetworkManager(initialConnected = false)
        val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

        try {
            val viewModel = createViewModel(
                movieRepository = movieRepository,
                networkManager = networkManager,
                testScope = testScope
            )

            viewModel.onQueryChange("Dune")
            viewModel.onSearchSubmit()
            assertEquals(1, movieRepository.searchCallCount)

            viewModel.onClearQuery()
            assertEquals(SearchResultState.Idle, viewModel.uiState.value.resultState)

            networkManager.setConnected(true)
            assertEquals(1, movieRepository.searchCallCount)
        } finally {
            testScope.cancel()
        }
    }

    @Test
    fun analytics_tracksSearchSubmittedFilterAppliedAndMovieCardClick() = runBlocking {
        val tracker = FakeAnalyticsTracker()
        val movieRepository = FakeSearchMovieRepository(
            searchHandler = { _, _ ->
                ResultData.Success(listOf(sampleMovie(10, "Avatar"), sampleMovie(20, "Avatar 2")))
            }
        )
        val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val viewModel = createViewModel(
                movieRepository = movieRepository,
                networkManager = FakeNetworkManager(initialConnected = true),
                analyticsTracker = tracker,
                testScope = testScope
            )

            viewModel.onRecentSearchClick("Avatar")
            assertTrue(
                tracker.events.contains(
                    AnalyticsEvent.SearchSubmitted(
                        query = "Avatar",
                        resultCount = 2,
                        fromRecent = true
                    )
                )
            )

            viewModel.onApplyFilter(
                SearchMovieFilter(
                    genreIds = setOf(28),
                    releaseYear = 2022,
                    sortBy = SearchSortOption.POPULARITY
                )
            )
            assertTrue(
                tracker.events.contains(
                    AnalyticsEvent.SearchFilterApplied(
                        hasGenre = true,
                        hasYear = true,
                        hasLanguage = false,
                        hasMinRating = false,
                        sortBy = "popularity"
                    )
                )
            )

            viewModel.onMovieClick(sampleMovie(10, "Avatar"))
            assertTrue(
                tracker.events.contains(
                    AnalyticsEvent.MovieCardClick(
                        movieId = 10,
                        source = "search_result"
                    )
                )
            )
        } finally {
            testScope.cancel()
        }
    }

    private fun createViewModel(
        movieRepository: MovieRepository,
        networkManager: INetworkManager,
        analyticsTracker: AnalyticsTracker = FakeAnalyticsTracker(),
        testScope: CoroutineScope
    ): SearchViewModel = SearchViewModel(
        movieRepository = movieRepository,
        searchHistoryRepository = FakeSearchHistoryRepository(),
        filterAndSortSearchMoviesUseCase = FilterAndSortSearchMoviesUseCase(),
        languageRepository = FakeLanguageRepository(),
        networkManager = networkManager,
        analyticsTracker = analyticsTracker,
        coroutineScopeOverride = testScope
    )

    private class FakeAnalyticsTracker : AnalyticsTracker {
        val events = mutableListOf<AnalyticsEvent>()
        override fun track(event: AnalyticsEvent) {
            events += event
        }
        override fun setUserProperty(name: String, value: String) = Unit
    }

    private fun sampleMovie(id: Int, title: String) = Movie(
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

    private class FakeNetworkManager(initialConnected: Boolean) : INetworkManager {
        private val connected = MutableStateFlow(initialConnected)
        override fun isNetworkConnected(): Boolean = connected.value
        override fun observeIsNetworkConnected(): Flow<Boolean> = connected
        fun setConnected(isConnected: Boolean) {
            connected.value = isConnected
        }
    }

    private class FakeLanguageRepository : LanguageRepository {
        private val state = MutableStateFlow(AppLanguage.ENGLISH)
        override val currentLanguage: StateFlow<AppLanguage> = state.asStateFlow()
        override fun setLanguage(language: AppLanguage) {
            state.value = language
        }
    }

    private class FakeSearchHistoryRepository : SearchHistoryRepository {
        private val recent = MutableStateFlow<List<String>>(emptyList())
        private val searched = MutableStateFlow<List<SearchedMovie>>(emptyList())
        override fun observeRecentSearches(): Flow<List<String>> = recent
        override suspend fun saveQuery(query: String) = Unit
        override suspend fun removeQuery(query: String) = Unit
        override fun observeSearchedMovies(): Flow<List<SearchedMovie>> = searched
        override suspend fun saveSearchedMovie(movie: SearchedMovie) = Unit
    }

    private class FakeSearchMovieRepository(
        private val searchHandler: suspend (String, Int) -> ResultData<List<Movie>, String>
    ) : MovieRepository {
        var searchCallCount: Int = 0
            private set

        override suspend fun getNowPlayingMovies(page: Int) = ResultData.Success(emptyList<Movie>())
        override suspend fun getPopularMovies(page: Int) = ResultData.Success(emptyList<Movie>())
        override suspend fun getTopRatedMovies(page: Int) = ResultData.Success(emptyList<Movie>())
        override suspend fun getUpcomingMovies(page: Int) = ResultData.Success(emptyList<Movie>())
        override suspend fun getMoviesByGenre(genreId: Int, page: Int) =
            ResultData.Success(MoviePage(emptyList(), page, 1))
        override suspend fun searchMovie(query: String): ResultData<List<Movie>, String> {
            searchCallCount++
            return searchHandler(query, searchCallCount)
        }
        override suspend fun getRecommendationsForMovie(id: Int) = ResultData.Success(emptyList<Movie>())
        override suspend fun getMovieDetail(id: Int): ResultData<MovieDetail, String> =
            ResultData.ApiError("unused")
        override suspend fun getCastForMovie(id: Int) = ResultData.Success(emptyList<Cast>())
        override suspend fun getVideoForMovie(id: Int) = ResultData.Success(emptyList<Video>())
        override suspend fun getMovieGenres() = ResultData.Success(emptyList<Genre>())
    }
}