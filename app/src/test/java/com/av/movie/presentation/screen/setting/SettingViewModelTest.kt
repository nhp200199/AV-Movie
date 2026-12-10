package com.av.movie.presentation.screen.setting

import com.av.avmovie.BuildConfig
import com.av.movie.domain.model.AppLanguage
import com.av.movie.domain.repository.LanguageRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.junit.Assert.assertEquals
import org.junit.Test

class SettingViewModelTest {

    @Test
    fun currentLanguage_reflectsInitialRepositoryValue() {
        val repository = FakeLanguageRepository(AppLanguage.ENGLISH)
        val viewModel = SettingViewModel(languageRepository = repository)

        assertEquals(AppLanguage.ENGLISH, viewModel.currentLanguage.value)
    }

    @Test
    fun onLanguageSelected_updatesRepositoryAndStateFlow() {
        val repository = FakeLanguageRepository(AppLanguage.VIETNAMESE)
        val viewModel = SettingViewModel(languageRepository = repository)

        assertEquals(AppLanguage.VIETNAMESE, viewModel.currentLanguage.value)

        viewModel.onLanguageSelected(AppLanguage.ENGLISH)

        assertEquals(listOf(AppLanguage.ENGLISH), repository.selectedLanguages)
        assertEquals(AppLanguage.ENGLISH, viewModel.currentLanguage.value)

        viewModel.onLanguageSelected(AppLanguage.VIETNAMESE)

        assertEquals(listOf(AppLanguage.ENGLISH, AppLanguage.VIETNAMESE), repository.selectedLanguages)
        assertEquals(AppLanguage.VIETNAMESE, viewModel.currentLanguage.value)
    }

    @Test
    fun appVersion_defaultsToBuildConfigVersionNameAndSupportsOverride() {
        val repository = FakeLanguageRepository(AppLanguage.VIETNAMESE)

        val defaultViewModel = SettingViewModel(languageRepository = repository)
        assertEquals(BuildConfig.VERSION_NAME, defaultViewModel.appVersion)

        val overriddenViewModel = SettingViewModel(
            languageRepository = repository,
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
}