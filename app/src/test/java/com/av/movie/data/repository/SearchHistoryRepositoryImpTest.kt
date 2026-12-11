package com.av.movie.data.repository

import android.content.SharedPreferences
import com.av.movie.data.local.dao.SearchedMovieDao
import com.av.movie.data.local.entity.SearchedMovieEntity
import com.av.movie.domain.model.SearchedMovie
import com.av.movie.domain.repository.SearchHistoryRepository
import com.av.movie.domain.usecase.ManageRecentSearchesUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class SearchHistoryRepositoryImpTest {

    @Test
    fun observeSearchedMovies_returnsItemsSortedBySelectedAtMillisDescending() = runBlocking {
        val dao = FakeSearchedMovieDao()
        val repository = createRepository(dao)

        repository.saveSearchedMovie(searchedMovie(movieId = 1, title = "Movie A", selectedAtMillis = 1_000L))
        repository.saveSearchedMovie(searchedMovie(movieId = 2, title = "Movie B", selectedAtMillis = 3_000L))
        repository.saveSearchedMovie(searchedMovie(movieId = 3, title = "Movie C", selectedAtMillis = 2_000L))

        val items = repository.observeSearchedMovies().first()
        assertEquals(listOf(2, 3, 1), items.map { it.movieId })
    }

    @Test
    fun saveSearchedMovie_capsAtFiveItemsAndReselectingMovesToTopAndUpdatesMetadata() = runBlocking {
        val dao = FakeSearchedMovieDao()
        val repository = createRepository(dao)

        for (i in 1..6) {
            repository.saveSearchedMovie(
                searchedMovie(
                    movieId = i,
                    title = "Movie $i",
                    selectedAtMillis = i * 1_000L
                )
            )
        }

        val capped = repository.observeSearchedMovies().first()
        assertEquals(SearchHistoryRepository.MAX_SEARCHED_MOVIES, capped.size)
        assertEquals(listOf(6, 5, 4, 3, 2), capped.map { it.movieId })

        repository.saveSearchedMovie(
            searchedMovie(
                movieId = 2,
                title = "Movie 2 Updated",
                selectedAtMillis = 99_000L
            )
        )

        val reordered = repository.observeSearchedMovies().first()
        assertEquals(listOf(2, 6, 5, 4, 3), reordered.map { it.movieId })
        assertEquals("Movie 2 Updated", reordered.first().title)
    }

    @Test
    fun saveAndRemoveQuery_updatesRecentSearchesFlow() = runBlocking {
        val dao = FakeSearchedMovieDao()
        val repository = createRepository(dao)

        repository.saveQuery("Dune")
        repository.saveQuery("Avatar")
        assertEquals(listOf("Avatar", "Dune"), repository.observeRecentSearches().first())

        repository.removeQuery("Dune")
        assertEquals(listOf("Avatar"), repository.observeRecentSearches().first())
    }

    private fun createRepository(dao: FakeSearchedMovieDao) = SearchHistoryRepositoryImp(
        prefs = InMemorySharedPreferences(),
        searchedMovieDao = dao,
        manageRecentSearchesUseCase = ManageRecentSearchesUseCase()
    )

    private fun searchedMovie(
        movieId: Int,
        title: String = "Movie $movieId",
        selectedAtMillis: Long
    ) = SearchedMovie(
        movieId = movieId,
        title = title,
        posterPath = "/poster_$movieId.jpg",
        backdropPath = "/backdrop_$movieId.jpg",
        voteAverage = 7.5,
        releaseDate = "2024-05-01",
        selectedAtMillis = selectedAtMillis
    )

    private class FakeSearchedMovieDao : SearchedMovieDao {
        private val table = MutableStateFlow<Map<Int, SearchedMovieEntity>>(emptyMap())

        override fun observeRecent(limit: Int): Flow<List<SearchedMovieEntity>> =
            table.map { map ->
                map.values
                    .sortedByDescending { it.selectedAtMillis }
                    .take(limit)
            }

        override suspend fun upsert(entity: SearchedMovieEntity) {
            table.value = table.value + (entity.movieId to entity)
        }

        override suspend fun trimToLimit(maxCount: Int) {
            val keptIds = table.value.values
                .sortedByDescending { it.selectedAtMillis }
                .take(maxCount)
                .map { it.movieId }
                .toSet()
            table.value = table.value.filterKeys { it in keptIds }
        }
    }

    private class InMemorySharedPreferences : SharedPreferences {
        private val values = mutableMapOf<String, Any?>()

        override fun getAll(): MutableMap<String, *> = values.toMutableMap()
        override fun getString(key: String?, defValue: String?): String? =
            (values[key] as? String) ?: defValue
        @Suppress("UNCHECKED_CAST")
        override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? =
            (values[key] as? MutableSet<String>) ?: defValues
        override fun getInt(key: String?, defValue: Int): Int = (values[key] as? Int) ?: defValue
        override fun getLong(key: String?, defValue: Long): Long = (values[key] as? Long) ?: defValue
        override fun getFloat(key: String?, defValue: Float): Float = (values[key] as? Float) ?: defValue
        override fun getBoolean(key: String?, defValue: Boolean): Boolean = (values[key] as? Boolean) ?: defValue
        override fun contains(key: String?): Boolean = values.containsKey(key)

        override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
            private val pending = mutableMapOf<String, Any?>()
            private val removals = mutableSetOf<String>()
            private var clearAll = false

            override fun putString(key: String?, value: String?): SharedPreferences.Editor = apply {
                if (key != null) pending[key] = value
            }
            override fun putStringSet(key: String?, values: MutableSet<String>?): SharedPreferences.Editor = apply {
                if (key != null) pending[key] = values?.toMutableSet()
            }
            override fun putInt(key: String?, value: Int): SharedPreferences.Editor = apply {
                if (key != null) pending[key] = value
            }
            override fun putLong(key: String?, value: Long): SharedPreferences.Editor = apply {
                if (key != null) pending[key] = value
            }
            override fun putFloat(key: String?, value: Float): SharedPreferences.Editor = apply {
                if (key != null) pending[key] = value
            }
            override fun putBoolean(key: String?, value: Boolean): SharedPreferences.Editor = apply {
                if (key != null) pending[key] = value
            }
            override fun remove(key: String?): SharedPreferences.Editor = apply {
                if (key != null) removals.add(key)
            }
            override fun clear(): SharedPreferences.Editor = apply {
                clearAll = true
            }
            override fun commit(): Boolean {
                flush()
                return true
            }
            override fun apply() {
                flush()
            }

            private fun flush() {
                if (clearAll) values.clear()
                removals.forEach { values.remove(it) }
                pending.forEach { (k, v) ->
                    if (v == null) values.remove(k) else values[k] = v
                }
            }
        }

        override fun registerOnSharedPreferenceChangeListener(
            listener: SharedPreferences.OnSharedPreferenceChangeListener?
        ) = Unit

        override fun unregisterOnSharedPreferenceChangeListener(
            listener: SharedPreferences.OnSharedPreferenceChangeListener?
        ) = Unit
    }
}