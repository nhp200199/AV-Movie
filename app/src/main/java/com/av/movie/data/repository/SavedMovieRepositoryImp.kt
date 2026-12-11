package com.av.movie.data.repository

import com.av.movie.data.local.dao.SavedMovieDao
import com.av.movie.data.mapper.toDomain
import com.av.movie.data.mapper.toEntity
import com.av.movie.domain.model.SavedMovie
import com.av.movie.domain.repository.SavedMovieRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class SavedMovieRepositoryImp @Inject constructor(
    private val savedMovieDao: SavedMovieDao
) : SavedMovieRepository {

    override fun observeSavedMovies(): Flow<List<SavedMovie>> =
        savedMovieDao.observeAll().map { entities ->
            entities.map { it.toDomain() }
        }

    override fun observeIsSaved(movieId: Int): Flow<Boolean> =
        savedMovieDao.observeIsSaved(movieId)

    override suspend fun saveMovie(movie: SavedMovie) {
        savedMovieDao.upsert(movie.toEntity())
    }

    override suspend fun unsaveMovie(movieId: Int) {
        savedMovieDao.deleteByMovieId(movieId)
    }
}