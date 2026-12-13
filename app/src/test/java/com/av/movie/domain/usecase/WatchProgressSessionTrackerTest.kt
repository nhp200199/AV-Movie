package com.av.movie.domain.usecase

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WatchProgressSessionTrackerTest {

    @Test
    fun resolvePersistAction_whenTrackProgressIsFalse_alwaysReturnsNone() {
        val tracker = createTracker(trackProgress = false)
        tracker.onVideoDuration(300f)
        tracker.onPlaybackStateChanged(PlaybackState.PLAYING)
        tracker.onCurrentSecond(45f)

        assertEquals(WatchProgressAction.None, tracker.resolvePersistAction(nowMillis = 1_000L))

        tracker.onPlaybackStateChanged(PlaybackState.ENDED)
        assertEquals(WatchProgressAction.None, tracker.resolvePersistAction(nowMillis = 2_000L))
    }

    @Test
    fun resolvePersistAction_whenDurationOrCurrentSecondNotPositive_returnsNone() {
        val noDuration = createTracker(trackProgress = true)
        noDuration.onPlaybackStateChanged(PlaybackState.PLAYING)
        noDuration.onCurrentSecond(15f)
        assertEquals(WatchProgressAction.None, noDuration.resolvePersistAction(nowMillis = 1_000L))

        val zeroPosition = createTracker(trackProgress = true)
        zeroPosition.onVideoDuration(200f)
        zeroPosition.onPlaybackStateChanged(PlaybackState.PLAYING)
        zeroPosition.onCurrentSecond(0f)
        assertEquals(WatchProgressAction.None, zeroPosition.resolvePersistAction(nowMillis = 1_000L))

        val neverPlayed = createTracker(trackProgress = true)
        neverPlayed.onVideoDuration(200f)
        neverPlayed.onPlaybackStateChanged(PlaybackState.BUFFERING)
        neverPlayed.onCurrentSecond(30f)
        assertEquals(WatchProgressAction.None, neverPlayed.resolvePersistAction(nowMillis = 1_000L))
    }

    @Test
    fun resolvePersistAction_whenReviewPlayingWithValidProgress_returnsSaveAndDeduplicatesRepeatedCalls() {
        val tracker = createTracker(trackProgress = true)
        tracker.onVideoDuration(240f)
        tracker.onPlaybackStateChanged(PlaybackState.PLAYING)
        tracker.onCurrentSecond(60f)

        val firstAction = tracker.resolvePersistAction(nowMillis = 5_000L)
        assertTrue(firstAction is WatchProgressAction.Save)
        val saved = (firstAction as WatchProgressAction.Save).progress
        assertEquals(101, saved.movieId)
        assertEquals("vid_101", saved.videoId)
        assertEquals("Gladiator II", saved.movieTitle)
        assertEquals("Gladiator II EN", saved.movieTitleEn)
        assertEquals("/backdrop.jpg", saved.backdropPath)
        assertEquals(60f, saved.positionSeconds, 0.001f)
        assertEquals(240f, saved.durationSeconds, 0.001f)
        assertEquals(5_000L, saved.lastWatchedAtMillis)

        // Repeated call without new playback progress (e.g. ON_STOP followed by onDispose) is deduplicated
        assertEquals(WatchProgressAction.None, tracker.resolvePersistAction(nowMillis = 5_100L))

        // Advancing playback emits a new Save
        tracker.onCurrentSecond(95f)
        val secondAction = tracker.resolvePersistAction(nowMillis = 6_000L)
        assertTrue(secondAction is WatchProgressAction.Save)
        assertEquals(95f, (secondAction as WatchProgressAction.Save).progress.positionSeconds, 0.001f)
    }

    @Test
    fun resolvePersistAction_whenEnded_returnsDeleteOnce() {
        val tracker = createTracker(trackProgress = true)
        tracker.onVideoDuration(180f)
        tracker.onPlaybackStateChanged(PlaybackState.PLAYING)
        tracker.onCurrentSecond(180f)
        tracker.onPlaybackStateChanged(PlaybackState.ENDED)

        assertEquals(
            WatchProgressAction.Delete(movieId = 101),
            tracker.resolvePersistAction(nowMillis = 7_000L)
        )
        assertEquals(
            WatchProgressAction.None,
            tracker.resolvePersistAction(nowMillis = 7_500L)
        )
    }

    @Test
    fun resolvePersistAction_whenReplayedAfterEndedInSameSession_doesNotSaveNewProgress() {
        val tracker = createTracker(trackProgress = true)
        tracker.onVideoDuration(180f)
        tracker.onPlaybackStateChanged(PlaybackState.PLAYING)
        tracker.onCurrentSecond(180f)
        tracker.onPlaybackStateChanged(PlaybackState.ENDED)

        // User replays from beginning in the same player session before leaving
        tracker.onPlaybackStateChanged(PlaybackState.PLAYING)
        tracker.onCurrentSecond(12f)
        tracker.onPlaybackStateChanged(PlaybackState.PAUSED)

        // First persist deletes (or if already deleted, returns None) — never returns Save
        val actionOnExit = tracker.resolvePersistAction(nowMillis = 8_000L)
        assertEquals(WatchProgressAction.Delete(movieId = 101), actionOnExit)
        assertEquals(WatchProgressAction.None, tracker.resolvePersistAction(nowMillis = 8_500L))
    }

    @Test
    fun resolvePersistAction_whenSeekedBackwardAfterEndedAndAlreadyDeleted_staysNoneAndNeverSaves() {
        val tracker = createTracker(trackProgress = true)
        tracker.onVideoDuration(180f)
        tracker.onPlaybackStateChanged(PlaybackState.PLAYING)
        tracker.onCurrentSecond(180f)
        tracker.onPlaybackStateChanged(PlaybackState.ENDED)

        // Persisted delete immediately on ENDED
        assertEquals(
            WatchProgressAction.Delete(movieId = 101),
            tracker.resolvePersistAction(nowMillis = 9_000L)
        )

        // User seeks backward in the same session
        tracker.onCurrentSecond(45f)
        tracker.onPlaybackStateChanged(PlaybackState.PLAYING)
        tracker.onCurrentSecond(50f)

        assertEquals(WatchProgressAction.None, tracker.resolvePersistAction(nowMillis = 10_000L))
    }

    @Test
    fun resolvePersistAction_whenInvalidMovieOrVideoId_returnsNone() {
        val invalidMovie = WatchProgressSessionTracker(
            movieId = -1,
            videoId = "vid_101",
            movieTitle = "Title",
            backdropPath = "/b.jpg",
            trackProgress = true
        )
        invalidMovie.onVideoDuration(100f)
        invalidMovie.onPlaybackStateChanged(PlaybackState.PLAYING)
        invalidMovie.onCurrentSecond(20f)
        assertEquals(WatchProgressAction.None, invalidMovie.resolvePersistAction(nowMillis = 1_000L))

        val blankVideo = WatchProgressSessionTracker(
            movieId = 101,
            videoId = "   ",
            movieTitle = "Title",
            backdropPath = "/b.jpg",
            trackProgress = true
        )
        blankVideo.onVideoDuration(100f)
        blankVideo.onPlaybackStateChanged(PlaybackState.PLAYING)
        blankVideo.onCurrentSecond(20f)
        assertEquals(WatchProgressAction.None, blankVideo.resolvePersistAction(nowMillis = 1_000L))
    }

    @Test
    fun watchSessionSummary_countsOnlyActualPlayingSecondsIgnoringPauseBufferingAndSeeks() {
        var clockMs = 1_000L
        val tracker = WatchProgressSessionTracker(
            movieId = 101,
            videoId = "vid_101",
            movieTitle = "Title",
            backdropPath = "/b.jpg",
            trackProgress = true,
            monotonicClockMillis = { clockMs }
        )

        tracker.onVideoDuration(120f)
        tracker.onPlaybackStateChanged(PlaybackState.BUFFERING)
        clockMs += 5_000L // buffering does not count

        tracker.onPlaybackStateChanged(PlaybackState.PLAYING)
        clockMs += 8_000L // +8s playing
        tracker.onCurrentSecond(90f) // user seeks forward — must not inflate watchedSeconds

        tracker.onPlaybackStateChanged(PlaybackState.PAUSED)
        clockMs += 10_000L // paused does not count

        tracker.onPlaybackStateChanged(PlaybackState.PLAYING)
        clockMs += 4_000L // +4s playing (total = 12s)
        tracker.onPauseOrStop()

        val summary = tracker.consumeWatchSessionSummary()
        assertNotNull(summary)
        assertEquals(12L, summary!!.watchedSeconds)
        assertEquals(120L, summary.durationSeconds)
        assertFalse(summary.isCompleted)

        // Repeated consume without new playback returns null
        assertNull(tracker.consumeWatchSessionSummary())
    }

    @Test
    fun watchSessionSummary_isCompletedStrictlyFollowsEndedNotPercentageThreshold() {
        var clockMs = 0L
        val notEndedTracker = WatchProgressSessionTracker(
            movieId = 101,
            videoId = "vid_101",
            movieTitle = "Title",
            backdropPath = "/b.jpg",
            trackProgress = false, // trailers still emit watch session metrics
            monotonicClockMillis = { clockMs }
        )
        notEndedTracker.onVideoDuration(100f)
        notEndedTracker.onPlaybackStateChanged(PlaybackState.PLAYING)
        notEndedTracker.onCurrentSecond(99.5f)
        clockMs += 3_000L
        notEndedTracker.onPauseOrStop()

        val notEnded = notEndedTracker.consumeWatchSessionSummary()
        assertNotNull(notEnded)
        assertEquals(3L, notEnded!!.watchedSeconds)
        assertFalse(notEnded.isCompleted)

        // Seeking near end and reaching PlaybackState.ENDED marks isCompleted = true
        val endedTracker = WatchProgressSessionTracker(
            movieId = 101,
            videoId = "vid_101",
            movieTitle = "Title",
            backdropPath = "/b.jpg",
            trackProgress = true,
            monotonicClockMillis = { clockMs }
        )
        endedTracker.onVideoDuration(100f)
        endedTracker.onPlaybackStateChanged(PlaybackState.PLAYING)
        endedTracker.onCurrentSecond(98f)
        clockMs += 2_000L
        endedTracker.onPlaybackStateChanged(PlaybackState.ENDED)

        val ended = endedTracker.consumeWatchSessionSummary()
        assertNotNull(ended)
        assertEquals(2L, ended!!.watchedSeconds)
        assertTrue(ended.isCompleted)
    }

    private fun createTracker(trackProgress: Boolean) = WatchProgressSessionTracker(
        movieId = 101,
        videoId = "vid_101",
        movieTitle = "Gladiator II",
        movieTitleEn = "Gladiator II EN",
        backdropPath = "/backdrop.jpg",
        trackProgress = trackProgress
    )
}