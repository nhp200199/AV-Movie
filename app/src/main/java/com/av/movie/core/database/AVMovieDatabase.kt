package com.av.movie.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.av.movie.data.local.dao.SavedMovieDao
import com.av.movie.data.local.dao.SearchedMovieDao
import com.av.movie.data.local.dao.WatchProgressDao
import com.av.movie.data.local.entity.SavedMovieEntity
import com.av.movie.data.local.entity.SearchedMovieEntity
import com.av.movie.data.local.entity.WatchProgressEntity

@Database(
    entities = [WatchProgressEntity::class, SavedMovieEntity::class, SearchedMovieEntity::class],
    version = 3,
    exportSchema = false
)
abstract class AVMovieDatabase : RoomDatabase() {
    abstract fun watchProgressDao(): WatchProgressDao
    abstract fun savedMovieDao(): SavedMovieDao
    abstract fun searchedMovieDao(): SearchedMovieDao

    companion object {
        const val DATABASE_NAME = "av_movie_database"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `saved_movies` (
                        `movie_id` INTEGER NOT NULL,
                        `title` TEXT NOT NULL,
                        `poster_path` TEXT NOT NULL,
                        `backdrop_path` TEXT NOT NULL,
                        `vote_average` REAL NOT NULL,
                        `release_date` TEXT NOT NULL,
                        `saved_at_millis` INTEGER NOT NULL,
                        PRIMARY KEY(`movie_id`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `searched_movies` (
                        `movie_id` INTEGER NOT NULL,
                        `title` TEXT NOT NULL,
                        `poster_path` TEXT NOT NULL,
                        `backdrop_path` TEXT NOT NULL,
                        `vote_average` REAL NOT NULL,
                        `release_date` TEXT NOT NULL,
                        `selected_at_millis` INTEGER NOT NULL,
                        PRIMARY KEY(`movie_id`)
                    )
                    """.trimIndent()
                )
            }
        }
    }
}