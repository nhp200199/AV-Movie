package com.av.movie.presentation.screen.explore

import com.av.movie.data.model.ResultData
import com.av.movie.domain.model.AppLanguage
import com.av.movie.domain.model.Cast
import com.av.movie.domain.model.Genre
import com.av.movie.domain.model.Movie
import com.av.movie.domain.model.MovieDetail
import com.av.movie.domain.model.MoviePage
import com.av.movie.domain.model.SearchedMovieHistoryEntry
import com.av.movie.domain.model.Video
import com.av.movie.domain.repository.LanguageRepository
import com.av.movie.domain.repository.MovieRepository
import com.av.movie.domain.repository.SearchHistoryRepository
import com.av.movie.domain.usecase.GetSearchedMoviesUseCase
import com.av.movie.domain.usecase.ManageSearchedMoviesUseCase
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

class ExploreViewModelTest {

    @Test
    fun initialLoad_withEmptyHistory_emitsHiddenWithoutFetchingDetails() = runBlocking {
        val searchHistoryRepo = FakeSearchHistoryRepository()
        val languageRepo = FakeLanguageRepository(AppLanguage.VIETNAMESE)
        val movieRepo = FakeMovieRepository(languageRepo)
        val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

        try {
            val viewModel = ExploreViewModel(
                searchHistoryRepository = searchHistoryRepo,
                getSearchedMoviesUseCase = GetSearchedMoviesUseCase(movieRepo),
                languageRepository = languageRepo,
                coroutineScopeOverride = testScope
            )

            assertEquals(ExploreUiState.Hidden, viewModel.uiState.value)
            assertTrue(movieRepo.requestedIds.isEmpty())
        } finally {
            testScope.cancel()
        }
    }

    @Test
    fun initialLoad_fetchesAllSavedIdsAndEmitsContentInDescendingSelectionOrder() = runBlocking {
        val searchHistoryRepo = FakeSearchHistoryRepository(
            initialMovies = listOf(
                SearchedMovieHistoryEntry(movieId = 20, selectedAtMillis = 2_000L),
                SearchedMovieHistoryEntry(movieId = 10, selectedAtMillis = 1_000L)
            )
        )
        val languageRepo = FakeLanguageRepository(AppLanguage.ENGLISH)
        val movieRepo = FakeMovieRepository(languageRepo)
        val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

        try {
            val viewModel = ExploreViewModel(
                searchHistoryRepository = searchHistoryRepo,
                getSearchedMoviesUseCase = GetSearchedMoviesUseCase(movieRepo),
                languageRepository = languageRepo,
                coroutineScopeOverride = testScope
            )

            val content = viewModel.uiState.first { it is ExploreUiState.Content } as ExploreUiState.Content
            assertEquals(listOf(20, 10), content.movies.map { it.id })
            assertEquals(listOf(20, 10), movieRepo.requestedIds)
        } finally {
            testScope.cancel()
        }
    }

    @Test
    fun initialLoad_whenAllRequestsFail_emitsHidden() = runBlocking {
        val searchHistoryRepo = FakeSearchHistoryRepository(
            initialMovies = listOf(
                SearchedMovieHistoryEntry(movieId = 1, selectedAtMillis = 2_000L),
                SearchedMovieHistoryEntry(movieId = 2, selectedAtMillis = 1_000L)
            )
        )
        val languageRepo = FakeLanguageRepository(AppLanguage.VIETNAMESE)
        val movieRepo = FakeMovieRepository(languageRepo).apply {
            failingIds += setOf(1, 2)
        }
        val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

        try {
            val viewModel = ExploreViewModel(
                searchHistoryRepository = searchHistoryRepo,
                getSearchedMoviesUseCase = GetSearchedMoviesUseCase(movieRepo),
                languageRepository = languageRepo,
                coroutineScopeOverride = testScope
            )

            assertEquals(ExploreUiState.Hidden, viewModel.uiState.value)
            assertEquals(listOf(1, 2), movieRepo.requestedIds)
        } finally {
            testScope.cancel()
        }
    }

    @Test
    fun initialLoad_whenSomeRequestsFail_emitsOnlySuccessfulMovies() = runBlocking {
        val searchHistoryRepo = FakeSearchHistoryRepository(
            initialMovies = listOf(
                SearchedMovieHistoryEntry(movieId = 3, selectedAtMillis = 3_000L),
                SearchedMovieHistoryEntry(movieId = 2, selectedAtMillis = 2_000L),
                SearchedMovieHistoryEntry(movieId = 1, selectedAtMillis = 1_000L)
            )
        )
        val languageRepo = FakeLanguageRepository(AppLanguage.ENGLISH)
        val movieRepo = FakeMovieRepository(languageRepo).apply {
            failingIds += 2
        }
        val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

        try {
            val viewModel = ExploreViewModel(
                searchHistoryRepository = searchHistoryRepo,
                getSearchedMoviesUseCase = GetSearchedMoviesUseCase(movieRepo),
                languageRepository = languageRepo,
                coroutineScopeOverride = testScope
            )

            val content = viewModel.uiState.first { it is ExploreUiState.Content } as ExploreUiState.Content
            assertEquals(listOf(3, 1), content.movies.map { it.id })
        } finally {
            testScope.cancel()
        }
    }

