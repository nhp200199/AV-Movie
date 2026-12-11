package com.av.movie.presentation.screen.explore

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.av.movie.domain.model.Movie
import com.av.movie.domain.repository.SearchHistoryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

sealed interface ExploreUiState {
    data object Hidden : ExploreUiState
    data object Loading : ExploreUiState
    data class Content(val movies: List<Movie>) : ExploreUiState
}

@HiltViewModel
class ExploreViewModel internal constructor(
    searchHistoryRepository: SearchHistoryRepository,
    private val coroutineScopeOverride: CoroutineScope? = null
) : ViewModel() {

    @Inject
    constructor(
        searchHistoryRepository: SearchHistoryRepository
    ) : this(
        searchHistoryRepository = searchHistoryRepository,
        coroutineScopeOverride = null
    )

    private val scope: CoroutineScope
        get() = coroutineScopeOverride ?: viewModelScope

    val uiState: StateFlow<ExploreUiState> = searchHistoryRepository
        .observeSearchedMovies()
        .map { searchedMovies ->
            if (searchedMovies.isEmpty()) {
                ExploreUiState.Hidden
            } else {
                ExploreUiState.Content(searchedMovies.map { it.toMovie() })
            }
        }
        .stateIn(
            scope = scope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = ExploreUiState.Hidden
        )
}