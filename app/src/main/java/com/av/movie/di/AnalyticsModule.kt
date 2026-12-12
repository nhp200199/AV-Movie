package com.av.movie.di

import com.av.avmovie.BuildConfig
import com.av.movie.core.analytics.CompositeAnalyticsTracker
import com.av.movie.core.analytics.FirebaseAnalyticsTracker
import com.av.movie.core.analytics.LogcatAnalyticsTracker
import com.av.movie.domain.analytics.AnalyticsTracker
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AnalyticsModule {

    @Provides
    @Singleton
    fun provideAnalyticsTracker(
        firebaseAnalyticsTracker: FirebaseAnalyticsTracker,
        logcatAnalyticsTracker: LogcatAnalyticsTracker
    ): AnalyticsTracker {
        val delegates = if (BuildConfig.DEBUG) {
            listOf(logcatAnalyticsTracker, firebaseAnalyticsTracker)
        } else {
            listOf(firebaseAnalyticsTracker)
        }
        return CompositeAnalyticsTracker(delegates)
    }
}