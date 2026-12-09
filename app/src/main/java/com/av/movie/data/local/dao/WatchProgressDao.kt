package com.av.movie.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.av.movie.data.local.entity.WatchProgressEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface WatchProgressDao {

    @Query("SELECT * FROM watch_progress ORDER BY last_watched_at_millis DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<WatchProgressEntity>>

    @Query("SELECT * FROM watch_progress WHERE movie_id = :movieId LIMIT 1")
    fun observeByMovieId(movieId: Int): Flow<WatchProgressEntity?>

    @Query("SELECT * FROM watch_progress WHERE movie_id = :movieId LIMIT 1")
    suspend fun getByMovieId(movieId: Int): WatchProgressEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: WatchProgressEntity)

    @Query(
        """
        DELETE FROM watch_progress
        WHERE movie_id NOT IN (
            SELECT movie_id FROM watch_progress
            ORDER BY last_watched_at_millis DESC
            LIMIT :limit
        )
        """
    )
    suspend fun trimToLimit(limit: Int)

    @Transaction
    suspend fun upsertAndTrim(entity: WatchProgressEntity, limit: Int) {
        upsert(entity)
        trimToLimit(limit)
    }

    @Query("DELETE FROM watch_progress WHERE movie_id = :movieId")
    suspend fun deleteByMovieId(movieId: Int)
}
