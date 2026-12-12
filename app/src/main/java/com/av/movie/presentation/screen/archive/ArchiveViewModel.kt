package com.av.movie.presentation.screen.archive

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.av.movie.domain.analytics.AnalyticsEvent
import com.av.movie.domain.analytics.AnalyticsTracker
import com.av.movie.domain.analytics.NoOpAnalyticsTracker
import com.av.movie.domain.model.AppLanguage
import com.av.movie.domain.model.SavedMovie
import com.av.movie.domain.model.WatchProgress
import com.av.movie.domain.repository.LanguageRepository
import com.av.movie.domain.repository.SavedMovieRepository
import com.av.movie.domain.repository.WatchProgressRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ArchiveViewModel internal constructor(
    watchProgressRepository: WatchProgressRepository,
    private val savedMovieRepository: SavedMovieRepository,
    languageRepository: LanguageRepository,
    private val analyticsTracker: AnalyticsTracker = NoOpAnalyticsTracker,
    private val coroutineScopeOverride: CoroutineScope? = null
) : ViewModel() {

    @Inject
    constructor(
        watchProgressRepository: WatchProgressRepository,
        savedMovieRepository: SavedMovieRepository,
        languageRepository: LanguageRepository,
        analyticsTracker: AnalyticsTracker
    ) : this(
        watchProgressRepository = watchProgressRepository,
        savedMovieRepository = savedMovieRepository,
        languageRepository = languageRepository,
        analyticsTracker = analyticsTracker,
        coroutineScopeOverride = null
    )

    private val scope: CoroutineScope
        get() = coroutineScopeOverride ?: viewModelScope

    val currentLanguage: StateFlow<AppLanguage> = languageRepository.currentLanguage

    val continueWatching: StateFlow<List<WatchProgress>> = watchProgressRepository
        .observeContinueWatching(WatchProgressRepository.MAX_CONTINUE_WATCHING_ITEMS)
        .stateIn(
            scope = scope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    val savedMovies: StateFlow<List<SavedMovie>> = savedMovieRepository
        .observeSavedMovies()
        .stateIn(
            scope = scope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    fun unsaveMovie(movieId: Int) {
        scope.launch {
            savedMovieRepository.unsaveMovie(movieId)
            analyticsTracker.track(
                AnalyticsEvent.MovieSaveToggled(
                    movieId = movieId,
                    isSaved = false,
                    source = "archive_sheet"
                )
            )
        }
    }
}