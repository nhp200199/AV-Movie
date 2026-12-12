package com.av.movie.presentation.screen.setting

import androidx.lifecycle.ViewModel
import com.av.avmovie.BuildConfig
import com.av.movie.domain.analytics.AnalyticsEvent
import com.av.movie.domain.analytics.AnalyticsTracker
import com.av.movie.domain.analytics.AnalyticsUserProperties
import com.av.movie.domain.analytics.NoOpAnalyticsTracker
import com.av.movie.domain.model.AppLanguage
import com.av.movie.domain.model.AppThemeMode
import com.av.movie.domain.repository.LanguageRepository
import com.av.movie.domain.repository.ThemeRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

@HiltViewModel
class SettingViewModel internal constructor(
    private val languageRepository: LanguageRepository,
    private val themeRepository: ThemeRepository,
    private val analyticsTracker: AnalyticsTracker = NoOpAnalyticsTracker,
    val appVersion: String = BuildConfig.VERSION_NAME
) : ViewModel() {

    @Inject
    constructor(
        languageRepository: LanguageRepository,
        themeRepository: ThemeRepository,
        analyticsTracker: AnalyticsTracker
    ) : this(
        languageRepository = languageRepository,
        themeRepository = themeRepository,
        analyticsTracker = analyticsTracker,
        appVersion = BuildConfig.VERSION_NAME
    )

    val currentLanguage: StateFlow<AppLanguage> = languageRepository.currentLanguage
    val currentThemeMode: StateFlow<AppThemeMode> = themeRepository.currentThemeMode

    fun onLanguageSelected(language: AppLanguage) {
        if (language == currentLanguage.value) return
        languageRepository.setLanguage(language)
        analyticsTracker.track(
            AnalyticsEvent.SettingChanged(
                settingKey = "language",
                newValue = language.code
            )
        )
        analyticsTracker.setUserProperty(AnalyticsUserProperties.APP_LANGUAGE, language.code)
    }

    fun onThemeModeSelected(themeMode: AppThemeMode) {
        if (themeMode == currentThemeMode.value) return
        themeRepository.setThemeMode(themeMode)
        analyticsTracker.track(
            AnalyticsEvent.SettingChanged(
                settingKey = "theme",
                newValue = themeMode.code
            )
        )
        analyticsTracker.setUserProperty(AnalyticsUserProperties.THEME_MODE, themeMode.code)
    }
}