package com.av.movie.presentation.screen.archive

import com.av.movie.domain.analytics.AnalyticsEvent
import com.av.movie.domain.analytics.AnalyticsTracker
import com.av.movie.domain.model.AppLanguage
import com.av.movie.domain.model.SavedMovie
import com.av.movie.domain.model.WatchProgress
import com.av.movie.domain.repository.LanguageRepository
import com.av.movie.domain.repository.SavedMovieRepository
import com.av.movie.domain.repository.WatchProgressRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ArchiveViewModelTest {

    @Test
    fun continueWatching_emitsEmptyThenUpdatesReordersAndDeletes() = runBlocking {
        val repository = FakeWatchProgressRepository()
        val languageRepository = FakeLanguageRepository(AppLanguage.VIETNAMESE)
        val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val viewModel = ArchiveViewModel(
                watchProgressRepository = repository,
                savedMovieRepository = FakeSavedMovieRepository(),
                languageRepository = languageRepository,
                coroutineScopeOverride = testScope
            )

            // Start active collection so WhileSubscribed activates
            val collectorJob = testScope.launch {
                viewModel.continueWatching.collect {}
            }

            assertTrue(viewModel.continueWatching.value.isEmpty())
            assertEquals(AppLanguage.VIETNAMESE, viewModel.currentLanguage.value)

            // Save A (3000), B (2000), C (1000)
            repository.saveProgress(progress(movieId = 1, title = "Phim A", titleEn = "Movie A", lastWatchedAtMillis = 3_000L))
            repository.saveProgress(progress(movieId = 2, title = "Phim B", titleEn = "Movie B", lastWatchedAtMillis = 2_000L))
            repository.saveProgress(progress(movieId = 3, title = "Phim C", titleEn = "Movie C", lastWatchedAtMillis = 1_000L))

            val initialList = viewModel.continueWatching.first { it.size == 3 }
            assertEquals(listOf(1, 2, 3), initialList.map { it.movieId })
            assertEquals("Phim A", initialList.first().titleFor(viewModel.currentLanguage.value))

            // Switch language to English -> display title changes immediately
            languageRepository.setLanguage(AppLanguage.ENGLISH)
            assertEquals(AppLanguage.ENGLISH, viewModel.currentLanguage.value)
            assertEquals("Movie A", initialList.first().titleFor(viewModel.currentLanguage.value))

            // Re-watch B -> moves to front (B -> A -> C)
            repository.saveProgress(
                progress(
                    movieId = 2,
                    title = "Phim B",
                    titleEn = "Movie B",
                    positionSeconds = 110f,
                    lastWatchedAtMillis = 4_000L
                )
            )
            val reorderedList = viewModel.continueWatching.first {
                it.firstOrNull()?.movieId == 2
            }
            assertEquals(listOf(2, 1, 3), reorderedList.map { it.movieId })

            // Delete B -> leaves (A -> C)
            repository.deleteProgress(2)
            val afterDelete = viewModel.continueWatching.first { it.size == 2 }
            assertEquals(listOf(1, 3), afterDelete.map { it.movieId })

            collectorJob.cancel()
        } finally {
            testScope.cancel()
        }
    }

    @Test
    fun savedMovies_emitsEmptyThenSortedDescendingAndUnsavesMovie() = runBlocking {
        val watchProgressRepository = FakeWatchProgressRepository()
        val savedMovieRepository = FakeSavedMovieRepository()
        val languageRepository = FakeLanguageRepository(AppLanguage.ENGLISH)
        val tracker = FakeAnalyticsTracker()
        val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val viewModel = ArchiveViewModel(
                watchProgressRepository = watchProgressRepository,
                savedMovieRepository = savedMovieRepository,
                languageRepository = languageRepository,
                analyticsTracker = tracker,
                coroutineScopeOverride = testScope
            )

            val collectorJob = testScope.launch {
                viewModel.savedMovies.collect {}
            }

            assertTrue(viewModel.savedMovies.value.isEmpty())

            savedMovieRepository.saveMovie(savedMovie(movieId = 1, savedAtMillis = 1_000L))
            savedMovieRepository.saveMovie(savedMovie(movieId = 2, savedAtMillis = 3_000L))
            savedMovieRepository.saveMovie(savedMovie(movieId = 3, savedAtMillis = 2_000L))

            val initial = viewModel.savedMovies.first { it.size == 3 }
            assertEquals(listOf(2, 3, 1), initial.map { it.movieId })

            viewModel.unsaveMovie(3)

            val afterUnsave = viewModel.savedMovies.first { it.size == 2 }
            assertEquals(listOf(2, 1), afterUnsave.map { it.movieId })
            assertEquals(
                listOf(
                    AnalyticsEvent.MovieSaveToggled(
                        movieId = 3,
                        isSaved = false,
                        source = "archive_sheet"
                    )
                ),
                tracker.events
            )

            collectorJob.cancel()
        } finally {
            testScope.cancel()
        }
    }

    private class FakeAnalyticsTracker : AnalyticsTracker {
        val events = mutableListOf<AnalyticsEvent>()
        override fun track(event: AnalyticsEvent) {
            events += event
        }
        override fun setUserProperty(name: String, value: String) = Unit
    }

    private fun savedMovie(
        movieId: Int,
        savedAtMillis: Long
    ) = SavedMovie(
        movieId = movieId,
        title = "Movie $movieId",
        posterPath = "/poster_$movieId.jpg",
        backdropPath = "/backdrop_$movieId.jpg",
        voteAverage = 7.5,
        releaseDate = "2024-05-01",
        savedAtMillis = savedAtMillis
    )

    private fun progress(
        movieId: Int,
        title: String,
        titleEn: String,
        positionSeconds: Float = 45f,
        durationSeconds: Float = 180f,
        lastWatchedAtMillis: Long
    ) = WatchProgress(
        movieId = movieId,
        videoId = "vid_$movieId",
        movieTitle = title,
        movieTitleEn = titleEn,
        backdropPath = "/backdrop_$movieId.jpg",
        positionSeconds = positionSeconds,
        durationSeconds = durationSeconds,
        lastWatchedAtMillis = lastWatchedAtMillis
    )

    private class FakeLanguageRepository(initial: AppLanguage) : LanguageRepository {
        private val _currentLanguage = MutableStateFlow(initial)
        override val currentLanguage: StateFlow<AppLanguage> = _currentLanguage.asStateFlow()

        override fun setLanguage(language: AppLanguage) {
            _currentLanguage.value = language
        }
    }

    private class FakeWatchProgressRepository : WatchProgressRepository {
        private val items = MutableStateFlow<Map<Int, WatchProgress>>(emptyMap())

        override fun observeContinueWatching(limit: Int): Flow<List<WatchProgress>> =
            items.map { map ->
                map.values
                    .sortedByDescending { it.lastWatchedAtMillis }
                    .take(limit)
            }

        override fun observeProgressByMovieId(movieId: Int): Flow<WatchProgress?> =
            items.map { it[movieId] }

        override suspend fun getProgressByMovieId(movieId: Int): WatchProgress? =
            items.value[movieId]

        override suspend fun saveProgress(progress: WatchProgress) {
            val updated = items.value + (progress.movieId to progress)
            val keptIds = updated.values
                .sortedByDescending { it.lastWatchedAtMillis }
                .take(WatchProgressRepository.MAX_CONTINUE_WATCHING_ITEMS)
                .map { it.movieId }
                .toSet()
            items.value = updated.filterKeys { it in keptIds }
        }

        override suspend fun deleteProgress(movieId: Int) {
            items.value = items.value - movieId
        }
    }

    private class FakeSavedMovieRepository : SavedMovieRepository {
        private val items = MutableStateFlow<Map<Int, SavedMovie>>(emptyMap())

        override fun observeSavedMovies(): Flow<List<SavedMovie>> =
            items.map { map ->
                map.values.sortedByDescending { it.savedAtMillis }
            }

        override fun observeIsSaved(movieId: Int): Flow<Boolean> =
            items.map { it.containsKey(movieId) }

        override suspend fun saveMovie(movie: SavedMovie) {
            items.value = items.value + (movie.movieId to movie)
        }

        override suspend fun unsaveMovie(movieId: Int) {
            items.value = items.value - movieId
        }
    }
}