package com.av.movie.presentation.screen.setting

import com.av.avmovie.BuildConfig
import com.av.movie.domain.model.AppLanguage
import com.av.movie.domain.model.AppThemeMode
import com.av.movie.domain.repository.LanguageRepository
import com.av.movie.domain.repository.ThemeRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.junit.Assert.assertEquals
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
    fun onThemeModeSelected_updatesRepositoryAndStateFlow() {
        val languageRepository = FakeLanguageRepository(AppLanguage.VIETNAMESE)
        val themeRepository = FakeThemeRepository(AppThemeMode.LIGHT)
        val viewModel = SettingViewModel(
            languageRepository = languageRepository,
            themeRepository = themeRepository
        )

        assertEquals(AppThemeMode.LIGHT, viewModel.currentThemeMode.value)

        viewModel.onThemeModeSelected(AppThemeMode.DARK)

        assertEquals(listOf(AppThemeMode.DARK), themeRepository.selectedThemeModes)
        assertEquals(AppThemeMode.DARK, viewModel.currentThemeMode.value)

        viewModel.onThemeModeSelected(AppThemeMode.SYSTEM)

        assertEquals(listOf(AppThemeMode.DARK, AppThemeMode.SYSTEM), themeRepository.selectedThemeModes)
        assertEquals(AppThemeMode.SYSTEM, viewModel.currentThemeMode.value)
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
}