package com.av.movie.presentation.screen.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.av.movie.data.model.ResultData
import com.av.movie.domain.model.AppLanguage
import com.av.movie.domain.model.Genre
import com.av.movie.domain.model.Movie
import com.av.movie.domain.repository.LanguageRepository
import com.av.movie.domain.repository.MovieRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class HomeData(
    val nowPlayingMovies: List<Movie> = emptyList(),
    val popularMovies: List<Movie> = emptyList(),
    val genres: List<Genre> = emptyList(),
    val topRatedMovies: List<Movie> = emptyList()
)

sealed class HomeUiState {
    data object Initial : HomeUiState()
    data object Loading : HomeUiState()
    data class Success(val data: HomeData) : HomeUiState()
    data object Error : HomeUiState()
}

@HiltViewModel
class HomeViewModel internal constructor(
    private val movieRepository: MovieRepository,
    private val languageRepository: LanguageRepository,
    private val coroutineScopeOverride: CoroutineScope?
) : ViewModel() {

    @Inject
    constructor(
        movieRepository: MovieRepository,
        languageRepository: LanguageRepository
    ) : this(movieRepository, languageRepository, null)

    private val scope: CoroutineScope
        get() = coroutineScopeOverride ?: viewModelScope

    private val _uiState = MutableStateFlow<HomeUiState>(HomeUiState.Initial)
    val uiState: StateFlow<HomeUiState> = _uiState
        .map {
            if (it !is HomeUiState.Success) return@map it

            val currentHomeUi = it.data
            val simplifiedPlayingMovies = currentHomeUi.nowPlayingMovies.take(5)
            return@map it.copy(data = currentHomeUi.copy(nowPlayingMovies = simplifiedPlayingMovies))
        }.stateIn(
            scope,
            SharingStarted.WhileSubscribed(),
            HomeUiState.Initial
        )

    private var loadedLanguage: AppLanguage? = null
    private var loadJob: Job? = null

    init {
        scope.launch {
            languageRepository.currentLanguage.collect { language ->
                if (loadedLanguage != null && language != loadedLanguage) {
                    getInitialData()
                }
            }
        }
    }

    fun getInitialData() {
        loadJob?.cancel()
        loadedLanguage = languageRepository.currentLanguage.value
        _uiState.value = HomeUiState.Loading

        loadJob = scope.launch {
            val popularMoviesDeferred = async { movieRepository.getPopularMovies() }
            val nowPlayingMoviesDeferred = async { movieRepository.getNowPlayingMovies() }
            val genreDeferred = async { movieRepository.getMovieGenres() }
            val topRatedMoviesDeferred = async { movieRepository.getTopRatedMovies() }

            val nowPlayingMoviesResult = nowPlayingMoviesDeferred.await()
            val popularMoviesResult = popularMoviesDeferred.await()
            val genreResult = genreDeferred.await()
            val topRatedMoviesResult = topRatedMoviesDeferred.await()

            val listOfResults = listOf(
                nowPlayingMoviesResult,
                popularMoviesResult,
                genreResult,
                topRatedMoviesResult
            )

            if (listOfResults.any { it !is ResultData.Success }) {
                _uiState.value = HomeUiState.Error
                return@launch
            }

            val nowPlayingMovies = (nowPlayingMoviesResult as ResultData.Success).data
            val popularMovies = (popularMoviesResult as ResultData.Success).data
            val genres = (genreResult as ResultData.Success).data
            val topRatedMovies = (topRatedMoviesResult as ResultData.Success).data

            _uiState.value = HomeUiState.Success(
                HomeData(
                    nowPlayingMovies = nowPlayingMovies,
                    popularMovies = popularMovies,
                    genres = genres,
                    topRatedMovies = topRatedMovies
                )
            )
        }
    }
}
