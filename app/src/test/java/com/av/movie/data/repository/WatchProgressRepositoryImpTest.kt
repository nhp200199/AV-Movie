package com.av.movie.data.repository

import com.av.movie.data.local.dao.WatchProgressDao
import com.av.movie.data.local.entity.WatchProgressEntity
import com.av.movie.domain.model.WatchProgress
import com.av.movie.domain.repository.WatchProgressRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WatchProgressRepositoryImpTest {

    @Test
    fun observeContinueWatching_returnsItemsSortedByLastWatchedDescending() = runBlocking {
        val dao = FakeWatchProgressDao()
        val repository = WatchProgressRepositoryImp(dao)

        repository.saveProgress(progress(movieId = 1, title = "Movie A", lastWatchedAtMillis = 1_000L))
        repository.saveProgress(progress(movieId = 2, title = "Movie B", lastWatchedAtMillis = 3_000L))
        repository.saveProgress(progress(movieId = 3, title = "Movie C", lastWatchedAtMillis = 2_000L))

        val items = repository.observeContinueWatching().first()
        assertEquals(listOf(2, 3, 1), items.map { it.movieId })
    }

    @Test
    fun saveProgress_reWatchingItemBInABC_movesBToTopAsBAC() = runBlocking {
        val dao = FakeWatchProgressDao()
        val repository = WatchProgressRepositoryImp(dao)

        // Initial order A (3000) -> B (2000) -> C (1000)
        repository.saveProgress(progress(movieId = 1, title = "Movie A", lastWatchedAtMillis = 3_000L))
        repository.saveProgress(progress(movieId = 2, title = "Movie B", lastWatchedAtMillis = 2_000L))
        repository.saveProgress(progress(movieId = 3, title = "Movie C", lastWatchedAtMillis = 1_000L))

        assertEquals(listOf(1, 2, 3), repository.observeContinueWatching().first().map { it.movieId })

        // Re-watch B with newer timestamp
        repository.saveProgress(
            progress(
                movieId = 2,
                title = "Movie B",
                positionSeconds = 120f,
                lastWatchedAtMillis = 4_000L
            )
        )

        val reordered = repository.observeContinueWatching().first()
        assertEquals(listOf(2, 1, 3), reordered.map { it.movieId })
        assertEquals(120f, reordered.first().positionSeconds, 0.001f)
    }

    @Test
    fun saveProgress_whenExceeding15Items_evictsOldestItem() = runBlocking {
        val dao = FakeWatchProgressDao()
        val repository = WatchProgressRepositoryImp(dao)

        for (i in 1..16) {
            repository.saveProgress(
                progress(
                    movieId = i,
                    title = "Movie $i",
                    lastWatchedAtMillis = i * 1_000L
                )
            )
        }

        val items = repository.observeContinueWatching().first()
        assertEquals(WatchProgressRepository.MAX_CONTINUE_WATCHING_ITEMS, items.size)
        assertEquals((16 downTo 2).toList(), items.map { it.movieId })
        assertNull(repository.getProgressByMovieId(1))
    }

    @Test
    fun saveProgress_sameMovieId_overwritesExistingProgress() = runBlocking {
        val dao = FakeWatchProgressDao()
        val repository = WatchProgressRepositoryImp(dao)

        repository.saveProgress(
            progress(
                movieId = 550,
                videoId = "old_vid",
                positionSeconds = 40f,
                durationSeconds = 200f,
                lastWatchedAtMillis = 1_000L
            )
        )
        repository.saveProgress(
            progress(
                movieId = 550,
                videoId = "new_vid",
                positionSeconds = 90f,
                durationSeconds = 300f,
                lastWatchedAtMillis = 2_000L
            )
        )

        val items = repository.observeContinueWatching().first()
        assertEquals(1, items.size)
        val saved = repository.getProgressByMovieId(550)
        assertEquals("new_vid", saved?.videoId)
        assertEquals("Movie 550 EN", saved?.movieTitleEn)
        assertEquals(90f, saved?.positionSeconds ?: 0f, 0.001f)
        assertEquals(300f, saved?.durationSeconds ?: 0f, 0.001f)
    }

    @Test
    fun observeAndDeleteProgressByMovieId_updatesFlowAndRemovesOnlyTargetMovie() = runBlocking {
        val dao = FakeWatchProgressDao()
        val repository = WatchProgressRepositoryImp(dao)

        repository.saveProgress(progress(movieId = 10, lastWatchedAtMillis = 1_000L))
        repository.saveProgress(progress(movieId = 20, lastWatchedAtMillis = 2_000L))

        assertEquals(10, repository.observeProgressByMovieId(10).first()?.movieId)

        repository.deleteProgress(10)

        assertNull(repository.observeProgressByMovieId(10).first())
        assertNull(repository.getProgressByMovieId(10))
        assertEquals(listOf(20), repository.observeContinueWatching().first().map { it.movieId })
    }

    private fun progress(
        movieId: Int,
        videoId: String = "vid_$movieId",
        title: String = "Movie $movieId",
        positionSeconds: Float = 30f,
        durationSeconds: Float = 120f,
        lastWatchedAtMillis: Long
    ) = WatchProgress(
        movieId = movieId,
        videoId = videoId,
        movieTitle = title,
        movieTitleEn = "$title EN",
        backdropPath = "/backdrop_$movieId.jpg",
        positionSeconds = positionSeconds,
        durationSeconds = durationSeconds,
        lastWatchedAtMillis = lastWatchedAtMillis
    )

    private class FakeWatchProgressDao : WatchProgressDao {
        private val table = MutableStateFlow<Map<Int, WatchProgressEntity>>(emptyMap())

        override fun observeRecent(limit: Int): Flow<List<WatchProgressEntity>> =
            table.map { map ->
                map.values
                    .sortedByDescending { it.lastWatchedAtMillis }
                    .take(limit)
            }

        override fun observeByMovieId(movieId: Int): Flow<WatchProgressEntity?> =
            table.map { it[movieId] }

        override suspend fun getByMovieId(movieId: Int): WatchProgressEntity? =
            table.value[movieId]

        override suspend fun upsert(entity: WatchProgressEntity) {
            table.value = table.value + (entity.movieId to entity)
        }

        override suspend fun trimToLimit(limit: Int) {
            val keptIds = table.value.values
                .sortedByDescending { it.lastWatchedAtMillis }
                .take(limit)
                .map { it.movieId }
                .toSet()
            table.value = table.value.filterKeys { it in keptIds }
        }

        override suspend fun deleteByMovieId(movieId: Int) {
            table.value = table.value - movieId
        }
    }
}
