package com.av.movie.data.repository

import com.av.movie.data.local.dao.SavedMovieDao
import com.av.movie.data.local.entity.SavedMovieEntity
import com.av.movie.domain.model.SavedMovie
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SavedMovieRepositoryImpTest {

    @Test
    fun observeSavedMovies_returnsItemsSortedBySavedAtMillisDescending() = runBlocking {
        val dao = FakeSavedMovieDao()
        val repository = SavedMovieRepositoryImp(dao)

        repository.saveMovie(savedMovie(movieId = 1, title = "Movie A", savedAtMillis = 1_000L))
        repository.saveMovie(savedMovie(movieId = 2, title = "Movie B", savedAtMillis = 3_000L))
        repository.saveMovie(savedMovie(movieId = 3, title = "Movie C", savedAtMillis = 2_000L))

        val items = repository.observeSavedMovies().first()
        assertEquals(listOf(2, 3, 1), items.map { it.movieId })
    }

    @Test
    fun saveMovie_retainsAllItemsWithoutLimitAndReSavingMovesToTop() = runBlocking {
        val dao = FakeSavedMovieDao()
        val repository = SavedMovieRepositoryImp(dao)

        for (i in 1..20) {
            repository.saveMovie(
                savedMovie(
                    movieId = i,
                    title = "Movie $i",
                    savedAtMillis = i * 1_000L
                )
            )
        }

        val initial = repository.observeSavedMovies().first()
        assertEquals(20, initial.size)
        assertEquals((20 downTo 1).toList(), initial.map { it.movieId })

        // Re-save movie 1 with latest timestamp -> moves to top
        repository.saveMovie(
            savedMovie(
                movieId = 1,
                title = "Movie 1 Updated",
                savedAtMillis = 99_000L
            )
        )

        val reordered = repository.observeSavedMovies().first()
        assertEquals(20, reordered.size)
        assertEquals(1, reordered.first().movieId)
        assertEquals("Movie 1 Updated", reordered.first().title)
    }

    @Test
    fun observeIsSavedAndUnsaveMovie_reflectsRealtimeChangesAndDeletesTargetOnly() = runBlocking {
        val dao = FakeSavedMovieDao()
        val repository = SavedMovieRepositoryImp(dao)

        assertFalse(repository.observeIsSaved(10).first())

        repository.saveMovie(savedMovie(movieId = 10, savedAtMillis = 1_000L))
        repository.saveMovie(savedMovie(movieId = 20, savedAtMillis = 2_000L))

        assertTrue(repository.observeIsSaved(10).first())
        assertTrue(repository.observeIsSaved(20).first())

        repository.unsaveMovie(10)

        assertFalse(repository.observeIsSaved(10).first())
        assertTrue(repository.observeIsSaved(20).first())
        assertEquals(listOf(20), repository.observeSavedMovies().first().map { it.movieId })
    }

    private fun savedMovie(
        movieId: Int,
        title: String = "Movie $movieId",
        savedAtMillis: Long
    ) = SavedMovie(
        movieId = movieId,
        title = title,
        posterPath = "/poster_$movieId.jpg",
        backdropPath = "/backdrop_$movieId.jpg",
        voteAverage = 7.5,
        releaseDate = "2024-05-01",
        savedAtMillis = savedAtMillis
    )

    private class FakeSavedMovieDao : SavedMovieDao {
        private val table = MutableStateFlow<Map<Int, SavedMovieEntity>>(emptyMap())

        override fun observeAll(): Flow<List<SavedMovieEntity>> =
            table.map { map ->
                map.values.sortedByDescending { it.savedAtMillis }
            }

        override fun observeIsSaved(movieId: Int): Flow<Boolean> =
            table.map { it.containsKey(movieId) }

        override suspend fun upsert(entity: SavedMovieEntity) {
            table.value = table.value + (entity.movieId to entity)
        }

        override suspend fun deleteByMovieId(movieId: Int) {
            table.value = table.value - movieId
        }
    }
}