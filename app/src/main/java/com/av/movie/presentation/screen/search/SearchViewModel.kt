package com.av.movie.presentation.screen.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.av.movie.core.network.DataErrorType
import com.av.movie.core.network.INetworkManager
import com.av.movie.core.network.networkReconnections
import com.av.movie.core.network.toDataErrorType
import com.av.movie.core.network.toErrorCode
import com.av.movie.data.model.ResultData
import com.av.movie.domain.analytics.AnalyticsEvent
import com.av.movie.domain.analytics.AnalyticsMovieSources
import com.av.movie.domain.analytics.AnalyticsTracker
import com.av.movie.domain.analytics.NoOpAnalyticsTracker
import com.av.movie.domain.model.AvailableSearchFilters
import com.av.movie.domain.model.DEFAULT_TMDB_GENRES
import com.av.movie.domain.model.Movie
import com.av.movie.domain.model.SearchMovieFilter
import com.av.movie.domain.model.SearchedMovie
import com.av.movie.domain.repository.LanguageRepository
import com.av.movie.domain.repository.MovieRepository
import com.av.movie.domain.repository.SearchHistoryRepository
import com.av.movie.domain.usecase.FilterAndSortSearchMoviesUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Locale
import javax.inject.Inject

data class SearchUiState(
    val recentSearches: List<String> = emptyList(),
    val resultState: SearchResultState = SearchResultState.Idle,
    val activeFilter: SearchMovieFilter = SearchMovieFilter.EMPTY,
    val availableFilters: AvailableSearchFilters = AvailableSearchFilters.EMPTY,
    val activeFilterChips: List<ActiveFilterChip> = emptyList(),
    val showFilterIcon: Boolean = false,
    val filterRevision: Int = 0
)

