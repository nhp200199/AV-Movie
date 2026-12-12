package com.av.movie.core.analytics

import com.av.movie.domain.analytics.AnalyticsEvent
import com.av.movie.domain.analytics.AnalyticsTracker

class CompositeAnalyticsTracker(
    private val trackers: List<AnalyticsTracker>
) : AnalyticsTracker {

    override fun track(event: AnalyticsEvent) {
        trackers.forEach { it.track(event) }
    }

    override fun setUserProperty(name: String, value: String) {
        trackers.forEach { it.setUserProperty(name, value) }
    }
}