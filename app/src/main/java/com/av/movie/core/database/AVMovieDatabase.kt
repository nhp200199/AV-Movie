package com.av.movie.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import com.av.movie.data.local.dao.WatchProgressDao
import com.av.movie.data.local.entity.WatchProgressEntity

@Database(
    entities = [WatchProgressEntity::class],
    version = 1,
    exportSchema = false
)
abstract class AVMovieDatabase : RoomDatabase() {
    abstract fun watchProgressDao(): WatchProgressDao

    companion object {
        const val DATABASE_NAME = "av_movie_database"
    }
}
