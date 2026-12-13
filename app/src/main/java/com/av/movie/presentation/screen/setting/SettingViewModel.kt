package com.av.movie.presentation.screen.setting

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.av.avmovie.BuildConfig
import com.av.movie.domain.analytics.AnalyticsEvent
import com.av.movie.domain.analytics.AnalyticsTracker
import com.av.movie.domain.analytics.AnalyticsUserProperties
import com.av.movie.domain.analytics.NoOpAnalyticsTracker
import com.av.movie.domain.config.AppFeatureFlags
import com.av.movie.domain.model.AppLanguage
import com.av.movie.domain.model.AppThemeMode
import com.av.movie.domain.model.ReviewLanguageMode
import com.av.movie.domain.model.VipAccessState
import com.av.movie.domain.model.VipFeature
import com.av.movie.domain.repository.LanguageRepository
import com.av.movie.domain.repository.ReviewLanguageRepository
import com.av.movie.domain.repository.ThemeRepository
import com.av.movie.domain.repository.VipRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class SettingViewModel internal constructor(
    private val languageRepository: LanguageRepository,
    private val themeRepository: ThemeRepository,
    private val reviewLanguageRepository: ReviewLanguageRepository = DefaultReviewLanguageRepository,
    private val vipRepository: VipRepository = DisabledVipRepository,
    appFeatureFlags: AppFeatureFlags = DefaultAppFeatureFlags,
    private val analyticsTracker: AnalyticsTracker = NoOpAnalyticsTracker,
    val appVersion: String = BuildConfig.VERSION_NAME,
    private val coroutineScopeOverride: CoroutineScope? = null
) : ViewModel() {

    @Inject
    constructor(
        languageRepository: LanguageRepository,
        themeRepository: ThemeRepository,
        reviewLanguageRepository: ReviewLanguageRepository,
        vipRepository: VipRepository,
        appFeatureFlags: AppFeatureFlags,
        analyticsTracker: AnalyticsTracker
    ) : this(
        languageRepository = languageRepository,
        themeRepository = themeRepository,
        reviewLanguageRepository = reviewLanguageRepository,
        vipRepository = vipRepository,
        appFeatureFlags = appFeatureFlags,
        analyticsTracker = analyticsTracker,
        appVersion = BuildConfig.VERSION_NAME,
        coroutineScopeOverride = null
    )

    private val scope: CoroutineScope
        get() = coroutineScopeOverride ?: viewModelScope

    val currentLanguage: StateFlow<AppLanguage> = languageRepository.currentLanguage
    val currentThemeMode: StateFlow<AppThemeMode> = themeRepository.currentThemeMode
    val currentReviewLanguageMode: StateFlow<ReviewLanguageMode> =
        reviewLanguageRepository.reviewLanguageMode
    val canChangeTheme: StateFlow<Boolean> by lazy {
        vipRepository
            .observeAccess(VipFeature.THEME_SWITCHING)
            .stateIn(
                scope = scope,
                started = SharingStarted.Eagerly,
                initialValue = vipRepository.hasAccess(VipFeature.THEME_SWITCHING)
            )
    }
    val isFeedbackEnabled: Boolean = appFeatureFlags.isFeedbackEnabled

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
        if (!vipRepository.hasAccess(VipFeature.THEME_SWITCHING)) return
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

    fun onReviewLanguageModeSelected(mode: ReviewLanguageMode) {
        if (mode == currentReviewLanguageMode.value) return
        reviewLanguageRepository.setReviewLanguageMode(mode)
        analyticsTracker.track(
            AnalyticsEvent.SettingChanged(
                settingKey = "review_language",
                newValue = mode.code
            )
        )
    }

    private object DefaultReviewLanguageRepository : ReviewLanguageRepository {
        override val reviewLanguageMode: StateFlow<ReviewLanguageMode> =
            MutableStateFlow(ReviewLanguageMode.DEFAULT).asStateFlow()

        override fun setReviewLanguageMode(mode: ReviewLanguageMode) = Unit
        override fun hasShownAllLanguagesPrompt(): Boolean = false
        override fun markAllLanguagesPromptShown() = Unit
    }

    private object DisabledVipRepository : VipRepository {
        override val isVip: StateFlow<Boolean> = MutableStateFlow(false).asStateFlow()
        override val accessState: StateFlow<VipAccessState> = MutableStateFlow(VipAccessState()).asStateFlow()
        override fun hasAccess(feature: VipFeature): Boolean = false
        override fun observeAccess(feature: VipFeature): Flow<Boolean> =
            accessState.map { it.hasAccess(feature) }
    }

    private object DefaultAppFeatureFlags : AppFeatureFlags {
        override val isFeedbackEnabled: Boolean
            get() = BuildConfig.FEEDBACK_ENABLED
    }
}