@HiltViewModel
class SearchViewModel internal constructor(
    private val movieRepository: MovieRepository,
    private val searchHistoryRepository: SearchHistoryRepository,
    private val filterAndSortSearchMoviesUseCase: FilterAndSortSearchMoviesUseCase,
    private val languageRepository: LanguageRepository,
    private val networkManager: INetworkManager,
    private val analyticsTracker: AnalyticsTracker = NoOpAnalyticsTracker,
    private val coroutineScopeOverride: CoroutineScope? = null
) : ViewModel() {

    @Inject
    constructor(
        movieRepository: MovieRepository,
        searchHistoryRepository: SearchHistoryRepository,
        filterAndSortSearchMoviesUseCase: FilterAndSortSearchMoviesUseCase,
        languageRepository: LanguageRepository,
        networkManager: INetworkManager,
        analyticsTracker: AnalyticsTracker
    ) : this(
        movieRepository = movieRepository,
        searchHistoryRepository = searchHistoryRepository,
        filterAndSortSearchMoviesUseCase = filterAndSortSearchMoviesUseCase,
        languageRepository = languageRepository,
        networkManager = networkManager,
        analyticsTracker = analyticsTracker,
        coroutineScopeOverride = null
    )

    private val scope: CoroutineScope
        get() = coroutineScopeOverride ?: viewModelScope

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _rawSearchState = MutableStateFlow<SearchResultState>(SearchResultState.Idle)
    private val _activeFilter = MutableStateFlow(SearchMovieFilter.EMPTY)
    private val _filterRevision = MutableStateFlow(0)
    private val _genreNameById = MutableStateFlow(DEFAULT_TMDB_GENRES.associate { it.id to it.name })

    private var debounceJob: Job? = null
    private var searchJob: Job? = null
    private var lastCompletedQuery: String? = null
    private var hasLoadedGenres: Boolean = false
    private var genresFailedWithNetwork: Boolean = false

    val uiState: StateFlow<SearchUiState> = combine(
        combine(
            searchHistoryRepository.observeRecentSearches(),
            _rawSearchState,
            _activeFilter,
            _filterRevision,
            _genreNameById
        ) { recentSearches, rawState, filter, filterRevision, genreMap ->
            SearchCombinedInputs(recentSearches, rawState, filter, filterRevision, genreMap)
        },
        languageRepository.currentLanguage
    ) { inputs, appLanguage ->
        val displayLocale = Locale(appLanguage.code)
        val availableFilters = when (inputs.rawState) {
            is SearchResultState.Success -> filterAndSortSearchMoviesUseCase.extractAvailableFilters(
                movies = inputs.rawState.movies,
                genreNameById = inputs.genreMap,
                displayLocale = displayLocale
            )
            else -> AvailableSearchFilters.EMPTY
        }

        val filteredResultState = when (inputs.rawState) {
            is SearchResultState.Success -> SearchResultState.Success(
                filterAndSortSearchMoviesUseCase.applyFilterAndSort(inputs.rawState.movies, inputs.filter)
            )
            else -> inputs.rawState
        }

        val chips = buildActiveFilterChips(inputs.filter, availableFilters)
        val showFilter = inputs.rawState is SearchResultState.Success &&
            filteredResultState is SearchResultState.Success &&
            shouldShowFilterIcon(
                rawMovieCount = inputs.rawState.movies.size,
                displayedMovieCount = filteredResultState.movies.size,
                hasActiveFilter = !inputs.filter.isEmpty
            )

        SearchUiState(
            recentSearches = inputs.recentSearches,
            resultState = filteredResultState,
            activeFilter = inputs.filter,
            availableFilters = availableFilters,
            activeFilterChips = chips,
            showFilterIcon = showFilter,
            filterRevision = inputs.filterRevision
        )
    }.stateIn(
        scope = scope,
        started = SharingStarted.Eagerly,
        initialValue = SearchUiState()
    )

    init {
        loadGenres()
        scope.launch {
            networkManager.observeIsNetworkConnected()
                .networkReconnections()
                .collect {
                    if (!hasLoadedGenres && genresFailedWithNetwork) {
                        loadGenres()
                    }
                    val trimmed = _query.value.trim()
                    val currentError = _rawSearchState.value as? SearchResultState.Error
                    if (
                        trimmed.isNotEmpty() &&
                        lastCompletedQuery == null &&
                        currentError?.errorType == DataErrorType.NETWORK
                    ) {
                        debounceJob?.cancel()
                        executeSearch(trimmed, forceRefresh = true)
                    }
                }
        }
    }

    private fun loadGenres() {
        scope.launch {
            when (val result = movieRepository.getMovieGenres()) {
                is ResultData.Success -> {
                    hasLoadedGenres = true
                    genresFailedWithNetwork = false
                    if (result.data.isNotEmpty()) {
                        _genreNameById.value = _genreNameById.value + result.data.associate { it.id to it.name }
                    }
                }
                else -> {
                    genresFailedWithNetwork = result.toDataErrorType() == DataErrorType.NETWORK
                }
            }
        }
    }

    fun onQueryChange(newQuery: String) {
        _query.value = newQuery
        debounceJob?.cancel()

        val trimmed = newQuery.trim()
        if (trimmed.isEmpty()) {
            searchJob?.cancel()
            lastCompletedQuery = null
            _activeFilter.value = SearchMovieFilter.EMPTY
            _filterRevision.value = 0
            _rawSearchState.value = SearchResultState.Idle
            return
        }

        debounceJob = scope.launch {
            delay(SEARCH_DEBOUNCE_MS)
            executeSearch(trimmed, forceRefresh = false, fromRecent = false)
        }
    }

    fun onSearchSubmit() {
        val trimmed = _query.value.trim()
        if (trimmed.isEmpty()) return

        debounceJob?.cancel()
        scope.launch {
            searchHistoryRepository.saveQuery(trimmed)
        }
        executeSearch(trimmed, forceRefresh = false, fromRecent = false)
    }

    fun onRecentSearchClick(keyword: String) {
        val trimmed = keyword.trim()
        if (trimmed.isEmpty()) return

        debounceJob?.cancel()
        _query.value = trimmed
        scope.launch {
            searchHistoryRepository.saveQuery(trimmed)
        }
        executeSearch(trimmed, forceRefresh = true, fromRecent = true)
    }

    fun onRemoveRecentSearch(keyword: String) {
        scope.launch {
            searchHistoryRepository.removeQuery(keyword)
        }
    }

    fun onClearQuery() {
        onQueryChange("")
    }

    fun onMovieClick(movie: Movie) {
        analyticsTracker.track(
            AnalyticsEvent.MovieCardClick(
                movieId = movie.id,
                source = AnalyticsMovieSources.SEARCH_RESULT
            )
        )
        val trimmed = _query.value.trim()
        scope.launch {
            if (trimmed.isNotEmpty()) {
                searchHistoryRepository.saveQuery(trimmed)
            }
            searchHistoryRepository.saveSearchedMovie(
                SearchedMovie(
                    movieId = movie.id,
                    title = movie.title,
                    posterPath = movie.posterPath,
                    backdropPath = movie.backdropPath,
                    voteAverage = movie.voteAverage,
                    releaseDate = movie.releaseDate,
                    selectedAtMillis = System.currentTimeMillis()
                )
            )
        }
    }

    fun onRetry() {
        val trimmed = _query.value.trim()
        if (trimmed.isEmpty()) return
        debounceJob?.cancel()
        executeSearch(trimmed, forceRefresh = true, fromRecent = false)
    }

    fun onApplyFilter(filter: SearchMovieFilter) {
        if (filter == _activeFilter.value) return
        _activeFilter.value = filter
        _filterRevision.value += 1
        if (!filter.isEmpty) {
            analyticsTracker.track(
                AnalyticsEvent.SearchFilterApplied(
                    hasGenre = filter.genreIds.isNotEmpty(),
                    hasYear = filter.releaseYear != null,
                    hasLanguage = !filter.originalLanguage.isNullOrBlank(),
                    hasMinRating = filter.minVoteAverage != null,
                    sortBy = filter.sortBy?.name?.lowercase(Locale.ENGLISH) ?: "default"
                )
            )
        }
    }

    fun onRemoveFilterChip(chip: ActiveFilterChip) {
        val updated = removeFilterChip(_activeFilter.value, chip)
        if (updated == _activeFilter.value) return
        _activeFilter.value = updated
        _filterRevision.value += 1
    }

    private fun executeSearch(
        query: String,
        forceRefresh: Boolean,
        fromRecent: Boolean = false
    ) {
        if (!forceRefresh && query == lastCompletedQuery && _rawSearchState.value is SearchResultState.Success) {
            return
        }

        searchJob?.cancel()
        _activeFilter.value = SearchMovieFilter.EMPTY
        _filterRevision.value = 0
        _rawSearchState.value = SearchResultState.Loading

        searchJob = scope.launch {
            when (val result = movieRepository.searchMovie(query)) {
                is ResultData.Success -> {
                    lastCompletedQuery = query
                    _rawSearchState.value = SearchResultState.Success(result.data)
                    analyticsTracker.track(
                        AnalyticsEvent.SearchSubmitted(
                            query = query,
                            resultCount = result.data.size,
                            fromRecent = fromRecent
                        )
                    )
                }
                else -> {
                    lastCompletedQuery = null
                    _rawSearchState.value = SearchResultState.Error(
                        errorType = result.toDataErrorType() ?: DataErrorType.API,
                        errorCode = result.toErrorCode()
                    )
                }
            }
        }
    }

    private data class SearchCombinedInputs(
        val recentSearches: List<String>,
        val rawState: SearchResultState,
        val filter: SearchMovieFilter,
        val filterRevision: Int,
        val genreMap: Map<Int, String>
    )

    companion object {
        private const val SEARCH_DEBOUNCE_MS = 500L
    }
}