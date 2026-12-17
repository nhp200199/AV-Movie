package com.av.movie.presentation.screen.categoryDetail

import androidx.lifecycle.SavedStateHandle
import androidx.paging.LoadState
import com.av.movie.core.network.INetworkManager
import com.av.movie.core.network.NoNetworkConnectionException
import com.av.movie.core.network.UnknownException
import com.av.movie.data.model.ResultData
import com.av.movie.domain.model.Cast
import com.av.movie.domain.model.Category
import com.av.movie.domain.model.Genre
import com.av.movie.domain.model.Movie
import com.av.movie.domain.model.MovieDetail
import com.av.movie.domain.model.MovieListingSource
import com.av.movie.domain.model.MoviePage
import com.av.movie.domain.model.Video
import com.av.movie.domain.repository.MovieRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class CategoryDetailViewModelTest {

    @Test
    fun resolveMovieListingSource_returnsByCategoryWhenCategoryPresent() {
        val handle = SavedStateHandle(mapOf("category" to Category.TOP_RATED))

        val source = resolveMovieListingSource(handle)

        assertEquals(MovieListingSource.ByCategory(Category.TOP_RATED), source)
    }

    @Test
    fun resolveMovieListingSource_returnsByCategoryForDiscoverCategories() {
        Category.discoverCategories.forEach { category ->
            val handle = SavedStateHandle(mapOf("category" to category))

            val source = resolveMovieListingSource(handle)

            assertEquals(MovieListingSource.ByCategory(category), source)
        }
    }

    @Test
    fun resolveMovieListingSource_returnsByGenreWhenGenreIdPresent() {
        val handle = SavedStateHandle(mapOf("genreId" to 28, "genreName" to "Action"))

        val source = resolveMovieListingSource(handle)

        assertEquals(MovieListingSource.ByGenre(28), source)
    }

    @Test
    fun resolveMovieListingSource_returnsNullWhenNeitherArgumentPresent() {
        val handle = SavedStateHandle()

        val source = resolveMovieListingSource(handle)

        assertNull(source)
    }

    @Test
    fun shouldAutoRetryPagingOnReconnect_triggersForRefreshOrAppendNetworkErrorOnly() {
        val notLoading = LoadState.NotLoading(endOfPaginationReached = false)
        val loading = LoadState.Loading
        val networkError = LoadState.Error(NoNetworkConnectionException())
        val timeoutError = LoadState.Error(IOException("timeout"))
        val apiError = LoadState.Error(UnknownException())

        assertTrue(shouldAutoRetryPagingOnReconnect(refreshState = networkError, appendState = notLoading))
        assertTrue(shouldAutoRetryPagingOnReconnect(refreshState = notLoading, appendState = networkError))
        assertTrue(shouldAutoRetryPagingOnReconnect(refreshState = networkError, appendState = apiError))

        assertFalse(shouldAutoRetryPagingOnReconnect(refreshState = timeoutError, appendState = notLoading))
        assertFalse(shouldAutoRetryPagingOnReconnect(refreshState = notLoading, appendState = timeoutError))
        assertFalse(shouldAutoRetryPagingOnReconnect(refreshState = apiError, appendState = notLoading))
        assertFalse(shouldAutoRetryPagingOnReconnect(refreshState = notLoading, appendState = apiError))
        assertFalse(shouldAutoRetryPagingOnReconnect(refreshState = loading, appendState = notLoading))
        assertFalse(shouldAutoRetryPagingOnReconnect(refreshState = notLoading, appendState = notLoading))
    }

    @Test
    fun networkReconnected_emitsOnlyOnFalseToTrueTransition() = runBlocking {
        val networkManager = FakeNetworkManager(initialConnected = false)
        val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val viewModel = CategoryDetailViewModel(
                savedStateHandle = SavedStateHandle(mapOf("category" to Category.POPULAR)),
                movieRepository = FakeMovieRepository(),
                networkManager = networkManager,
                coroutineScopeOverride = testScope
            )
            val events = mutableListOf<Unit>()
            val collector = testScope.launch {
                viewModel.networkReconnected.collect { events.add(it) }
            }

            assertTrue(events.isEmpty())

            networkManager.setConnected(true)
            assertEquals(1, events.size)

            networkManager.setConnected(true)
            assertEquals(1, events.size)

            networkManager.setConnected(false)
            networkManager.setConnected(true)
            assertEquals(2, events.size)

            collector.cancel()
        } finally {
            testScope.cancel()
        }
    }

    private class FakeNetworkManager(initialConnected: Boolean) : INetworkManager {
        private val connected = MutableStateFlow(initialConnected)
        override fun isNetworkConnected(): Boolean = connected.value
        override fun observeIsNetworkConnected(): Flow<Boolean> = connected
        fun setConnected(isConnected: Boolean) {
            connected.value = isConnected
        }
    }

    private class FakeMovieRepository : MovieRepository {
        override suspend fun getNowPlayingMovies(page: Int) = ResultData.Success(emptyList<Movie>())
        override suspend fun getPopularMovies(page: Int) = ResultData.Success(emptyList<Movie>())
        override suspend fun getTopRatedMovies(page: Int) = ResultData.Success(emptyList<Movie>())
        override suspend fun getUpcomingMovies(page: Int) = ResultData.Success(emptyList<Movie>())
        override suspend fun getMoviesByGenre(genreId: Int, page: Int) =
            ResultData.Success(MoviePage(emptyList(), page, 1))
        override suspend fun searchMovie(query: String) = ResultData.Success(emptyList<Movie>())
        override suspend fun getRecommendationsForMovie(id: Int) = ResultData.Success(emptyList<Movie>())
        override suspend fun getMovieDetail(id: Int): ResultData<MovieDetail, String> =
            ResultData.ApiError("unused")
        override suspend fun getCastForMovie(id: Int) = ResultData.Success(emptyList<Cast>())
        override suspend fun getVideoForMovie(id: Int) = ResultData.Success(emptyList<Video>())
        override suspend fun getMovieGenres() = ResultData.Success(emptyList<Genre>())
    }
}