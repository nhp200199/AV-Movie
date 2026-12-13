package com.av.movie.di

import android.content.Context
import android.content.SharedPreferences
import com.av.avmovie.BuildConfig
import com.av.movie.core.localization.AppLocaleManager
import com.av.movie.data.config.BuildConfigFeatureFlags
import com.av.movie.data.repository.ActorRepositoryImp
import com.av.movie.data.repository.LanguageRepositoryImp
import com.av.movie.data.repository.MovieRepositoryImp
import com.av.movie.data.repository.ReviewLanguageRepositoryImp
import com.av.movie.data.repository.ReviewRepositoryImp
import com.av.movie.data.repository.SavedMovieRepositoryImp
import com.av.movie.data.repository.SearchHistoryRepositoryImp
import com.av.movie.data.repository.ThemeRepositoryImp
import com.av.movie.data.repository.VipRepositoryImp
import com.av.movie.data.repository.WatchProgressRepositoryImp
import com.av.movie.domain.config.AppFeatureFlags
import com.av.movie.domain.repository.ActorRepository
import com.av.movie.domain.repository.LanguageRepository
import com.av.movie.domain.repository.MovieRepository
import com.av.movie.domain.repository.ReviewLanguageRepository
import com.av.movie.domain.repository.ReviewRepository
import com.av.movie.domain.repository.SavedMovieRepository
import com.av.movie.domain.repository.SearchHistoryRepository
import com.av.movie.domain.repository.ThemeRepository
import com.av.movie.domain.repository.VipRepository
import com.av.movie.domain.repository.WatchProgressRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Named
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindMovieRepository(
        repository: MovieRepositoryImp
    ): MovieRepository

    @Binds
    @Singleton
    abstract fun bindActorRepository(
        repository: ActorRepositoryImp
    ): ActorRepository

    @Binds
    @Singleton
    abstract fun bindSearchHistoryRepository(
        repository: SearchHistoryRepositoryImp
    ): SearchHistoryRepository

    @Binds
    @Singleton
    abstract fun bindReviewRepository(
        repository: ReviewRepositoryImp
    ): ReviewRepository

    @Binds
    @Singleton
    abstract fun bindReviewLanguageRepository(
        repository: ReviewLanguageRepositoryImp
    ): ReviewLanguageRepository

    @Binds
    @Singleton
    abstract fun bindLanguageRepository(
        repository: LanguageRepositoryImp
    ): LanguageRepository

    @Binds
    @Singleton
    abstract fun bindThemeRepository(
        repository: ThemeRepositoryImp
    ): ThemeRepository

    @Binds
    @Singleton
    abstract fun bindWatchProgressRepository(
        repository: WatchProgressRepositoryImp
    ): WatchProgressRepository

    @Binds
    @Singleton
    abstract fun bindSavedMovieRepository(
        repository: SavedMovieRepositoryImp
    ): SavedMovieRepository

    @Binds
    @Singleton
    abstract fun bindVipRepository(
        repository: VipRepositoryImp
    ): VipRepository

    @Binds
    @Singleton
    abstract fun bindAppFeatureFlags(
        flags: BuildConfigFeatureFlags
    ): AppFeatureFlags

    companion object {
        @Provides
        @Named("vip_enabled")
        fun provideIsVipEnabled(): Boolean = BuildConfig.VIP_ENABLED

        @Provides
        @Singleton
        fun provideAppSharedPreferences(
            @ApplicationContext context: Context
        ): SharedPreferences = context.getSharedPreferences(
            AppLocaleManager.APP_PREFS_NAME,
            Context.MODE_PRIVATE
        )
    }
}