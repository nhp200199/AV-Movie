package com.av.movie.presentation.screen.explore

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.av.movie.domain.model.AppLanguage
import com.av.movie.domain.model.Movie
import com.av.movie.domain.model.SearchedMovieHistoryEntry
import com.av.movie.domain.repository.LanguageRepository
import com.av.movie.domain.repository.SearchHistoryRepository
import com.av.movie.domain.usecase.GetSearchedMoviesUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface ExploreUiState {
    data object Hidden : ExploreUiState
    data object Loading : ExploreUiState
    data class Content(val movies: List<Movie>) : ExploreUiState
}

@HiltViewModel
class ExploreViewModel internal constructor(
    private val searchHistoryRepository: SearchHistoryRepository,
    private val getSearchedMoviesUseCase: GetSearchedMoviesUseCase,
    private val languageRepository: LanguageRepository,
    private val coroutineScopeOverride: CoroutineScope?
) : ViewModel() {

    @Inject
    constructor(
        searchHistoryRepository: SearchHistoryRepository,
        getSearchedMoviesUseCase: GetSearchedMoviesUseCase,
        languageRepository: LanguageRepository
    ) : this(
        searchHistoryRepository = searchHistoryRepository,
        getSearchedMoviesUseCase = getSearchedMoviesUseCase,
        languageRepository = languageRepository,
        coroutineScopeOverride = null
    )

    private val scope: CoroutineScope
        get() = coroutineScopeOverride ?: viewModelScope

    private val _uiState = MutableStateFlow<ExploreUiState>(ExploreUiState.Hidden)
    val uiState: StateFlow<ExploreUiState> = _uiState.asStateFlow()

    private var cachedLanguage: AppLanguage? = null
    private val cachedMoviesById = LinkedHashMap<Int, Movie>()
    private var latestEntries: List<SearchedMovieHistoryEntry> = emptyList()
    private var loadJob: Job? = null

    init {
        scope.launch {
            combine(
                searchHistoryRepository.observeSearchedMovies(),
                languageRepository.currentLanguage
            ) { entries, language ->
                entries to language
            }
                .distinctUntilChanged()
                .collect { (entries, language) ->
                    handleInputsChanged(entries, language)
                }
        }
    }

    fun refreshIfNeeded() {
        if (loadJob?.isActive == true) return
        val entries = latestEntries
        val language = cachedLanguage ?: languageRepository.currentLanguage.value
        if (entries.isEmpty()) return

        val missingEntries = entries.filter { it.movieId !in cachedMoviesById }
        if (missingEntries.isEmpty()) return

        startFetchingMissing(entries, missingEntries, language)
    }

    private fun handleInputsChanged(
        entries: List<SearchedMovieHistoryEntry>,
        language: AppLanguage
    ) {
        latestEntries = entries
        val languageChanged = cachedLanguage != null && cachedLanguage != language
        if (languageChanged) {
            cachedMoviesById.clear()
        }
        cachedLanguage = language

        if (entries.isEmpty()) {
            loadJob?.cancel()
            cachedMoviesById.clear()
            _uiState.value = ExploreUiState.Hidden
            return
        }

        val validIds = entries.map { it.movieId }.toSet()
        cachedMoviesById.keys.retainAll(validIds)

        val missingEntries = entries.filter { it.movieId !in cachedMoviesById }
        if (missingEntries.isEmpty()) {
            loadJob?.cancel()
            emitOrderedContent(entries)
            return
        }

        startFetchingMissing(entries, missingEntries, language)
    }

    private fun startFetchingMissing(
        entries: List<SearchedMovieHistoryEntry>,
        missingEntries: List<SearchedMovieHistoryEntry>,
        language: AppLanguage
    ) {
        loadJob?.cancel()
        if (cachedMoviesById.isEmpty()) {
            _uiState.value = ExploreUiState.Loading
        }

        loadJob = scope.launch {
            val fetched = getSearchedMoviesUseCase(missingEntries)
            if (cachedLanguage != language || latestEntries != entries) {
                return@launch
            }
            for (movie in fetched) {
                cachedMoviesById[movie.id] = movie
            }
            emitOrderedContent(entries)
        }
    }

    private fun emitOrderedContent(entries: List<SearchedMovieHistoryEntry>) {
        val orderedMovies = entries.mapNotNull { cachedMoviesById[it.movieId] }
        _uiState.value = if (orderedMovies.isEmpty()) {
            ExploreUiState.Hidden
        } else {
            ExploreUiState.Content(orderedMovies)
        }
    }
}