    @Test
    fun subsequentSearch_onlyFetchesNewIdsAndKeepsExistingContentUntilDone() = runBlocking {
        val searchHistoryRepo = FakeSearchHistoryRepository(
            initialMovies = listOf(
                SearchedMovieHistoryEntry(movieId = 1, selectedAtMillis = 1_000L)
            )
        )
        val languageRepo = FakeLanguageRepository(AppLanguage.ENGLISH)
        val gate = CompletableDeferred<Unit>()
        val movieRepo = FakeMovieRepository(languageRepo).apply {
            gateById[2] = gate
        }
        val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

        try {
            val viewModel = ExploreViewModel(
                searchHistoryRepository = searchHistoryRepo,
                getSearchedMoviesUseCase = GetSearchedMoviesUseCase(movieRepo),
                languageRepository = languageRepo,
                coroutineScopeOverride = testScope
            )

            val initial = viewModel.uiState.first { it is ExploreUiState.Content } as ExploreUiState.Content
            assertEquals(listOf(1), initial.movies.map { it.id })
            assertEquals(listOf(1), movieRepo.requestedIds)

            // User selects a new movie (id = 2) from SearchScreen
            searchHistoryRepo.saveSearchedMovie(movieId = 2, selectedAtMillis = 2_000L)

            // Existing content remains visible while waiting for new movie detail (no flicker to Loading)
            val whileFetching = viewModel.uiState.value as ExploreUiState.Content
            assertEquals(listOf(1), whileFetching.movies.map { it.id })
            assertEquals(listOf(1, 2), movieRepo.requestedIds)

            gate.complete(Unit)

            val updated = viewModel.uiState.first {
                it is ExploreUiState.Content && it.movies.map { movie -> movie.id } == listOf(2, 1)
            } as ExploreUiState.Content
            assertEquals(listOf(2, 1), updated.movies.map { it.id })
            assertEquals(listOf(1, 2), movieRepo.requestedIds)
        } finally {
            testScope.cancel()
        }
    }

    @Test
    fun subsequentSearch_reselectingCachedMovie_reordersImmediatelyWithoutApiCalls() = runBlocking {
        val searchHistoryRepo = FakeSearchHistoryRepository(
            initialMovies = listOf(
                SearchedMovieHistoryEntry(movieId = 2, selectedAtMillis = 2_000L),
                SearchedMovieHistoryEntry(movieId = 1, selectedAtMillis = 1_000L)
            )
        )
        val languageRepo = FakeLanguageRepository(AppLanguage.ENGLISH)
        val movieRepo = FakeMovieRepository(languageRepo)
        val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

        try {
            val viewModel = ExploreViewModel(
                searchHistoryRepository = searchHistoryRepo,
                getSearchedMoviesUseCase = GetSearchedMoviesUseCase(movieRepo),
                languageRepository = languageRepo,
                coroutineScopeOverride = testScope
            )

            assertEquals(listOf(2, 1), movieRepo.requestedIds)

            searchHistoryRepo.saveSearchedMovie(movieId = 1, selectedAtMillis = 3_000L)

            val reordered = viewModel.uiState.value as ExploreUiState.Content
            assertEquals(listOf(1, 2), reordered.movies.map { it.id })
            assertEquals(listOf(2, 1), movieRepo.requestedIds)
        } finally {
            testScope.cancel()
        }
    }

    @Test
    fun languageChange_clearsCacheAndReloadsAllSavedIdsInNewLanguage() = runBlocking {
        val searchHistoryRepo = FakeSearchHistoryRepository(
            initialMovies = listOf(
                SearchedMovieHistoryEntry(movieId = 1, selectedAtMillis = 2_000L),
                SearchedMovieHistoryEntry(movieId = 2, selectedAtMillis = 1_000L)
            )
        )
        val languageRepo = FakeLanguageRepository(AppLanguage.VIETNAMESE)
        val movieRepo = FakeMovieRepository(languageRepo)
        val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

        try {
            val viewModel = ExploreViewModel(
                searchHistoryRepository = searchHistoryRepo,
                getSearchedMoviesUseCase = GetSearchedMoviesUseCase(movieRepo),
                languageRepository = languageRepo,
                coroutineScopeOverride = testScope
            )

            val viContent = viewModel.uiState.value as ExploreUiState.Content
            assertEquals(listOf("Phim 1 VI", "Phim 2 VI"), viContent.movies.map { it.title })

            languageRepo.setLanguage(AppLanguage.ENGLISH)

            val enContent = viewModel.uiState.first {
                it is ExploreUiState.Content && it.movies.firstOrNull()?.title == "Movie 1 EN"
            } as ExploreUiState.Content
            assertEquals(listOf("Movie 1 EN", "Movie 2 EN"), enContent.movies.map { it.title })
            assertEquals(listOf(1, 2, 1, 2), movieRepo.requestedIds)
        } finally {
            testScope.cancel()
        }
    }

