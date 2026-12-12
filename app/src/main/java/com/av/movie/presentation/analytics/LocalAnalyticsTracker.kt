package com.av.movie.presentation.analytics

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.av.movie.domain.analytics.AnalyticsEvent
import com.av.movie.domain.analytics.AnalyticsTracker
import com.av.movie.domain.analytics.NoOpAnalyticsTracker

val LocalAnalyticsTracker = staticCompositionLocalOf<AnalyticsTracker> {
    NoOpAnalyticsTracker
}

@Composable
fun TrackScreenView(screenName: String) {
    val analyticsTracker = LocalAnalyticsTracker.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentScreenName by rememberUpdatedState(screenName)

    DisposableEffect(lifecycleOwner, analyticsTracker) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                analyticsTracker.track(AnalyticsEvent.ScreenView(currentScreenName))
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }
}