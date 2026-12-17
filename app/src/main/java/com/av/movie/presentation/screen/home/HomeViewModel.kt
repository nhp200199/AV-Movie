package com.av.movie.presentation.screen.home

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.av.movie.core.network.DataErrorType
import com.av.movie.core.network.INetworkManager
import com.av.movie.core.network.networkReconnections
import com.av.movie.core.network.toDataErrorType
import com.av.movie.core.network.toErrorCode
import com.av.movie.data.model.ResultData
import com.av.movie.domain.model.AppLanguage
import com.av.movie.domain.model.Category
import com.av.movie.domain.model.Genre
import com.av.movie.domain.model.Movie
import com.av.movie.domain.model.MoviePage
import com.av.movie.domain.repository.LanguageRepository
import com.av.movie.domain.repository.MovieRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

private const val DEFAULT_PROGRESSIVE_REVEAL_DELAY_MS = 5_000L
private const val HOME_VM_TAG = "HomeViewModel"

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
    data class Error(
        val errorType: DataErrorType = DataErrorType.API,
        val errorCode: String? = null
    ) : HomeUiState()
}

private sealed interface HomeLoadEvent {
    data class NowPlaying(val result: ResultData<List<Movie>, String>) : HomeLoadEvent
    data class Popular(val result: ResultData<List<Movie>, String>) : HomeLoadEvent
    data class Genres(val result: ResultData<List<Genre>, String>) : HomeLoadEvent
    data class TopRated(val result: ResultData<List<Movie>, String>) : HomeLoadEvent
    data class Discover(val category: Category, val result: ResultData<MoviePage, String>) : HomeLoadEvent
    data object GraceWindowElapsed : HomeLoadEvent
}

@HiltViewModel
class HomeViewModel internal constructor(
    private val movieRepository: MovieRepository,
    private val languageRepository: LanguageRepository,
    private val networkManager: INetworkManager,
    private val coroutineScopeOverride: CoroutineScope?,
    private val progressiveRevealDelayMs: Long = DEFAULT_PROGRESSIVE_REVEAL_DELAY_MS
) : ViewModel() {

    @Inject
    constructor(
        movieRepository: MovieRepository,
        languageRepository: LanguageRepository,
        networkManager: INetworkManager
    ) : this(
        movieRepository = movieRepository,
        languageRepository = languageRepository,
        networkManager = networkManager,
        coroutineScopeOverride = null,
        progressiveRevealDelayMs = DEFAULT_PROGRESSIVE_REVEAL_DELAY_MS
    )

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
            SharingStarted.Eagerly,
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
            val events = Channel<HomeLoadEvent>(Channel.UNLIMITED)
            val totalRequests = 4 + Category.discoverCategories.size

            val requestJobs = buildList {
                add(launch { events.send(HomeLoadEvent.Popular(movieRepository.getPopularMovies())) })
                add(launch { events.send(HomeLoadEvent.NowPlaying(movieRepository.getNowPlayingMovies())) })
                add(launch { events.send(HomeLoadEvent.Genres(movieRepository.getMovieGenres())) })
                add(launch { events.send(HomeLoadEvent.TopRated(movieRepository.getTopRatedMovies())) })
                Category.discoverCategories.forEach { category ->
                    val filter = requireNotNull(category.discoverFilter)
                    add(
                        launch {
                            events.send(HomeLoadEvent.Discover(category, movieRepository.discoverMovies(filter = filter)))
                        }
                    )
                }
            }

            val timerJob = launch {
                delay(progressiveRevealDelayMs)
                events.send(HomeLoadEvent.GraceWindowElapsed)
            }

            var completedCount = 0
            var graceElapsed = false
            var hasAnySuccess = false
            var currentData = HomeData()
            val failures = mutableListOf<ResultData<*, *>>()

            while (completedCount < totalRequests) {
                when (val event = events.receive()) {
                    HomeLoadEvent.GraceWindowElapsed -> {
                        graceElapsed = true
                        if (!currentData.isEmpty) {
                            hasLoadedForCurrentLanguage = true
                            _uiState.value = HomeUiState.Success(currentData)
                        }
                    }

                    is HomeLoadEvent.NowPlaying -> {
                        completedCount++
                        when (val result = event.result) {
                            is ResultData.Success -> {
                                hasAnySuccess = true
                                currentData = currentData.copy(nowPlayingMovies = result.data)
                            }
                            else -> failures += result
                        }
                    }

                    is HomeLoadEvent.Popular -> {
                        completedCount++
                        when (val result = event.result) {
                            is ResultData.Success -> {
                                hasAnySuccess = true
                                currentData = currentData.copy(popularMovies = result.data)
                            }
                            else -> failures += result
                        }
                    }

                    is HomeLoadEvent.Genres -> {
                        completedCount++
                        when (val result = event.result) {
                            is ResultData.Success -> {
                                hasAnySuccess = true
                                currentData = currentData.copy(genres = result.data)
                            }
                            else -> failures += result
                        }
                    }

                    is HomeLoadEvent.TopRated -> {
                        completedCount++
                        when (val result = event.result) {
                            is ResultData.Success -> {
                                hasAnySuccess = true
                                currentData = currentData.copy(topRatedMovies = result.data)
                            }
                            else -> failures += result
                        }
                    }

                    is HomeLoadEvent.Discover -> {
                        completedCount++
                        when (val result = event.result) {
                            is ResultData.Success -> {
                                hasAnySuccess = true
                                val updatedDiscover = buildMap {
                                    Category.discoverCategories.forEach { category ->
                                        if (category == event.category) {
                                            put(category, result.data.movies)
                                        } else {
                                            currentData.discoverSections[category]?.let { put(category, it) }
                                        }
                                    }
                                }
                                currentData = currentData.copy(discoverSections = updatedDiscover)
                            }
                            else -> failures += result
                        }
                    }
                }

                // Fail-fast when offline and nothing has loaded yet instead of waiting on pending requests.
                val hasNetworkOfflineError = failures.any { it.toDataErrorType() == DataErrorType.NETWORK }
                if (!hasAnySuccess && hasNetworkOfflineError) {
                    timerJob.cancel()
                    requestJobs.forEach { it.cancel() }
                    hasLoadedForCurrentLanguage = false
                    _uiState.value = buildErrorState(failures)
                    return@launch
                }

                if (completedCount < totalRequests && graceElapsed && !currentData.isEmpty) {
                    hasLoadedForCurrentLanguage = true
                    _uiState.value = HomeUiState.Success(currentData)
                }
            }

            timerJob.cancel()
            if (hasAnySuccess) {
                if (failures.isNotEmpty()) {
                    val codes = failures.mapNotNull { it.toErrorCode() }.joinToString()
                    runCatching { Log.w(HOME_VM_TAG, "Home partial load finished with errors: $codes") }
                }
                hasLoadedForCurrentLanguage = true
                _uiState.value = HomeUiState.Success(currentData)
            } else {
                hasLoadedForCurrentLanguage = false
                _uiState.value = buildErrorState(failures)
            }
        }
    }

    private fun buildErrorState(failures: List<ResultData<*, *>>): HomeUiState.Error {
        val networkFailure = failures.firstOrNull { it.toDataErrorType() == DataErrorType.NETWORK }
        if (networkFailure != null) {
            return HomeUiState.Error(
                errorType = DataErrorType.NETWORK,
                errorCode = networkFailure.toErrorCode()
            )
        }
        val firstFailure = failures.firstOrNull()
        return HomeUiState.Error(
            errorType = firstFailure?.toDataErrorType() ?: DataErrorType.API,
            errorCode = firstFailure?.toErrorCode()
        )
    }
}