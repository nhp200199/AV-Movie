package com.av.movie.domain.repository

import com.av.movie.domain.model.SearchedMovieHistoryEntry
import kotlinx.coroutines.flow.Flow

interface SearchHistoryRepository {
    fun observeRecentSearches(): Flow<List<String>>
    suspend fun saveQuery(query: String)
    suspend fun removeQuery(query: String)
    fun observeSearchedMovies(): Flow<List<SearchedMovieHistoryEntry>>
    suspend fun saveSearchedMovie(movieId: Int, selectedAtMillis: Long = System.currentTimeMillis())
}
