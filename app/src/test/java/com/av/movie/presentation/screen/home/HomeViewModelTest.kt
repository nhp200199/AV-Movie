package com.av.movie.presentation.screen.home

import com.av.movie.data.model.ResultData
import com.av.movie.domain.model.AppLanguage
import com.av.movie.domain.model.Cast
import com.av.movie.domain.model.Genre
import com.av.movie.domain.model.Movie
import com.av.movie.domain.model.MovieDetail
import com.av.movie.domain.model.MoviePage
import com.av.movie.domain.model.Video
import com.av.movie.domain.repository.LanguageRepository
import com.av.movie.domain.repository.MovieRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeViewModelTest {

    @Test
    fun languageChange_reloadsHomeDataImmediatelyAfterInitialLoad() = runBlocking {
        val languageRepository = FakeLanguageRepository(AppLanguage.VIETNAMESE)
        val movieRepository = FakeLanguageAwareMovieRepository(languageRepository)
        val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

        try {
            val viewModel = HomeViewModel(
                movieRepository = movieRepository,
                languageRepository = languageRepository,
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
            assertEquals("Action", enState.data.genres.first().name)
            assertEquals(listOf("vi", "en"), movieRepository.requestedLanguages)
            assertTrue(enState.data.nowPlayingMovies.size <= 5)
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

    private class FakeLanguageAwareMovieRepository(
        private val languageRepository: LanguageRepository
    ) : MovieRepository {
        val requestedLanguages = mutableListOf<String>()
        var loadCount: Int = 0
            private set

        private fun localizedMovie(id: Int): Movie {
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
            return ResultData.Success((1..6).map { localizedMovie(it) })
        }

        override suspend fun getPopularMovies(page: Int): ResultData<List<Movie>, String> {
            loadCount++
            requestedLanguages += languageRepository.currentLanguage.value.code
            return ResultData.Success(listOf(localizedMovie(10)))
        }

        override suspend fun getTopRatedMovies(page: Int): ResultData<List<Movie>, String> =
            ResultData.Success(listOf(localizedMovie(20)))

        override suspend fun getUpcomingMovies(page: Int): ResultData<List<Movie>, String> =
            ResultData.Success(emptyList())

        override suspend fun getMoviesByGenre(genreId: Int, page: Int): ResultData<MoviePage, String> =
            ResultData.Success(MoviePage(emptyList(), page, 1))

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
            val name = if (languageRepository.currentLanguage.value == AppLanguage.VIETNAMESE) {
                "Hành động"
            } else {
                "Action"
            }
            return ResultData.Success(listOf(Genre(28, name)))
        }
    }
}
