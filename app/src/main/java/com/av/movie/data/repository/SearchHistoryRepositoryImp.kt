package com.av.movie.data.repository

import android.content.SharedPreferences
import com.av.movie.domain.model.SearchedMovieHistoryEntry
import com.av.movie.domain.repository.SearchHistoryRepository
import com.av.movie.domain.usecase.ManageRecentSearchesUseCase
import com.av.movie.domain.usecase.ManageSearchedMoviesUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject

class SearchHistoryRepositoryImp @Inject constructor(
    private val prefs: SharedPreferences,
    private val manageRecentSearchesUseCase: ManageRecentSearchesUseCase,
    private val manageSearchedMoviesUseCase: ManageSearchedMoviesUseCase
) : SearchHistoryRepository {

    private val mutex = Mutex()
    private val searchedMoviesMutex = Mutex()
    private val recentSearchesState = MutableStateFlow(readStoredQueries())
    private val searchedMoviesState = MutableStateFlow(readStoredSearchedMovies())

    override fun observeRecentSearches(): Flow<List<String>> = recentSearchesState.asStateFlow()

    override suspend fun saveQuery(query: String) {
        mutex.withLock {
            val updated = manageRecentSearchesUseCase.addQuery(recentSearchesState.value, query)
            if (updated == recentSearchesState.value) return
            persistQueries(updated)
            recentSearchesState.value = updated
        }
    }

    override suspend fun removeQuery(query: String) {
        mutex.withLock {
            val updated = manageRecentSearchesUseCase.removeQuery(recentSearchesState.value, query)
            if (updated == recentSearchesState.value) return
            persistQueries(updated)
            recentSearchesState.value = updated
        }
    }

    override fun observeSearchedMovies(): Flow<List<SearchedMovieHistoryEntry>> =
        searchedMoviesState.asStateFlow()

    override suspend fun saveSearchedMovie(movieId: Int, selectedAtMillis: Long) {
        searchedMoviesMutex.withLock {
            val updated = manageSearchedMoviesUseCase.upsertMovie(
                current = searchedMoviesState.value,
                movieId = movieId,
                selectedAtMillis = selectedAtMillis
            )
            if (updated == searchedMoviesState.value) return
            persistSearchedMovies(updated)
            searchedMoviesState.value = updated
        }
    }

    private fun readStoredQueries(): List<String> {
        val rawJson = prefs.getString(KEY_RECENT_QUERIES, null) ?: return emptyList()
        val decoded = runCatching { Json.decodeFromString<List<String>>(rawJson) }
            .getOrDefault(emptyList())
        return manageRecentSearchesUseCase.normalize(decoded)
    }

    private fun persistQueries(queries: List<String>) {
        prefs.edit()
            .putString(KEY_RECENT_QUERIES, Json.encodeToString(queries))
            .apply()
    }

    private fun readStoredSearchedMovies(): List<SearchedMovieHistoryEntry> {
        val rawJson = prefs.getString(KEY_RECENT_SEARCHED_MOVIES, null) ?: return emptyList()
        val decoded = runCatching { Json.decodeFromString<List<StoredSearchedMovieDto>>(rawJson) }
            .getOrDefault(emptyList())
            .map { SearchedMovieHistoryEntry(movieId = it.movieId, selectedAtMillis = it.selectedAtMillis) }
        return manageSearchedMoviesUseCase.normalize(decoded)
    }

    private fun persistSearchedMovies(entries: List<SearchedMovieHistoryEntry>) {
        val payload = entries.map {
            StoredSearchedMovieDto(movieId = it.movieId, selectedAtMillis = it.selectedAtMillis)
        }
        prefs.edit()
            .putString(KEY_RECENT_SEARCHED_MOVIES, Json.encodeToString(payload))
            .apply()
    }

    @Serializable
    private data class StoredSearchedMovieDto(
        val movieId: Int,
        val selectedAtMillis: Long
    )

    companion object {
        private const val KEY_RECENT_QUERIES = "recent_search_queries"
        private const val KEY_RECENT_SEARCHED_MOVIES = "recent_searched_movies"
    }
}
