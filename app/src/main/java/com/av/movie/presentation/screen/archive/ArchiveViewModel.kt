package com.av.movie.presentation.screen.archive

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.av.movie.domain.model.AppLanguage
import com.av.movie.domain.model.WatchProgress
import com.av.movie.domain.repository.LanguageRepository
import com.av.movie.domain.repository.WatchProgressRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class ArchiveViewModel internal constructor(
    watchProgressRepository: WatchProgressRepository,
    languageRepository: LanguageRepository,
    private val coroutineScopeOverride: CoroutineScope? = null
) : ViewModel() {

    @Inject
    constructor(
        watchProgressRepository: WatchProgressRepository,
        languageRepository: LanguageRepository
    ) : this(
        watchProgressRepository = watchProgressRepository,
        languageRepository = languageRepository,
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
}
