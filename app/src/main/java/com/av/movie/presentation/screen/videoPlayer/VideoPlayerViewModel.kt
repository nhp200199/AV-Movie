package com.av.movie.presentation.screen.videoPlayer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.av.movie.data.model.ResultData
import com.av.movie.di.ApplicationScope
import com.av.movie.domain.model.AppLanguage
import com.av.movie.domain.repository.LanguageRepository
import com.av.movie.domain.repository.MovieRepository
import com.av.movie.domain.repository.WatchProgressRepository
import com.av.movie.domain.usecase.PlaybackState
import com.av.movie.domain.usecase.WatchProgressAction
import com.av.movie.domain.usecase.WatchProgressSessionTracker
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class VideoPlayerUiState(
    val isInitialPositionReady: Boolean = false,
    val initialStartSeconds: Float = 0f
)

@HiltViewModel
class VideoPlayerViewModel internal constructor(
    private val watchProgressRepository: WatchProgressRepository,
    private val movieRepository: MovieRepository,
    private val languageRepository: LanguageRepository,
    @ApplicationScope private val applicationScope: CoroutineScope,
    private val coroutineScopeOverride: CoroutineScope? = null,
    private val clockMillis: () -> Long = { System.currentTimeMillis() }
) : ViewModel() {

    @Inject
    constructor(
        watchProgressRepository: WatchProgressRepository,
        movieRepository: MovieRepository,
        languageRepository: LanguageRepository,
        @ApplicationScope applicationScope: CoroutineScope
    ) : this(
        watchProgressRepository = watchProgressRepository,
        movieRepository = movieRepository,
        languageRepository = languageRepository,
        applicationScope = applicationScope,
        coroutineScopeOverride = null
    )

    private val scope: CoroutineScope
        get() = coroutineScopeOverride ?: viewModelScope

    private val _uiState = MutableStateFlow(VideoPlayerUiState())
    val uiState: StateFlow<VideoPlayerUiState> = _uiState.asStateFlow()

    private var tracker: WatchProgressSessionTracker? = null
    private var initializedSessionKey: SessionKey? = null

    fun initSession(
        movieId: Int,
        videoId: String,
        movieTitle: String,
        movieTitleEn: String = "",
        backdropPath: String,
        routeStartSeconds: Float,
        trackProgress: Boolean
    ) {
        val sessionKey = SessionKey(movieId = movieId, videoId = videoId, trackProgress = trackProgress)
        if (initializedSessionKey == sessionKey) return
        initializedSessionKey = sessionKey

        if (!trackProgress || movieId <= 0 || videoId.isBlank()) {
            tracker = null
            _uiState.value = VideoPlayerUiState(
                isInitialPositionReady = true,
                initialStartSeconds = 0f
            )
            return
        }

        _uiState.value = VideoPlayerUiState(isInitialPositionReady = false, initialStartSeconds = 0f)
        scope.launch {
            val saved = watchProgressRepository.getProgressByMovieId(movieId)
            val resolvedStartSeconds = if (
                saved != null &&
                saved.videoId == videoId &&
                saved.positionSeconds > 0f
            ) {
                saved.positionSeconds
            } else {
                routeStartSeconds.coerceAtLeast(0f)
            }

            val currentLang = languageRepository.currentLanguage.value
            val initialViTitle = if (currentLang == AppLanguage.VIETNAMESE) {
                movieTitle.ifBlank { saved?.movieTitle.orEmpty() }
            } else {
                saved?.movieTitle.orEmpty()
            }
            val initialEnTitle = if (currentLang == AppLanguage.ENGLISH) {
                movieTitleEn.ifBlank { movieTitle }.ifBlank { saved?.movieTitleEn.orEmpty() }
            } else {
                movieTitleEn.ifBlank { saved?.movieTitleEn.orEmpty() }
            }

            val sessionTracker = WatchProgressSessionTracker(
                movieId = movieId,
                videoId = videoId,
                movieTitle = initialViTitle,
                movieTitleEn = initialEnTitle,
                backdropPath = backdropPath,
                initialPositionSeconds = resolvedStartSeconds,
                trackProgress = true
            )
            tracker = sessionTracker
            _uiState.value = VideoPlayerUiState(
                isInitialPositionReady = true,
                initialStartSeconds = resolvedStartSeconds
            )

            // Resolve missing bilingual titles in the background without blocking playback start.
            if (initialEnTitle.isBlank()) {
                val fetchedEn = fetchLocalizedTitle(movieId, AppLanguage.ENGLISH.code)
                if (!fetchedEn.isNullOrBlank()) {
                    sessionTracker.updateTitles(movieTitleEn = fetchedEn)
                }
            }
            if (initialViTitle.isBlank()) {
                val fetchedVi = fetchLocalizedTitle(movieId, AppLanguage.VIETNAMESE.code)
                if (!fetchedVi.isNullOrBlank()) {
                    sessionTracker.updateTitles(movieTitle = fetchedVi)
                }
            }
        }
    }

    fun onVideoDuration(duration: Float) {
        tracker?.onVideoDuration(duration)
    }

    fun onCurrentSecond(second: Float) {
        tracker?.onCurrentSecond(second)
    }

    fun onPlaybackStateChanged(state: PlaybackState) {
        tracker?.onPlaybackStateChanged(state)
        if (state == PlaybackState.ENDED) {
            persistProgress()
        }
    }

    fun persistProgress() {
        val currentTracker = tracker ?: return
        when (val action = currentTracker.resolvePersistAction(clockMillis())) {
            is WatchProgressAction.Save -> {
                applicationScope.launch {
                    var progressToSave = action.progress
                    if (progressToSave.movieTitleEn.isBlank()) {
                        val fetchedEn = fetchLocalizedTitle(
                            progressToSave.movieId,
                            AppLanguage.ENGLISH.code
                        )
                        if (!fetchedEn.isNullOrBlank()) {
                            progressToSave = progressToSave.copy(movieTitleEn = fetchedEn)
                            currentTracker.updateTitles(movieTitleEn = fetchedEn)
                        }
                    }
                    if (progressToSave.movieTitle.isBlank()) {
                        val fetchedVi = fetchLocalizedTitle(
                            progressToSave.movieId,
                            AppLanguage.VIETNAMESE.code
                        )
                        val resolvedVi = fetchedVi?.takeIf { it.isNotBlank() }
                            ?: progressToSave.movieTitleEn
                        progressToSave = progressToSave.copy(movieTitle = resolvedVi)
                        if (!fetchedVi.isNullOrBlank()) {
                            currentTracker.updateTitles(movieTitle = fetchedVi)
                        }
                    }
                    watchProgressRepository.saveProgress(progressToSave)
                }
            }

            is WatchProgressAction.Delete -> {
                applicationScope.launch {
                    watchProgressRepository.deleteProgress(action.movieId)
                }
            }

            WatchProgressAction.None -> Unit
        }
    }

    override fun onCleared() {
        super.onCleared()
        persistProgress()
    }

    private suspend fun fetchLocalizedTitle(movieId: Int, languageCode: String): String? {
        return when (val result = movieRepository.getMovieDetail(movieId, languageCode)) {
            is ResultData.Success -> result.data.title.takeIf { it.isNotBlank() }
            else -> null
        }
    }

    private data class SessionKey(
        val movieId: Int,
        val videoId: String,
        val trackProgress: Boolean
    )
}
