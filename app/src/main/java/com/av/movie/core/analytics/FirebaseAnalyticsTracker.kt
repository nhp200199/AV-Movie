package com.av.movie.core.analytics

import android.content.Context
import android.os.Bundle
import com.av.movie.domain.analytics.AnalyticsEvent
import com.av.movie.domain.analytics.AnalyticsTracker
import com.google.firebase.FirebaseApp
import com.google.firebase.analytics.FirebaseAnalytics
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FirebaseAnalyticsTracker @Inject constructor(
    @ApplicationContext private val context: Context,
    private val installIdProvider: InstallIdProvider
) : AnalyticsTracker {

    @Volatile
    private var initializedAnalytics: FirebaseAnalytics? = null

    override fun track(event: AnalyticsEvent) {
        runCatching {
            val analytics = getAnalyticsOrNull() ?: return
            when (event) {
                is AnalyticsEvent.ScreenView -> {
                    val bundle = Bundle(1).apply {
                        putString(
                            FirebaseAnalytics.Param.SCREEN_NAME,
                            event.screenName.take(AnalyticsParamSanitizer.MAX_STRING_VALUE_LENGTH)
                        )
                    }
                    analytics.logEvent(FirebaseAnalytics.Event.SCREEN_VIEW, bundle)
                }

                else -> {
                    val eventName = AnalyticsParamSanitizer.sanitizeName(event.name)
                    if (eventName.isEmpty()) return
                    val bundle = AnalyticsParamSanitizer.toBundle(event.params)
                    analytics.logEvent(eventName, bundle)
                }
            }
        }
    }

    override fun setUserProperty(name: String, value: String) {
        runCatching {
            val analytics = getAnalyticsOrNull() ?: return
            val sanitizedName = AnalyticsParamSanitizer.sanitizeName(
                raw = name,
                maxLength = AnalyticsParamSanitizer.MAX_USER_PROPERTY_NAME_LENGTH
            )
            if (sanitizedName.isEmpty()) return
            val sanitizedValue = value.take(AnalyticsParamSanitizer.MAX_USER_PROPERTY_VALUE_LENGTH)
            analytics.setUserProperty(sanitizedName, sanitizedValue)
        }
    }

    private fun getAnalyticsOrNull(): FirebaseAnalytics? {
        initializedAnalytics?.let { return it }
        if (FirebaseApp.getApps(context).isEmpty()) {
            return null
        }
        return synchronized(this) {
            initializedAnalytics?.let { return it }
            FirebaseAnalytics.getInstance(context).also { analytics ->
                analytics.setUserId(installIdProvider.getOrCreateInstallId())
                initializedAnalytics = analytics
            }
        }
    }
}