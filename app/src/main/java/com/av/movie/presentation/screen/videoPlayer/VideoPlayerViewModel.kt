package com.av.movie.presentation.screen.videoPlayer

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.av.movie.data.model.ResultData
import com.av.movie.di.ApplicationScope
import com.av.movie.domain.analytics.AnalyticsEvent
import com.av.movie.domain.analytics.AnalyticsTracker
import com.av.movie.domain.analytics.NoOpAnalyticsTracker
import com.av.movie.domain.model.AppLanguage
import com.av.movie.domain.repository.LanguageRepository
import com.av.movie.domain.repository.MovieRepository
import com.av.movie.domain.repository.WatchProgressRepository
import com.av.movie.domain.usecase.PlaybackState
import com.av.movie.domain.usecase.WatchProgressAction
import com.av.movie.domain.usecase.WatchProgressSessionTracker
import com.av.movie.presentation.navigation.VideoFallbackSource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class VideoPlayerUiState(
    val isInitialPositionReady: Boolean = false,
    val initialStartSeconds: Float = 0f,
    val activeVideoId: String = "",
    val activeTitle: String = "",
    val activeSubtitle: String = "",
    val hasNextLink: Boolean = false,
    val linkRevision: Int = 0
)

@HiltViewModel
class VideoPlayerViewModel internal constructor(
    private val watchProgressRepository: WatchProgressRepository,
    private val movieRepository: MovieRepository,
    private val languageRepository: LanguageRepository,
    private val analyticsTracker: AnalyticsTracker = NoOpAnalyticsTracker,
    @ApplicationScope private val applicationScope: CoroutineScope,
    private val coroutineScopeOverride: CoroutineScope? = null,
    private val clockMillis: () -> Long = { System.currentTimeMillis() },
    private val monotonicClockMillis: () -> Long = { System.currentTimeMillis() }
) : ViewModel() {

    @Inject
    constructor(
        watchProgressRepository: WatchProgressRepository,
        movieRepository: MovieRepository,
        languageRepository: LanguageRepository,
        analyticsTracker: AnalyticsTracker,
        @ApplicationScope applicationScope: CoroutineScope
    ) : this(
        watchProgressRepository = watchProgressRepository,
        movieRepository = movieRepository,
        languageRepository = languageRepository,
        analyticsTracker = analyticsTracker,
        applicationScope = applicationScope,
        coroutineScopeOverride = null,
        monotonicClockMillis = { SystemClock.elapsedRealtime() }
    )

    private val scope: CoroutineScope
        get() = coroutineScopeOverride ?: viewModelScope

    private val _uiState = MutableStateFlow(VideoPlayerUiState())
    val uiState: StateFlow<VideoPlayerUiState> = _uiState.asStateFlow()

    private var tracker: WatchProgressSessionTracker? = null
    private var initializedSessionKey: SessionKey? = null
    private var currentContentType: String = "trailer"
    private var currentEntrySource: String = "movie_detail"
    private var currentMovieId: Int = -1
    private var currentVideoId: String = ""
    private var currentTitle: String = ""
    private var currentSubtitle: String = ""
    private var currentMovieTitleVi: String = ""
    private var currentMovieTitleEn: String = ""
    private var currentBackdropPath: String = ""
    private var currentTrackProgress: Boolean = false
    private val triedVideoIds = LinkedHashSet<String>()
    private val fallbackQueue = ArrayDeque<VideoFallbackSource>()

    fun initSession(
        movieId: Int,
        videoId: String,
        title: String = "",
        subtitle: String = "",
        movieTitle: String,
        movieTitleEn: String = "",
        backdropPath: String,
        routeStartSeconds: Float,
        trackProgress: Boolean,
        entrySource: String = "movie_detail",
        fallbackSources: List<VideoFallbackSource> = emptyList()
    ) {
        val sessionKey = SessionKey(
            movieId = movieId,
            videoId = videoId,
            trackProgress = trackProgress,
            entrySource = entrySource
        )
        if (initializedSessionKey == sessionKey) return
        initializedSessionKey = sessionKey

        currentMovieId = movieId
        currentVideoId = videoId
        currentTitle = title
        currentSubtitle = subtitle
        currentBackdropPath = backdropPath
        currentTrackProgress = trackProgress
        currentContentType = if (trackProgress) "review" else "trailer"
        currentEntrySource = entrySource

        triedVideoIds.clear()
        if (videoId.isNotBlank()) {
            triedVideoIds += videoId
        }
        fallbackQueue.clear()
        enqueueFallbackSources(fallbackSources)

        if (videoId.isBlank()) {
            tracker = null
            _uiState.value = VideoPlayerUiState(
                isInitialPositionReady = true,
                initialStartSeconds = 0f,
                activeVideoId = videoId,
                activeTitle = title,
                activeSubtitle = subtitle,
                hasNextLink = hasUntriedFallbackLink()
            )
            return
        }

        if (!trackProgress) {
            val resolvedStart = routeStartSeconds.coerceAtLeast(0f)
            currentMovieTitleVi = movieTitle
            currentMovieTitleEn = movieTitleEn
            tracker = WatchProgressSessionTracker(
                movieId = movieId,
                videoId = videoId,
                movieTitle = movieTitle,
                movieTitleEn = movieTitleEn,
                backdropPath = backdropPath,
                initialPositionSeconds = resolvedStart,
                trackProgress = false,
                monotonicClockMillis = monotonicClockMillis
            )
            _uiState.value = VideoPlayerUiState(
                isInitialPositionReady = true,
                initialStartSeconds = resolvedStart,
                activeVideoId = videoId,
                activeTitle = title,
                activeSubtitle = subtitle,
                hasNextLink = hasUntriedFallbackLink()
            )
            analyticsTracker.track(
                AnalyticsEvent.VideoPlayStarted(
                    movieId = movieId,
                    videoId = videoId,
                    contentType = currentContentType,
                    entrySource = entrySource,
                    isResume = false
                )
            )
            return
        }

        if (movieId <= 0) {
            tracker = null
            _uiState.value = VideoPlayerUiState(
                isInitialPositionReady = true,
                initialStartSeconds = 0f,
                activeVideoId = videoId,
                activeTitle = title,
                activeSubtitle = subtitle,
                hasNextLink = hasUntriedFallbackLink()
            )
            return
        }

        _uiState.value = VideoPlayerUiState(
            isInitialPositionReady = false,
            initialStartSeconds = 0f,
            activeVideoId = videoId,
            activeTitle = title,
            activeSubtitle = subtitle,
            hasNextLink = hasUntriedFallbackLink()
        )
        scope.launch {
            val saved = watchProgressRepository.getProgressByMovieId(movieId)
            val isResume = saved != null && saved.videoId == videoId && saved.positionSeconds > 0f
            val resolvedStartSeconds = when {
                isResume -> resolveResumeStartSeconds(saved!!.positionSeconds)
                routeStartSeconds > 0f -> resolveResumeStartSeconds(routeStartSeconds)
                else -> 0f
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
            currentMovieTitleVi = initialViTitle
            currentMovieTitleEn = initialEnTitle

            val sessionTracker = WatchProgressSessionTracker(
                movieId = movieId,
                videoId = videoId,
                movieTitle = initialViTitle,
                movieTitleEn = initialEnTitle,
                backdropPath = backdropPath,
                initialPositionSeconds = resolvedStartSeconds,
                trackProgress = true,
                monotonicClockMillis = monotonicClockMillis
            )
            tracker = sessionTracker
            _uiState.value = _uiState.value.copy(
                isInitialPositionReady = true,
                initialStartSeconds = resolvedStartSeconds,
                activeVideoId = videoId,
                activeTitle = title,
                activeSubtitle = subtitle,
                hasNextLink = hasUntriedFallbackLink()
            )
            analyticsTracker.track(
                AnalyticsEvent.VideoPlayStarted(
                    movieId = movieId,
                    videoId = videoId,
                    contentType = currentContentType,
                    entrySource = entrySource,
                    isResume = isResume
                )
            )


            // Resolve missing bilingual titles in the background without blocking playback start.
            if (initialEnTitle.isBlank()) {
                val fetchedEn = fetchLocalizedTitle(movieId, AppLanguage.ENGLISH.code)
                if (!fetchedEn.isNullOrBlank()) {
                    currentMovieTitleEn = fetchedEn
                    sessionTracker.updateTitles(movieTitleEn = fetchedEn)
                }
            }
            if (initialViTitle.isBlank()) {
                val fetchedVi = fetchLocalizedTitle(movieId, AppLanguage.VIETNAMESE.code)
                if (!fetchedVi.isNullOrBlank()) {
                    currentMovieTitleVi = fetchedVi
                    sessionTracker.updateTitles(movieTitle = fetchedVi)
                }
            }
        }
    }

    fun onTryAnotherLink() {
        var nextSource: VideoFallbackSource? = null
        while (fallbackQueue.isNotEmpty()) {
            val candidate = fallbackQueue.removeFirst()
            if (candidate.videoId.isNotBlank() && candidate.videoId !in triedVideoIds) {
                nextSource = candidate
                break
            }
        }

        if (nextSource == null) {
            _uiState.value = _uiState.value.copy(hasNextLink = false)
            return
        }

        tracker?.consumeWatchSessionSummary()?.let { summary ->
            analyticsTracker.track(
                AnalyticsEvent.VideoWatchSession(
                    movieId = summary.movieId,
                    videoId = summary.videoId,
                    contentType = currentContentType,
                    watchedSeconds = summary.watchedSeconds,
                    durationSeconds = summary.durationSeconds,
                    isCompleted = summary.isCompleted
                )
            )
        }

        triedVideoIds += nextSource.videoId
        currentVideoId = nextSource.videoId
        currentTitle = nextSource.title
        currentSubtitle = nextSource.subtitle

        tracker = if (nextSource.videoId.isNotBlank() && (!currentTrackProgress || currentMovieId > 0)) {
            WatchProgressSessionTracker(
                movieId = currentMovieId,
                videoId = nextSource.videoId,
                movieTitle = currentMovieTitleVi,
                movieTitleEn = currentMovieTitleEn,
                backdropPath = currentBackdropPath,
                initialPositionSeconds = 0f,
                trackProgress = currentTrackProgress,
                monotonicClockMillis = monotonicClockMillis
            )
        } else {
            null
        }

        _uiState.value = _uiState.value.copy(
            isInitialPositionReady = true,
            initialStartSeconds = 0f,
            activeVideoId = nextSource.videoId,
            activeTitle = nextSource.title,
            activeSubtitle = nextSource.subtitle,
            hasNextLink = hasUntriedFallbackLink(),
            linkRevision = _uiState.value.linkRevision + 1
        )

        analyticsTracker.track(
            AnalyticsEvent.VideoPlayStarted(
                movieId = currentMovieId,
                videoId = nextSource.videoId,
                contentType = currentContentType,
                entrySource = currentEntrySource,
                isResume = false
            )
        )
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

    fun onPlayerError(errorCode: String) {
        tracker?.onPauseOrStop()
        analyticsTracker.track(
            AnalyticsEvent.VideoPlayError(
                movieId = currentMovieId,
                videoId = currentVideoId,
                errorCode = errorCode
            )
        )
    }

    fun persistProgress() {
        val currentTracker = tracker ?: return
        currentTracker.consumeWatchSessionSummary()?.let { summary ->
            analyticsTracker.track(
                AnalyticsEvent.VideoWatchSession(
                    movieId = summary.movieId,
                    videoId = summary.videoId,
                    contentType = currentContentType,
                    watchedSeconds = summary.watchedSeconds,
                    durationSeconds = summary.durationSeconds,
                    isCompleted = summary.isCompleted
                )
            )
        }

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

    private fun enqueueFallbackSources(sources: List<VideoFallbackSource>) {
        val existingIds = fallbackQueue.mapTo(HashSet()) { it.videoId }
        for (source in sources) {
            if (source.videoId.isNotBlank() &&
                source.videoId !in triedVideoIds &&
                existingIds.add(source.videoId)
            ) {
                fallbackQueue.addLast(source)
            }
        }
    }

    private fun hasUntriedFallbackLink(): Boolean =
        fallbackQueue.any { it.videoId.isNotBlank() && it.videoId !in triedVideoIds }

    private suspend fun fetchLocalizedTitle(movieId: Int, languageCode: String): String? {
        return when (val result = movieRepository.getMovieDetail(movieId, languageCode)) {
            is ResultData.Success -> result.data.title.takeIf { it.isNotBlank() }
            else -> null
        }
    }

    private data class SessionKey(
        val movieId: Int,
        val videoId: String,
        val trackProgress: Boolean,
        val entrySource: String
    )
}

internal const val CONTINUE_WATCHING_REWIND_SECONDS = 10f

internal fun resolveResumeStartSeconds(savedPositionSeconds: Float): Float =
    (savedPositionSeconds - CONTINUE_WATCHING_REWIND_SECONDS).coerceAtLeast(0f)