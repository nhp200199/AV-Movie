package com.av.movie.data.repository

import android.content.SharedPreferences
import com.av.movie.data.local.dao.SearchedMovieDao
import com.av.movie.data.mapper.toDomain
import com.av.movie.data.mapper.toEntity
import com.av.movie.domain.model.SearchedMovie
import com.av.movie.domain.repository.SearchHistoryRepository
import com.av.movie.domain.usecase.ManageRecentSearchesUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject

class SearchHistoryRepositoryImp @Inject constructor(
    private val prefs: SharedPreferences,
    private val searchedMovieDao: SearchedMovieDao,
    private val manageRecentSearchesUseCase: ManageRecentSearchesUseCase
) : SearchHistoryRepository {

    private val mutex = Mutex()
    private val recentSearchesState = MutableStateFlow(readStoredQueries())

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

    override fun observeSearchedMovies(): Flow<List<SearchedMovie>> =
        searchedMovieDao.observeRecent(SearchHistoryRepository.MAX_SEARCHED_MOVIES)
            .map { entities -> entities.map { it.toDomain() } }

    override suspend fun saveSearchedMovie(movie: SearchedMovie) {
        searchedMovieDao.upsertAndTrim(
            entity = movie.toEntity(),
            maxCount = SearchHistoryRepository.MAX_SEARCHED_MOVIES
        )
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

    companion object {
        private const val KEY_RECENT_QUERIES = "recent_search_queries"
    }
}