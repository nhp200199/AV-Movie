package com.av.movie.domain.usecase

import com.av.movie.domain.model.WatchProgress

enum class PlaybackState {
    UNSTARTED,
    ENDED,
    PLAYING,
    PAUSED,
    BUFFERING,
    VIDEO_CUED,
    UNKNOWN
}

sealed interface WatchProgressAction {
    data object None : WatchProgressAction
    data class Save(val progress: WatchProgress) : WatchProgressAction
    data class Delete(val movieId: Int) : WatchProgressAction
}

/**
 * Tracks a single video playback session and resolves whether progress should be saved or deleted.
 *
 * Once playback reaches [PlaybackState.ENDED], [hasCompletedInSession] remains sticky for the
 * remainder of the session so replaying or seeking backward does not persist a new checkpoint.
 */
class WatchProgressSessionTracker(
    private val movieId: Int,
    private val videoId: String,
    movieTitle: String,
    movieTitleEn: String = "",
    private val backdropPath: String,
    initialPositionSeconds: Float = 0f,
    private val trackProgress: Boolean
) {
    private var currentMovieTitle: String = movieTitle
    private var currentMovieTitleEn: String = movieTitleEn
    private var currentSecond: Float = initialPositionSeconds.coerceAtLeast(0f)
    private var durationSeconds: Float = 0f
    private var hasObservedPlayback: Boolean = false
    private var hasCompletedInSession: Boolean = false
    private var hasPersistedDelete: Boolean = false
    private var lastPersistedPosition: Float? = null
    private var lastPersistedDuration: Float? = null
    private var lastPersistedTitle: String? = null
    private var lastPersistedTitleEn: String? = null

    @Synchronized
    fun updateTitles(movieTitle: String? = null, movieTitleEn: String? = null) {
        if (!movieTitle.isNullOrBlank()) {
            currentMovieTitle = movieTitle
        }
        if (!movieTitleEn.isNullOrBlank()) {
            currentMovieTitleEn = movieTitleEn
        }
    }

    @Synchronized
    fun onVideoDuration(duration: Float) {
        if (duration > 0f) {
            durationSeconds = duration
        }
    }

    @Synchronized
    fun onCurrentSecond(second: Float) {
        if (second >= 0f) {
            currentSecond = second
            if (second > 0f) {
                hasObservedPlayback = true
            }
        }
    }

    @Synchronized
    fun onPlaybackStateChanged(state: PlaybackState) {
        when (state) {
            PlaybackState.ENDED -> {
                hasCompletedInSession = true
                hasObservedPlayback = true
            }

            PlaybackState.PLAYING -> {
                hasObservedPlayback = true
            }

            PlaybackState.UNSTARTED,
            PlaybackState.PAUSED,
            PlaybackState.BUFFERING,
            PlaybackState.VIDEO_CUED,
            PlaybackState.UNKNOWN -> Unit
        }
    }

    @Synchronized
    fun resolvePersistAction(nowMillis: Long): WatchProgressAction {
        if (!trackProgress || movieId <= 0 || videoId.isBlank()) {
            return WatchProgressAction.None
        }

        if (hasCompletedInSession) {
            if (hasPersistedDelete) {
                return WatchProgressAction.None
            }
            hasPersistedDelete = true
            return WatchProgressAction.Delete(movieId)
        }

        if (!hasObservedPlayback || durationSeconds <= 0f || currentSecond <= 0f) {
            return WatchProgressAction.None
        }

        val clampedPosition = currentSecond.coerceIn(0f, durationSeconds)
        if (
            lastPersistedPosition == clampedPosition &&
            lastPersistedDuration == durationSeconds &&
            lastPersistedTitle == currentMovieTitle &&
            lastPersistedTitleEn == currentMovieTitleEn
        ) {
            return WatchProgressAction.None
        }

        lastPersistedPosition = clampedPosition
        lastPersistedDuration = durationSeconds
        lastPersistedTitle = currentMovieTitle
        lastPersistedTitleEn = currentMovieTitleEn

        return WatchProgressAction.Save(
            WatchProgress(
                movieId = movieId,
                videoId = videoId,
                movieTitle = currentMovieTitle,
                movieTitleEn = currentMovieTitleEn,
                backdropPath = backdropPath,
                positionSeconds = clampedPosition,
                durationSeconds = durationSeconds,
                lastWatchedAtMillis = nowMillis
            )
        )
    }
}
