package com.av.movie.presentation.screen.explore

import com.av.movie.domain.model.SearchedMovie
import com.av.movie.domain.repository.SearchHistoryRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class ExploreViewModelTest {

    @Test
    fun initialLoad_withEmptyHistory_emitsHidden() = runBlocking {
        val searchHistoryRepo = FakeSearchHistoryRepository()
        val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

        try {
            val viewModel = ExploreViewModel(
                searchHistoryRepository = searchHistoryRepo,
                coroutineScopeOverride = testScope
            )
            val collectJob = testScope.launch { viewModel.uiState.collect() }

            assertEquals(ExploreUiState.Hidden, viewModel.uiState.value)
            collectJob.cancel()
        } finally {
            testScope.cancel()
        }
    }

    @Test
    fun initialLoad_emitsSavedSearchedMoviesInDescendingOrder() = runBlocking {
        val searchHistoryRepo = FakeSearchHistoryRepository(
            initialMovies = listOf(
                searchedMovie(movieId = 10, title = "Older", selectedAtMillis = 1_000L),
                searchedMovie(movieId = 20, title = "Newer", selectedAtMillis = 2_000L)
            )
        )
        val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

        try {
            val viewModel = ExploreViewModel(
                searchHistoryRepository = searchHistoryRepo,
                coroutineScopeOverride = testScope
            )

            val content = viewModel.uiState.first { it is ExploreUiState.Content } as ExploreUiState.Content
            assertEquals(listOf(20, 10), content.movies.map { it.id })
            assertEquals(listOf("Newer", "Older"), content.movies.map { it.title })
        } finally {
            testScope.cancel()
        }
    }

    @Test
    fun saveSearchedMovie_updatesContentAndOrderImmediatelyWithoutApiCalls() = runBlocking {
        val searchHistoryRepo = FakeSearchHistoryRepository(
            initialMovies = listOf(
                searchedMovie(movieId = 1, title = "Movie 1", selectedAtMillis = 1_000L)
            )
        )
        val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

        try {
            val viewModel = ExploreViewModel(
                searchHistoryRepository = searchHistoryRepo,
                coroutineScopeOverride = testScope
            )
            val collectJob = testScope.launch { viewModel.uiState.collect() }

            val initial = viewModel.uiState.value as ExploreUiState.Content
            assertEquals(listOf(1), initial.movies.map { it.id })

            searchHistoryRepo.saveSearchedMovie(
                searchedMovie(movieId = 2, title = "Movie 2", selectedAtMillis = 2_000L)
            )

            val added = viewModel.uiState.value as ExploreUiState.Content
            assertEquals(listOf(2, 1), added.movies.map { it.id })
            assertEquals(listOf("Movie 2", "Movie 1"), added.movies.map { it.title })

            searchHistoryRepo.saveSearchedMovie(
                searchedMovie(movieId = 1, title = "Movie 1 Updated", selectedAtMillis = 3_000L)
            )

            val reordered = viewModel.uiState.value as ExploreUiState.Content
            assertEquals(listOf(1, 2), reordered.movies.map { it.id })
            assertEquals(listOf("Movie 1 Updated", "Movie 2"), reordered.movies.map { it.title })

            collectJob.cancel()
        } finally {
            testScope.cancel()
        }
    }

    private fun searchedMovie(
        movieId: Int,
        title: String,
        selectedAtMillis: Long
    ) = SearchedMovie(
        movieId = movieId,
        title = title,
        posterPath = "/poster_$movieId.jpg",
        backdropPath = "/backdrop_$movieId.jpg",
        voteAverage = 8.0,
        releaseDate = "2024-01-01",
        selectedAtMillis = selectedAtMillis
    )

    private class FakeSearchHistoryRepository(
        initialMovies: List<SearchedMovie> = emptyList()
    ) : SearchHistoryRepository {
        private val recentSearches = MutableStateFlow<List<String>>(emptyList())
        private val searchedMovies = MutableStateFlow(
            initialMovies
                .sortedByDescending { it.selectedAtMillis }
                .take(SearchHistoryRepository.MAX_SEARCHED_MOVIES)
        )

        override fun observeRecentSearches(): Flow<List<String>> = recentSearches.asStateFlow()

        override suspend fun saveQuery(query: String) = Unit

        override suspend fun removeQuery(query: String) = Unit

        override fun observeSearchedMovies(): Flow<List<SearchedMovie>> = searchedMovies.asStateFlow()

        override suspend fun saveSearchedMovie(movie: SearchedMovie) {
            searchedMovies.value = (searchedMovies.value.filterNot { it.movieId == movie.movieId } + movie)
                .sortedByDescending { it.selectedAtMillis }
                .take(SearchHistoryRepository.MAX_SEARCHED_MOVIES)
        }
    }
}