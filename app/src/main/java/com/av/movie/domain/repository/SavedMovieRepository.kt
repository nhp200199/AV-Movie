package com.av.movie.domain.repository

import com.av.movie.domain.model.SavedMovie
import kotlinx.coroutines.flow.Flow

/**
 * Persists and observes movies saved by the user.
 */
interface SavedMovieRepository {
    fun observeSavedMovies(): Flow<List<SavedMovie>>
    fun observeIsSaved(movieId: Int): Flow<Boolean>
    suspend fun saveMovie(movie: SavedMovie)
    suspend fun unsaveMovie(movieId: Int)
}