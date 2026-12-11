package com.av.movie.di

import android.content.Context
import androidx.room.Room
import com.av.movie.core.database.AVMovieDatabase
import com.av.movie.data.local.dao.SavedMovieDao
import com.av.movie.data.local.dao.WatchProgressDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import javax.inject.Qualifier
import javax.inject.Singleton

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class ApplicationScope

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideAVMovieDatabase(
        @ApplicationContext context: Context
    ): AVMovieDatabase = Room.databaseBuilder(
        context,
        AVMovieDatabase::class.java,
        AVMovieDatabase.DATABASE_NAME
    )
        .addMigrations(AVMovieDatabase.MIGRATION_1_2)
        .build()

    @Provides
    @Singleton
    fun provideWatchProgressDao(
        database: AVMovieDatabase
    ): WatchProgressDao = database.watchProgressDao()

    @Provides
    @Singleton
    fun provideSavedMovieDao(
        database: AVMovieDatabase
    ): SavedMovieDao = database.savedMovieDao()

    @Provides
    @Singleton
    @ApplicationScope
    fun provideApplicationScope(): CoroutineScope =
        CoroutineScope(SupervisorJob() + Dispatchers.IO)
}