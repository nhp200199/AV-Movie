package com.av.movie.domain.repository

import com.av.movie.domain.model.WatchProgress
import kotlinx.coroutines.flow.Flow

interface WatchProgressRepository {
    fun observeContinueWatching(limit: Int = MAX_CONTINUE_WATCHING_ITEMS): Flow<List<WatchProgress>>
    fun observeProgressByMovieId(movieId: Int): Flow<WatchProgress?>
    suspend fun getProgressByMovieId(movieId: Int): WatchProgress?
    suspend fun saveProgress(progress: WatchProgress)
    suspend fun deleteProgress(movieId: Int)

    companion object {
        const val MAX_CONTINUE_WATCHING_ITEMS = 15
    }
}