    @Test
    fun refreshIfNeeded_retriesOnlyMissingIdsAfterPartialOrFullFailure() = runBlocking {
        val searchHistoryRepo = FakeSearchHistoryRepository(
            initialMovies = listOf(
                SearchedMovieHistoryEntry(movieId = 2, selectedAtMillis = 2_000L),
                SearchedMovieHistoryEntry(movieId = 1, selectedAtMillis = 1_000L)
            )
        )
        val languageRepo = FakeLanguageRepository(AppLanguage.ENGLISH)
        val movieRepo = FakeMovieRepository(languageRepo).apply {
            failingIds += 2
        }
        val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

        try {
            val viewModel = ExploreViewModel(
                searchHistoryRepository = searchHistoryRepo,
                getSearchedMoviesUseCase = GetSearchedMoviesUseCase(movieRepo),
                languageRepository = languageRepo,
                coroutineScopeOverride = testScope
            )

            // Initially only movie 1 succeeded
            val partial = viewModel.uiState.value as ExploreUiState.Content
            assertEquals(listOf(1), partial.movies.map { it.id })
            assertEquals(listOf(2, 1), movieRepo.requestedIds)

            // Network recovers for movie 2
            movieRepo.failingIds.remove(2)
            viewModel.refreshIfNeeded()

            val recovered = viewModel.uiState.value as ExploreUiState.Content
            assertEquals(listOf(2, 1), recovered.movies.map { it.id })
            assertEquals(listOf(2, 1, 2), movieRepo.requestedIds)

            // Subsequent refreshIfNeeded with everything cached is a no-op
            viewModel.refreshIfNeeded()
            assertEquals(listOf(2, 1, 2), movieRepo.requestedIds)
        } finally {
            testScope.cancel()
        }
    }

    private class FakeLanguageRepository(initial: AppLanguage) : LanguageRepository {
        private val _currentLanguage = MutableStateFlow(initial)
        override val currentLanguage: StateFlow<AppLanguage> = _currentLanguage.asStateFlow()

        override fun setLanguage(language: AppLanguage) {
            _currentLanguage.value = language
        }
    }

    private class FakeSearchHistoryRepository(
        initialMovies: List<SearchedMovieHistoryEntry> = emptyList()
    ) : SearchHistoryRepository {
        private val manageSearchedMoviesUseCase = ManageSearchedMoviesUseCase()
        private val recentSearches = MutableStateFlow<List<String>>(emptyList())
        private val searchedMovies = MutableStateFlow(manageSearchedMoviesUseCase.normalize(initialMovies))

        override fun observeRecentSearches(): Flow<List<String>> = recentSearches.asStateFlow()

        override suspend fun saveQuery(query: String) = Unit

        override suspend fun removeQuery(query: String) = Unit

        override fun observeSearchedMovies(): Flow<List<SearchedMovieHistoryEntry>> =
            searchedMovies.asStateFlow()

        override suspend fun saveSearchedMovie(movieId: Int, selectedAtMillis: Long) {
            searchedMovies.value = manageSearchedMoviesUseCase.upsertMovie(
                current = searchedMovies.value,
                movieId = movieId,
                selectedAtMillis = selectedAtMillis
            )
        }
    }

    private class FakeMovieRepository(
        private val languageRepository: LanguageRepository
    ) : MovieRepository {
        val requestedIds = mutableListOf<Int>()
        val failingIds = mutableSetOf<Int>()
        val gateById = mutableMapOf<Int, CompletableDeferred<Unit>>()

        override suspend fun getMovieDetail(id: Int): ResultData<MovieDetail, String> {
            requestedIds += id
            gateById[id]?.await()
            if (id in failingIds) {
                return ResultData.OperationError(RuntimeException("Network error for $id"))
            }
            val title = if (languageRepository.currentLanguage.value == AppLanguage.VIETNAMESE) {
                "Phim $id VI"
            } else {
                "Movie $id EN"
            }
            return ResultData.Success(
                MovieDetail(
                    adult = false,
                    backdropPath = "/backdrop_$id.jpg",
                    genres = listOf(Genre(28, "Action")),
                    id = id,
                    originalLanguage = "en",
                    originalTitle = title,
                    overview = "Overview",
                    popularity = 100.0,
                    posterPath = "/poster_$id.jpg",
                    releaseDate = "2024-01-01",
                    title = title,
                    video = false,
                    voteAverage = 8.0,
                    voteCount = 100,
                    duration = 120
                )
            )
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
}
