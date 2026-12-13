package com.av.movie.data.config

import com.av.avmovie.BuildConfig
import com.av.movie.domain.config.AppFeatureFlags
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BuildConfigFeatureFlags @Inject constructor() : AppFeatureFlags {
    override val isFeedbackEnabled: Boolean
        get() = BuildConfig.FEEDBACK_ENABLED
}