package com.av.movie.presentation.screen.videoPlayer

import com.av.movie.domain.model.WatchProgress
import com.av.movie.domain.repository.WatchProgressRepository
import com.av.movie.domain.usecase.PlaybackState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoPlayerViewModelTest {

    @Test
    fun initSession_whenTrackProgressEnabledAndMatchingVideoSaved_resumesFromSavedPosition() = runBlocking {
        val repository = FakeWatchProgressRepository(
            initial = WatchProgress(
                movieId = 550,
                videoId = "review_vid_1",
                movieTitle = "Fight Club",
                backdropPath = "/backdrop.jpg",
                positionSeconds = 135.5f,
                durationSeconds = 600f,
                lastWatchedAtMillis = 1_000L
            )
        )
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val viewModel = VideoPlayerViewModel(
                watchProgressRepository = repository,
                applicationScope = scope,
                coroutineScopeOverride = scope
            )

            viewModel.initSession(
                movieId = 550,
                videoId = "review_vid_1",
                movieTitle = "Fight Club",
                backdropPath = "/backdrop.jpg",
                routeStartSeconds = 0f,
                trackProgress = true
            )

            assertTrue(viewModel.uiState.value.isInitialPositionReady)
            assertEquals(135.5f, viewModel.uiState.value.initialStartSeconds, 0.001f)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun initSession_whenDifferentVideoIdSavedForSameMovie_startsAtZero() = runBlocking {
        val repository = FakeWatchProgressRepository(
            initial = WatchProgress(
                movieId = 550,
                videoId = "old_review_vid",
                movieTitle = "Fight Club",
                backdropPath = "/backdrop.jpg",
                positionSeconds = 135.5f,
                durationSeconds = 600f,
                lastWatchedAtMillis = 1_000L
            )
        )
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val viewModel = VideoPlayerViewModel(
                watchProgressRepository = repository,
                applicationScope = scope,
                coroutineScopeOverride = scope
            )

            viewModel.initSession(
                movieId = 550,
                videoId = "new_review_vid",
                movieTitle = "Fight Club",
                backdropPath = "/backdrop.jpg",
                routeStartSeconds = 0f,
                trackProgress = true
            )

            assertTrue(viewModel.uiState.value.isInitialPositionReady)
            assertEquals(0f, viewModel.uiState.value.initialStartSeconds, 0.001f)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun initSession_whenTrackProgressFalse_ignoresSavedProgressAndDoesNotPersist() = runBlocking {
        val existing = WatchProgress(
            movieId = 550,
            videoId = "review_vid_1",
            movieTitle = "Fight Club",
            backdropPath = "/backdrop.jpg",
            positionSeconds = 120f,
            durationSeconds = 600f,
            lastWatchedAtMillis = 1_000L
        )
        val repository = FakeWatchProgressRepository(initial = existing)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val viewModel = VideoPlayerViewModel(
                watchProgressRepository = repository,
                applicationScope = scope,
                coroutineScopeOverride = scope
            )

            viewModel.initSession(
                movieId = 550,
                videoId = "trailer_vid",
                movieTitle = "Fight Club",
                backdropPath = "/backdrop.jpg",
                routeStartSeconds = 0f,
                trackProgress = false
            )

            assertTrue(viewModel.uiState.value.isInitialPositionReady)
            assertEquals(0f, viewModel.uiState.value.initialStartSeconds, 0.001f)

            viewModel.onVideoDuration(150f)
            viewModel.onPlaybackStateChanged(PlaybackState.PLAYING)
            viewModel.onCurrentSecond(75f)
            viewModel.persistProgress()

            viewModel.onPlaybackStateChanged(PlaybackState.ENDED)
            viewModel.persistProgress()

            assertEquals(0, repository.saveCalls)
            assertEquals(0, repository.deleteCalls)
            assertEquals(existing, repository.getProgressByMovieId(550))
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun persistProgress_savesOnPauseOrExitAndDeletesOnEndedWithoutSavingReplay() = runBlocking {
        val repository = FakeWatchProgressRepository()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        var currentTime = 5_000L
        try {
            val viewModel = VideoPlayerViewModel(
                watchProgressRepository = repository,
                applicationScope = scope,
                coroutineScopeOverride = scope,
                clockMillis = { currentTime }
            )

            viewModel.initSession(
                movieId = 550,
                videoId = "review_vid_1",
                movieTitle = "Fight Club",
                backdropPath = "/backdrop.jpg",
                routeStartSeconds = 0f,
                trackProgress = true
            )

            viewModel.onVideoDuration(300f)
            viewModel.onPlaybackStateChanged(PlaybackState.PLAYING)
            viewModel.onCurrentSecond(85f)
            viewModel.persistProgress()

            assertEquals(1, repository.saveCalls)
            assertEquals(85f, repository.getProgressByMovieId(550)?.positionSeconds ?: 0f, 0.001f)

            // Video finishes -> deletes progress immediately
            currentTime = 6_000L
            viewModel.onCurrentSecond(300f)
            viewModel.onPlaybackStateChanged(PlaybackState.ENDED)

            assertEquals(1, repository.deleteCalls)
            assertNull(repository.getProgressByMovieId(550))

            // Replay / seek backward in the same session -> must NOT re-save
            viewModel.onPlaybackStateChanged(PlaybackState.PLAYING)
            viewModel.onCurrentSecond(25f)
            viewModel.persistProgress()

            assertEquals(1, repository.saveCalls)
            assertNull(repository.getProgressByMovieId(550))
        } finally {
            scope.cancel()
        }
    }

    private class FakeWatchProgressRepository(
        initial: WatchProgress? = null
    ) : WatchProgressRepository {
        private val items = MutableStateFlow(
            if (initial != null) mapOf(initial.movieId to initial) else emptyMap()
        )
        var saveCalls: Int = 0
            private set
        var deleteCalls: Int = 0
            private set

        override fun observeContinueWatching(limit: Int): Flow<List<WatchProgress>> =
            items.map { map ->
                map.values.sortedByDescending { it.lastWatchedAtMillis }.take(limit)
            }

        override fun observeProgressByMovieId(movieId: Int): Flow<WatchProgress?> =
            items.map { it[movieId] }

        override suspend fun getProgressByMovieId(movieId: Int): WatchProgress? =
            items.value[movieId]

        override suspend fun saveProgress(progress: WatchProgress) {
            saveCalls++
            items.value = items.value + (progress.movieId to progress)
        }

        override suspend fun deleteProgress(movieId: Int) {
            deleteCalls++
            items.value = items.value - movieId
        }
    }
}
