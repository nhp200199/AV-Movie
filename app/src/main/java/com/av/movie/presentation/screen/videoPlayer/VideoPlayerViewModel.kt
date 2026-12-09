package com.av.movie.presentation.screen.videoPlayer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.av.movie.di.ApplicationScope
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
    @ApplicationScope private val applicationScope: CoroutineScope,
    private val coroutineScopeOverride: CoroutineScope? = null,
    private val clockMillis: () -> Long = { System.currentTimeMillis() }
) : ViewModel() {

    @Inject
    constructor(
        watchProgressRepository: WatchProgressRepository,
        @ApplicationScope applicationScope: CoroutineScope
    ) : this(
        watchProgressRepository = watchProgressRepository,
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

            tracker = WatchProgressSessionTracker(
                movieId = movieId,
                videoId = videoId,
                movieTitle = movieTitle,
                backdropPath = backdropPath,
                initialPositionSeconds = resolvedStartSeconds,
                trackProgress = true
            )
            _uiState.value = VideoPlayerUiState(
                isInitialPositionReady = true,
                initialStartSeconds = resolvedStartSeconds
            )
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
                    watchProgressRepository.saveProgress(action.progress)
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

    private data class SessionKey(
        val movieId: Int,
        val videoId: String,
        val trackProgress: Boolean
    )
}
