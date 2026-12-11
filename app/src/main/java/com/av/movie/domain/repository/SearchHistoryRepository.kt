package com.av.movie.domain.repository

import com.av.movie.domain.model.SearchedMovie
import kotlinx.coroutines.flow.Flow

interface SearchHistoryRepository {
    fun observeRecentSearches(): Flow<List<String>>
    suspend fun saveQuery(query: String)
    suspend fun removeQuery(query: String)
    fun observeSearchedMovies(): Flow<List<SearchedMovie>>
    suspend fun saveSearchedMovie(movie: SearchedMovie)

    companion object {
        const val MAX_SEARCHED_MOVIES = 5
    }
}