package com.av.movie.presentation.screen.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.av.movie.core.network.DataErrorType
import com.av.movie.core.network.INetworkManager
import com.av.movie.core.network.networkReconnections
import com.av.movie.core.network.toDataErrorType
import com.av.movie.data.model.ResultData
import com.av.movie.domain.model.AppLanguage
import com.av.movie.domain.model.Category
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
    val topRatedMovies: List<Movie> = emptyList(),
    val discoverSections: Map<Category, List<Movie>> = emptyMap()
) {
    val isEmpty: Boolean
        get() = nowPlayingMovies.isEmpty() &&
            popularMovies.isEmpty() &&
            genres.isEmpty() &&
            topRatedMovies.isEmpty() &&
            discoverSections.values.all { it.isEmpty() }
}

sealed class HomeUiState {
    data object Initial : HomeUiState()
    data object Loading : HomeUiState()
    data class Success(val data: HomeData) : HomeUiState()
    data class Error(val errorType: DataErrorType = DataErrorType.API) : HomeUiState()
}

@HiltViewModel
class HomeViewModel internal constructor(
    private val movieRepository: MovieRepository,
    private val languageRepository: LanguageRepository,
    private val networkManager: INetworkManager,
    private val coroutineScopeOverride: CoroutineScope?
) : ViewModel() {

    @Inject
    constructor(
        movieRepository: MovieRepository,
        languageRepository: LanguageRepository,
        networkManager: INetworkManager
    ) : this(movieRepository, languageRepository, networkManager, null)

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
    private var hasLoadedForCurrentLanguage: Boolean = false
    private var loadJob: Job? = null

    init {
        scope.launch {
            languageRepository.currentLanguage.collect { language ->
                if (loadedLanguage != null && language != loadedLanguage) {
                    hasLoadedForCurrentLanguage = false
                    getInitialData()
                }
            }
        }

        scope.launch {
            networkManager.observeIsNetworkConnected()
                .networkReconnections()
                .collect {
                    val currentError = _uiState.value as? HomeUiState.Error
                    if (!hasLoadedForCurrentLanguage && currentError?.errorType == DataErrorType.NETWORK) {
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
            val discoverDeferredMap = Category.discoverCategories.associateWith { category ->
                val filter = requireNotNull(category.discoverFilter)
                async { movieRepository.discoverMovies(filter = filter) }
            }

            val nowPlayingMoviesResult = nowPlayingMoviesDeferred.await()
            val popularMoviesResult = popularMoviesDeferred.await()
            val genreResult = genreDeferred.await()
            val topRatedMoviesResult = topRatedMoviesDeferred.await()
            val discoverResults = discoverDeferredMap.mapValues { (_, deferred) -> deferred.await() }

            val listOfResults = listOf(
                nowPlayingMoviesResult,
                popularMoviesResult,
                genreResult,
                topRatedMoviesResult
            ) + discoverResults.values

            val failedErrorTypes = listOfResults.mapNotNull { it.toDataErrorType() }
            if (failedErrorTypes.isNotEmpty()) {
                val errorType = if (DataErrorType.NETWORK in failedErrorTypes) {
                    DataErrorType.NETWORK
                } else {
                    DataErrorType.API
                }
                _uiState.value = HomeUiState.Error(errorType)
                return@launch
            }

            val nowPlayingMovies = (nowPlayingMoviesResult as ResultData.Success).data
            val popularMovies = (popularMoviesResult as ResultData.Success).data
            val genres = (genreResult as ResultData.Success).data
            val topRatedMovies = (topRatedMoviesResult as ResultData.Success).data
            val discoverSections = discoverResults.mapValues { (_, result) ->
                (result as ResultData.Success).data.movies
            }

            hasLoadedForCurrentLanguage = true
            _uiState.value = HomeUiState.Success(
                HomeData(
                    nowPlayingMovies = nowPlayingMovies,
                    popularMovies = popularMovies,
                    genres = genres,
                    topRatedMovies = topRatedMovies,
                    discoverSections = discoverSections
                )
            )
        }
    }
}