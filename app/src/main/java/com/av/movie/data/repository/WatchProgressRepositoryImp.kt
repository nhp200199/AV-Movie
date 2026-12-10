package com.av.movie.data.repository

import com.av.movie.data.local.dao.WatchProgressDao
import com.av.movie.data.mapper.toDomain
import com.av.movie.data.mapper.toEntity
import com.av.movie.domain.model.WatchProgress
import com.av.movie.domain.repository.WatchProgressRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class WatchProgressRepositoryImp @Inject constructor(
    private val watchProgressDao: WatchProgressDao
) : WatchProgressRepository {

    override fun observeContinueWatching(limit: Int): Flow<List<WatchProgress>> =
        watchProgressDao.observeRecent(limit).map { entities ->
            entities.map { it.toDomain() }
        }

    override fun observeProgressByMovieId(movieId: Int): Flow<WatchProgress?> =
        watchProgressDao.observeByMovieId(movieId).map { entity ->
            entity?.toDomain()
        }

    override suspend fun getProgressByMovieId(movieId: Int): WatchProgress? =
        watchProgressDao.getByMovieId(movieId)?.toDomain()

    override suspend fun saveProgress(progress: WatchProgress) {
        watchProgressDao.upsertAndTrim(
            entity = progress.toEntity(),
            limit = WatchProgressRepository.MAX_CONTINUE_WATCHING_ITEMS
        )
    }

    override suspend fun deleteProgress(movieId: Int) {
        watchProgressDao.deleteByMovieId(movieId)
    }
}
