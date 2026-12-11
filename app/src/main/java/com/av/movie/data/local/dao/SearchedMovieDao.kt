package com.av.movie.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.av.movie.data.local.entity.SearchedMovieEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SearchedMovieDao {

    @Query("SELECT * FROM searched_movies ORDER BY selected_at_millis DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<SearchedMovieEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: SearchedMovieEntity)

    @Query(
        """
        DELETE FROM searched_movies
        WHERE movie_id NOT IN (
            SELECT movie_id FROM searched_movies
            ORDER BY selected_at_millis DESC
            LIMIT :maxCount
        )
        """
    )
    suspend fun trimToLimit(maxCount: Int)

    @Transaction
    suspend fun upsertAndTrim(entity: SearchedMovieEntity, maxCount: Int) {
        upsert(entity)
        trimToLimit(maxCount)
    }
}