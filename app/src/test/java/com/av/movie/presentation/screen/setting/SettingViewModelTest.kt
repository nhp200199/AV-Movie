package com.av.movie.presentation.screen.setting

import com.av.avmovie.BuildConfig
import com.av.movie.domain.analytics.AnalyticsEvent
import com.av.movie.domain.analytics.AnalyticsTracker
import com.av.movie.domain.analytics.AnalyticsUserProperties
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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingViewModelTest {

    @Test
    fun currentLanguage_reflectsInitialRepositoryValue() {
        val languageRepository = FakeLanguageRepository(AppLanguage.ENGLISH)
        val themeRepository = FakeThemeRepository(AppThemeMode.LIGHT)
        val viewModel = SettingViewModel(
            languageRepository = languageRepository,
            themeRepository = themeRepository
        )

        assertEquals(AppLanguage.ENGLISH, viewModel.currentLanguage.value)
    }

    @Test
    fun onLanguageSelected_updatesRepositoryAndStateFlow() {
        val languageRepository = FakeLanguageRepository(AppLanguage.VIETNAMESE)
        val themeRepository = FakeThemeRepository(AppThemeMode.LIGHT)
        val viewModel = SettingViewModel(
            languageRepository = languageRepository,
            themeRepository = themeRepository
        )

        assertEquals(AppLanguage.VIETNAMESE, viewModel.currentLanguage.value)

        viewModel.onLanguageSelected(AppLanguage.ENGLISH)

        assertEquals(listOf(AppLanguage.ENGLISH), languageRepository.selectedLanguages)
        assertEquals(AppLanguage.ENGLISH, viewModel.currentLanguage.value)

        viewModel.onLanguageSelected(AppLanguage.VIETNAMESE)

        assertEquals(listOf(AppLanguage.ENGLISH, AppLanguage.VIETNAMESE), languageRepository.selectedLanguages)
        assertEquals(AppLanguage.VIETNAMESE, viewModel.currentLanguage.value)
    }

    @Test
    fun currentThemeMode_reflectsInitialRepositoryValue() {
        val languageRepository = FakeLanguageRepository(AppLanguage.VIETNAMESE)
        val themeRepository = FakeThemeRepository(AppThemeMode.DARK)
        val viewModel = SettingViewModel(
            languageRepository = languageRepository,
            themeRepository = themeRepository
        )

        assertEquals(AppThemeMode.DARK, viewModel.currentThemeMode.value)
    }

    @Test
    fun onThemeModeSelected_whenVipEnabled_updatesRepositoryAndStateFlow() {
        val languageRepository = FakeLanguageRepository(AppLanguage.VIETNAMESE)
        val themeRepository = FakeThemeRepository(AppThemeMode.LIGHT)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val viewModel = SettingViewModel(
                languageRepository = languageRepository,
                themeRepository = themeRepository,
                vipRepository = FakeVipRepository(isVip = true),
                coroutineScopeOverride = scope
            )

            assertTrue(viewModel.canChangeTheme.value)
            assertEquals(AppThemeMode.LIGHT, viewModel.currentThemeMode.value)

            viewModel.onThemeModeSelected(AppThemeMode.DARK)

            assertEquals(listOf(AppThemeMode.DARK), themeRepository.selectedThemeModes)
            assertEquals(AppThemeMode.DARK, viewModel.currentThemeMode.value)

            viewModel.onThemeModeSelected(AppThemeMode.SYSTEM)

            assertEquals(listOf(AppThemeMode.DARK, AppThemeMode.SYSTEM), themeRepository.selectedThemeModes)
            assertEquals(AppThemeMode.SYSTEM, viewModel.currentThemeMode.value)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun onThemeModeSelected_whenNotVip_isIgnoredAndDoesNotTrackAnalytics() {
        val languageRepository = FakeLanguageRepository(AppLanguage.VIETNAMESE)
        val themeRepository = FakeThemeRepository(AppThemeMode.LIGHT)
        val tracker = FakeAnalyticsTracker()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val viewModel = SettingViewModel(
                languageRepository = languageRepository,
                themeRepository = themeRepository,
                vipRepository = FakeVipRepository(isVip = false),
                analyticsTracker = tracker,
                coroutineScopeOverride = scope
            )

            assertFalse(viewModel.canChangeTheme.value)

            viewModel.onThemeModeSelected(AppThemeMode.DARK)

            assertEquals(emptyList<AppThemeMode>(), themeRepository.selectedThemeModes)
            assertEquals(AppThemeMode.LIGHT, viewModel.currentThemeMode.value)
            assertEquals(emptyList<AnalyticsEvent>(), tracker.events)
            assertEquals(null, tracker.userProperties[AnalyticsUserProperties.THEME_MODE])
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun featureFlags_exposeIsFeedbackEnabled() {
        val languageRepository = FakeLanguageRepository(AppLanguage.VIETNAMESE)
        val themeRepository = FakeThemeRepository(AppThemeMode.LIGHT)

        val disabledViewModel = SettingViewModel(
            languageRepository = languageRepository,
            themeRepository = themeRepository,
            appFeatureFlags = FakeAppFeatureFlags(isFeedbackEnabled = false)
        )
        assertFalse(disabledViewModel.isFeedbackEnabled)

        val enabledViewModel = SettingViewModel(
            languageRepository = languageRepository,
            themeRepository = themeRepository,
            appFeatureFlags = FakeAppFeatureFlags(isFeedbackEnabled = true)
        )
        assertTrue(enabledViewModel.isFeedbackEnabled)
    }

    @Test
    fun appVersion_defaultsToBuildConfigVersionNameAndSupportsOverride() {
        val languageRepository = FakeLanguageRepository(AppLanguage.VIETNAMESE)
        val themeRepository = FakeThemeRepository(AppThemeMode.LIGHT)

        val defaultViewModel = SettingViewModel(
            languageRepository = languageRepository,
            themeRepository = themeRepository
        )
        assertEquals(BuildConfig.VERSION_NAME, defaultViewModel.appVersion)

        val overriddenViewModel = SettingViewModel(
            languageRepository = languageRepository,
            themeRepository = themeRepository,
            appVersion = "2.4.1"
        )
        assertEquals("2.4.1", overriddenViewModel.appVersion)
    }

    @Test
    fun analytics_tracksSettingChangedAndUpdatesUserProperties() {
        val languageRepository = FakeLanguageRepository(AppLanguage.VIETNAMESE)
        val themeRepository = FakeThemeRepository(AppThemeMode.LIGHT)
        val tracker = FakeAnalyticsTracker()
        val viewModel = SettingViewModel(
            languageRepository = languageRepository,
            themeRepository = themeRepository,
            vipRepository = FakeVipRepository(isVip = true),
            analyticsTracker = tracker
        )

        viewModel.onLanguageSelected(AppLanguage.VIETNAMESE)
        viewModel.onLanguageSelected(AppLanguage.ENGLISH)
        viewModel.onThemeModeSelected(AppThemeMode.DARK)

        assertEquals(
            listOf(
                AnalyticsEvent.SettingChanged(settingKey = "language", newValue = "en"),
                AnalyticsEvent.SettingChanged(settingKey = "theme", newValue = "dark")
            ),
            tracker.events
        )
        assertEquals("en", tracker.userProperties[AnalyticsUserProperties.APP_LANGUAGE])
        assertEquals("dark", tracker.userProperties[AnalyticsUserProperties.THEME_MODE])
    }

    @Test
    fun onReviewLanguageModeSelected_updatesRepositoryAndTracksAnalytics() {
        val languageRepository = FakeLanguageRepository(AppLanguage.VIETNAMESE)
        val themeRepository = FakeThemeRepository(AppThemeMode.LIGHT)
        val reviewLanguageRepository = FakeReviewLanguageRepository(ReviewLanguageMode.APP_LANGUAGE)
        val tracker = FakeAnalyticsTracker()
        val viewModel = SettingViewModel(
            languageRepository = languageRepository,
            themeRepository = themeRepository,
            reviewLanguageRepository = reviewLanguageRepository,
            analyticsTracker = tracker
        )

        assertEquals(ReviewLanguageMode.APP_LANGUAGE, viewModel.currentReviewLanguageMode.value)

        // Setting same mode is a no-op
        viewModel.onReviewLanguageModeSelected(ReviewLanguageMode.APP_LANGUAGE)
        assertTrue(reviewLanguageRepository.selectedModes.isEmpty())
        assertTrue(tracker.events.isEmpty())

        viewModel.onReviewLanguageModeSelected(ReviewLanguageMode.ALL_LANGUAGES)
        assertEquals(listOf(ReviewLanguageMode.ALL_LANGUAGES), reviewLanguageRepository.selectedModes)
        assertEquals(ReviewLanguageMode.ALL_LANGUAGES, viewModel.currentReviewLanguageMode.value)
        assertEquals(
            listOf(AnalyticsEvent.SettingChanged(settingKey = "review_language", newValue = "all_languages")),
            tracker.events
        )
    }

    private class FakeReviewLanguageRepository(
        initialMode: ReviewLanguageMode
    ) : ReviewLanguageRepository {
        private val _mode = MutableStateFlow(initialMode)
        override val reviewLanguageMode: StateFlow<ReviewLanguageMode> = _mode.asStateFlow()
        val selectedModes = mutableListOf<ReviewLanguageMode>()
        private var promptShown = false

        override fun setReviewLanguageMode(mode: ReviewLanguageMode) {
            selectedModes += mode
            _mode.value = mode
        }

        override fun hasShownAllLanguagesPrompt(): Boolean = promptShown
        override fun markAllLanguagesPromptShown() {
            promptShown = true
        }
    }

    private class FakeAnalyticsTracker : AnalyticsTracker {
        val events = mutableListOf<AnalyticsEvent>()
        val userProperties = mutableMapOf<String, String>()
        override fun track(event: AnalyticsEvent) {
            events += event
        }
        override fun setUserProperty(name: String, value: String) {
            userProperties[name] = value
        }
    }

    private class FakeLanguageRepository(
        initialLanguage: AppLanguage
    ) : LanguageRepository {
        private val _currentLanguage = MutableStateFlow(initialLanguage)
        override val currentLanguage: StateFlow<AppLanguage> = _currentLanguage.asStateFlow()

        val selectedLanguages = mutableListOf<AppLanguage>()

        override fun setLanguage(language: AppLanguage) {
            selectedLanguages.add(language)
            _currentLanguage.value = language
        }
    }

    private class FakeThemeRepository(
        initialThemeMode: AppThemeMode
    ) : ThemeRepository {
        private val _currentThemeMode = MutableStateFlow(initialThemeMode)
        override val currentThemeMode: StateFlow<AppThemeMode> = _currentThemeMode.asStateFlow()

        val selectedThemeModes = mutableListOf<AppThemeMode>()

        override fun setThemeMode(themeMode: AppThemeMode) {
            selectedThemeModes.add(themeMode)
            _currentThemeMode.value = themeMode
        }
    }

    private class FakeVipRepository(isVip: Boolean) : VipRepository {
        private val _isVip = MutableStateFlow(isVip)
        override val isVip: StateFlow<Boolean> = _isVip.asStateFlow()

        private val _accessState = MutableStateFlow(
            VipAccessState(
                isVip = isVip,
                grantedFeatures = if (isVip) VipFeature.entries.toSet() else emptySet()
            )
        )
        override val accessState: StateFlow<VipAccessState> = _accessState.asStateFlow()

        override fun hasAccess(feature: VipFeature): Boolean = _accessState.value.hasAccess(feature)

        override fun observeAccess(feature: VipFeature): Flow<Boolean> =
            accessState.map { it.hasAccess(feature) }
    }

    private class FakeAppFeatureFlags(
        override val isFeedbackEnabled: Boolean
    ) : AppFeatureFlags
}