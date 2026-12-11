package com.av.movie.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.av.movie.data.local.entity.SavedMovieEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SavedMovieDao {

    @Query("SELECT * FROM saved_movies ORDER BY saved_at_millis DESC")
    fun observeAll(): Flow<List<SavedMovieEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM saved_movies WHERE movie_id = :movieId)")
    fun observeIsSaved(movieId: Int): Flow<Boolean>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: SavedMovieEntity)

    @Query("DELETE FROM saved_movies WHERE movie_id = :movieId")
    suspend fun deleteByMovieId(movieId: Int)
}