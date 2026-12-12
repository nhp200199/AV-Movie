package com.av.movie.core.analytics

import android.util.Log
import com.av.movie.domain.analytics.AnalyticsEvent
import com.av.movie.domain.analytics.AnalyticsTracker
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LogcatAnalyticsTracker @Inject constructor() : AnalyticsTracker {

    override fun track(event: AnalyticsEvent) {
        val sanitizedParams = AnalyticsParamSanitizer.sanitizeParams(event.params)
        Log.d(TAG, "event=${event.name} params=$sanitizedParams")
    }

    override fun setUserProperty(name: String, value: String) {
        Log.d(TAG, "user_property $name=$value")
    }

    companion object {
        private const val TAG = "AVAnalytics"
    }
}